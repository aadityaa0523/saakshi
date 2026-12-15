package app.saakshi

import android.app.Application
import android.os.Debug
import app.saakshi.core.AppLanguage
import app.saakshi.core.HospitalTracker
import app.saakshi.core.RescueState
import app.saakshi.core.RescueSubState
import app.saakshi.core.RescueVoiceIntent
import app.saakshi.core.RiderProfile
import app.saakshi.core.ScriptEngine
import app.saakshi.core.SummaryBuilder
import app.saakshi.data.SettingsRepository
import app.saakshi.handoff.SmsSender
import app.saakshi.llm.GemmaHelper
import app.saakshi.proof.KeystoreSigner
import app.saakshi.proof.ProofStore
import app.saakshi.rescue.AudioGuide
import app.saakshi.rescue.BeaconController
import app.saakshi.rescue.CprAudioPlayer
import app.saakshi.rescue.VadListener
import app.saakshi.service.KeyMaterialSnapshot
import app.saakshi.service.NotificationHelper
import app.saakshi.service.RescueController
import app.saakshi.speech.IntentSpotter
import app.saakshi.speech.LanguageId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Application container keeping local repositories, RescueController, BeaconController,
 * AudioGuide, CprAudioPlayer, KeystoreSigner, ProofStore, and Speech AI lifecycle alive.
 * Speech/LLM models stay unloaded while RIDING and are loaded only during COUNTDOWN/RESCUE.
 */
class SaakshiApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var countdownJob: Job? = null
    private var speechJob: Job? = null

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var rescueController: RescueController
        private set

    lateinit var beaconController: BeaconController
        private set

    lateinit var scriptEngine: ScriptEngine
        private set

    lateinit var audioGuide: AudioGuide
        private set

    lateinit var cprAudioPlayer: CprAudioPlayer
        private set

    lateinit var keystoreSigner: KeystoreSigner
        private set

    lateinit var proofStore: ProofStore
        private set

    private val languageId = LanguageId()
    private val intentSpotter = IntentSpotter()
    private var vadListener: VadListener? = null
    private var lidCheckedThisRescue = false

    lateinit var gemmaHelper: GemmaHelper
        private set
    private var gemmaJob: Job? = null

    private val _guideLanguage = MutableStateFlow(AppLanguage.ENGLISH)
    val guideLanguage: StateFlow<AppLanguage> = _guideLanguage.asStateFlow()

    @Volatile
    var latestProfile: RiderProfile = RiderProfile()
        private set

    private var smsSentForCurrentCrash = false

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(applicationContext)
        keystoreSigner = KeystoreSigner()
        proofStore = ProofStore(applicationContext)
        beaconController = BeaconController(applicationContext)
        audioGuide = AudioGuide(applicationContext)
        cprAudioPlayer = CprAudioPlayer(audioGuide)
        gemmaHelper = GemmaHelper(applicationContext)

        val hospitalsJson = runCatching {
            assets.open("hospitals/hyderabad.json").bufferedReader().use { it.readText() }
        }.getOrDefault("[]")
        val hospitalTracker = HospitalTracker(HospitalTracker.parseHospitalsJson(hospitalsJson))

        rescueController = RescueController(
            hospitalTracker = hospitalTracker,
            recordSigner = { bytes -> keystoreSigner.sign(bytes) },
            keyMaterialProvider = {
                keystoreSigner.ensureKey()?.let { m ->
                    KeyMaterialSnapshot(
                        publicKeyDerBase64 = m.publicKeyDerBase64,
                        certChainBase64 = m.certChainBase64,
                        attested = m.attested,
                    )
                }
            },
        )

        val scriptJson = assets.open("script/v1.json").bufferedReader().use { it.readText() }
        scriptEngine = ScriptEngine.fromJson(scriptJson)

        appScope.launch {
            settingsRepository.settings.collect { saved ->
                latestProfile = saved.profile
                if (rescueController.snapshot.value.state == RescueState.IDLE) {
                    _guideLanguage.value = saved.profile.preferredLanguage
                }
            }
        }

        rescueController.onProofUpdated = { bundle ->
            appScope.launch(Dispatchers.IO) {
                proofStore.saveBundle(bundle)
            }
        }
        rescueController.onCountdownRequested = {
            smsSentForCurrentCrash = false
            NotificationHelper.showCountdownFullScreenIntent(
                applicationContext,
                rescueController.snapshot.value.countdownSecondsRemaining,
            )
            startCountdownTicker()
            preloadGemmaAsync()
        }
        rescueController.onRescueStarted = {
            scriptEngine.reset()
            lidCheckedThisRescue = false
            beaconController.start()
            rescueController.setRescueSubState(RescueSubState.GUIDE, "bystander_guide_started")
            audioGuide.playScriptLine(scriptEngine.currentLine(), _guideLanguage.value)
            dispatchEmergencySmsOnce()
            startSpeechAi()
        }
        rescueController.onRescueStoppedOrCancelled = {
            countdownJob?.cancel()
            countdownJob = null
            stopSpeechAi()
            beaconController.stop()
            cprAudioPlayer.stop()
            audioGuide.stopActivePlayback()
            NotificationHelper.cancelCountdownNotification(applicationContext)
        }
    }

    fun setGuideLanguage(language: AppLanguage) {
        _guideLanguage.value = language
    }

    fun areHeavyModelsLoaded(): Boolean =
        (vadListener?.isRunning == true) || languageId.isLoaded || intentSpotter.isLoaded || gemmaHelper.isLoaded

    fun describeScenePhotoAsync(jpegBytes: ByteArray) {
        if (!gemmaHelper.isLoaded) return
        appScope.launch(Dispatchers.IO) {
            val desc = gemmaHelper.describeScenePhoto(jpegBytes) ?: return@launch
            rescueController.updateAiSceneDescription(desc)
            rescueController.appendDebugLog("Gemma AI description: $desc")
        }
    }

    private fun preloadGemmaAsync() {
        gemmaJob?.cancel()
        gemmaJob = appScope.launch(Dispatchers.IO) {
            val loaded = gemmaHelper.loadIfAvailable()
            rescueController.appendDebugLog(
                if (loaded) "Gemma 4 E2B loaded asynchronously during countdown."
                else "Gemma 4 E2B skipped (model missing or low RAM).",
            )
        }
    }

    fun dispatchEmergencySmsOnce(forceManual: Boolean = false) {
        if (!forceManual && smsSentForCurrentCrash) return
        smsSentForCurrentCrash = true
        val snap = rescueController.snapshot.value
        val msg = SummaryBuilder.buildFamilySms(
            profile = latestProfile,
            lat = snap.crashLat ?: snap.currentLat,
            lon = snap.crashLon ?: snap.currentLon,
            severity = snap.severityReport,
        )
        val result = SmsSender.sendEmergencySms(
            context = applicationContext,
            contacts = latestProfile.validContacts(),
            message = msg,
        )
        val status = if (result.dispatchedContacts > 0) {
            "SMS dispatched to ${result.dispatchedContacts}/${result.attemptedContacts} contact(s)"
        } else {
            "SMS not sent: ${result.error ?: "no signal / permission"}"
        }
        rescueController.updateSmsStatus(status)
    }

    private fun startSpeechAi() {
        speechJob?.cancel()
        speechJob = appScope.launch(Dispatchers.IO) {
            val ramBeforeKb = Debug.getNativeHeapAllocatedSize() / 1024L
            val lidOk = languageId.load(applicationContext)
            val spotterOk = intentSpotter.load(applicationContext)
            val ramAfterKb = Debug.getNativeHeapAllocatedSize() / 1024L
            val deltaMb = ((ramAfterKb - ramBeforeKb).coerceAtLeast(0L)) / 1024.0
            rescueController.appendDebugLog(
                "Speech AI init: LID=$lidOk (${languageId.loadTimeMs}ms), " +
                    "ASR=$spotterOk (${intentSpotter.loadTimeMs}ms), nativeRAM +%.1f MB".format(deltaMb),
            )

            val listener = VadListener(
                context = applicationContext,
                onSpeechStarted = {
                    beaconController.pauseSirenTemporarily(8_000L)
                    audioGuide.duck(8_000L)
                },
                onSpeechSegment = { samples ->
                    handleSpeechSegment(samples)
                },
                onTelemetry = { msg ->
                    rescueController.appendDebugLog(msg)
                },
            )
            vadListener = listener
            listener.start()
        }
    }

    private fun handleSpeechSegment(samples: FloatArray) {
        if (!lidCheckedThisRescue && languageId.isLoaded) {
            lidCheckedThisRescue = true
            val detectedLang = languageId.identify(samples)
            if (detectedLang != null && detectedLang != _guideLanguage.value) {
                _guideLanguage.value = detectedLang
                rescueController.appendDebugLog("LanguageId switched guide to ${detectedLang.displayName}")
            }
        }

        if (!intentSpotter.isLoaded) return
        val result = intentSpotter.recognizeAndClassify(samples, hintLanguage = _guideLanguage.value)
        if (result.transcript.isBlank()) return
        rescueController.appendDebugLog("Speech: \"${result.transcript}\" -> ${result.intent.name}")

        when (result.intent) {
            RescueVoiceIntent.I_AM_OKAY -> {
                appScope.launch { rescueController.cancelRescue("voice_i_am_okay") }
            }
            RescueVoiceIntent.UNKNOWN -> {
                appScope.launch {
                    val llmSelectedId = if (gemmaHelper.isLoaded) {
                        gemmaHelper.chooseScriptLineId(result.transcript, scriptEngine.allIds())
                    } else null
                    val targetLine = if (llmSelectedId != null) {
                        scriptEngine.jumpTo(llmSelectedId) ?: scriptEngine.currentLine()
                    } else {
                        scriptEngine.currentLine()
                    }
                    audioGuide.playScriptLine(targetLine, _guideLanguage.value)
                }
            }
            else -> {
                val lineId = result.intent.scriptLineId
                val line = if (lineId != null) scriptEngine.jumpTo(lineId) else null
                audioGuide.playScriptLine(line ?: scriptEngine.currentLine(), _guideLanguage.value)
            }
        }
    }

    private fun stopSpeechAi() {
        speechJob?.cancel()
        speechJob = null
        gemmaJob?.cancel()
        gemmaJob = null
        vadListener?.stop()
        vadListener = null
        languageId.release()
        intentSpotter.release()
        gemmaHelper.release()
    }

    private fun startCountdownTicker() {
        countdownJob?.cancel()
        countdownJob = appScope.launch {
            while (isActive && rescueController.snapshot.value.state == RescueState.COUNTDOWN) {
                delay(1_000L)
                if (rescueController.snapshot.value.state != RescueState.COUNTDOWN) break
                val remaining = rescueController.tickCountdown()
                if (remaining <= 0) break
            }
        }
    }
}
