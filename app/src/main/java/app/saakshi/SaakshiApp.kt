package app.saakshi

import android.app.Application
import android.os.SystemClock
import app.saakshi.service.RidingService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.NonCancellable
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

    private val disk = Dispatchers.IO.limitedParallelism(1)
    private val _voiceStatus = MutableStateFlow("")
    val voiceStatus = _voiceStatus.asStateFlow()
    private val _voiceLine = MutableStateFlow<String?>(null)
    val voiceLine = _voiceLine.asStateFlow()
    private val _listening = MutableStateFlow(false)
    val listening = _listening.asStateFlow()

    suspend fun clearSavedProofs() = withContext(disk) { proofStore.clearAll() }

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

        val hospitalsJson = runCatching {
            assets.open("hospitals/hyderabad.json").bufferedReader().use { it.readText() }
        }.getOrDefault("[]")
        val hospitalTracker = HospitalTracker(runCatching { HospitalTracker.parseHospitalsJson(hospitalsJson) }.getOrDefault(emptyList()))

        rescueController = RescueController(
            hospitalTracker = hospitalTracker,
            recordSigner = { bytes -> runCatching { keystoreSigner.sign(bytes) }.getOrDefault("") },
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
            appScope.launch(disk) {
                proofStore.saveBundle(bundle)
            }
        }
        rescueController.onCountdownRequested = {
            smsSentForCurrentCrash = false
            startCountdownTicker()
            runCatching { NotificationHelper.showCountdownFullScreenIntent(applicationContext, 30) }
        }
        rescueController.onRescueStarted = {
            scriptEngine.reset()
            runCatching { NotificationHelper.showCountdownFullScreenIntent(applicationContext, 0) }
            beaconController.start()
            rescueController.setRescueSubState(RescueSubState.GUIDE, "bystander_guide_started")
            audioGuide.playScriptLine(scriptEngine.currentLine(), _guideLanguage.value)
            dispatchEmergencySmsOnce()
        }
        rescueController.onRescueStoppedOrCancelled = {
            countdownJob?.cancel()
            countdownJob = null
            stopSpeechAi()
            beaconController.stop()
            cprAudioPlayer.stop()
            audioGuide.stopActivePlayback()
            NotificationHelper.cancelCountdownNotification(applicationContext)
            _guideLanguage.value = latestProfile.preferredLanguage
            if (rescueController.snapshot.value.state == RescueState.IDLE) RidingService.stop(this)
        }
    }

    fun setGuideLanguage(language: AppLanguage) {
        _guideLanguage.value = language
    }

    fun areHeavyModelsLoaded(): Boolean = speechJob?.isCompleted == false

    private fun dispatchEmergencySmsOnce() {
        val snap = rescueController.snapshot.value
        if (smsSentForCurrentCrash || snap.state != RescueState.RESCUE) return
        if (!latestProfile.isOnboardingComplete()) {
            rescueController.updateSmsStatus("No consented contact plan. SMS skipped.")
            return
        }
        smsSentForCurrentCrash = true
        val msg = SummaryBuilder.buildFamilySms(
            profile = latestProfile,
            lat = snap.crashLat,
            lon = snap.crashLon,
            severity = snap.severityReport,
        )
        val result = SmsSender.sendEmergencySms(
            context = applicationContext,
            contacts = latestProfile.validContacts(),
            message = msg,
        )
        val status = if (result.dispatchedContacts > 0) {
            "SMS queued for ${result.dispatchedContacts}/${result.attemptedContacts}. Delivery unconfirmed."
        } else {
            "SMS not sent: ${result.error ?: "no signal / permission"}"
        }
        rescueController.updateSmsStatus(status)
    }

    /** One explicit, bounded query. No transcript is persisted. No voice command can cancel or send. */
    fun askGuide() {
        if (rescueController.snapshot.value.state != RescueState.RESCUE || speechJob?.isCompleted == false) return
        beaconController.silence()
        audioGuide.stopActivePlayback()
        _voiceLine.value = null
        _listening.value = true
        _voiceStatus.value = "Preparing offline voice search…"
        speechJob = appScope.launch {
            val spotter = IntentSpotter()
            val model = GemmaHelper(applicationContext)
            val utterance = CompletableDeferred<FloatArray>()
            val listener = VadListener(applicationContext, {}, { utterance.complete(it) })
            try {
                val loaded = withContext(Dispatchers.IO) { spotter.load(applicationContext) }
                if (!loaded) {
                    _voiceStatus.value = "Install speech models in Settings. The steps below work offline."
                    return@launch
                }
                withContext(Dispatchers.IO) { ensureActive(); listener.start() }
                if (!listener.isRunning) {
                    _voiceStatus.value = "Microphone unavailable. Use the steps below."
                    return@launch
                }
                _voiceStatus.value = "Listening for one question · 8 seconds"
                val samples = withTimeoutOrNull(8_000) { utterance.await() }
                listener.stop()
                if (samples == null) {
                    _voiceStatus.value = "No clear speech. Use the steps or try again."
                    return@launch
                }
                _voiceStatus.value = "Searching on this phone…"
                val result = withContext(Dispatchers.Default) { spotter.recognizeAndClassify(samples) }
                val allowed = scriptEngine.allIds().filter { it.startsWith("intent_") }.toSet()
                val lineId = when (result.intent) {
                    RescueVoiceIntent.I_AM_OKAY -> null
                    RescueVoiceIntent.UNKNOWN -> if (result.transcript.isNotBlank() &&
                        !model.isThermalThrottled() && model.loadIfAvailable()
                    ) model.chooseScriptLineId(result.transcript, allowed) else null
                    else -> result.intent.scriptLineId
                }
                ensureActive()
                _voiceLine.value = lineId?.takeIf { it in allowed }
                _voiceStatus.value = if (_voiceLine.value == null) "No clear match. Choose a step manually."
                    else "Suggested response • Check the text before playing."
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                _voiceStatus.value = "Search unavailable. Use the steps below."
            } finally {
                withContext(NonCancellable + Dispatchers.IO) {
                    listener.stop()
                    spotter.release()
                    model.release()
                }
                _listening.value = false
            }
        }
    }

    fun stopSpeechAi() {
        speechJob?.cancel()
        _voiceLine.value = null
        _voiceStatus.value = ""
    }

    private fun startCountdownTicker() {
        countdownJob?.cancel()
        countdownJob = appScope.launch {
            val start = SystemClock.elapsedRealtime()
            var elapsed = 0
            while (isActive && rescueController.snapshot.value.state == RescueState.COUNTDOWN) {
                delay(1_000)
                val seconds = ((SystemClock.elapsedRealtime() - start) / 1_000).toInt()
                rescueController.tickCountdown(seconds - elapsed)
                elapsed = seconds
            }
        }
    }
}
