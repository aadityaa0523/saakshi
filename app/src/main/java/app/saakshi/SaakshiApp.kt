package app.saakshi

import android.app.Application
import app.saakshi.core.AppLanguage
import app.saakshi.core.HospitalTracker
import app.saakshi.core.RescueState
import app.saakshi.core.RescueSubState
import app.saakshi.core.RiderProfile
import app.saakshi.core.ScriptEngine
import app.saakshi.core.SummaryBuilder
import app.saakshi.data.SettingsRepository
import app.saakshi.handoff.SmsSender
import app.saakshi.proof.KeystoreSigner
import app.saakshi.proof.ProofStore
import app.saakshi.rescue.AudioGuide
import app.saakshi.rescue.BeaconController
import app.saakshi.rescue.CprAudioPlayer
import app.saakshi.service.KeyMaterialSnapshot
import app.saakshi.service.NotificationHelper
import app.saakshi.service.RescueController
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
 * AudioGuide, CprAudioPlayer, KeystoreSigner, and ProofStore alive.
 */
class SaakshiApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var countdownJob: Job? = null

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
        }
        rescueController.onRescueStarted = {
            scriptEngine.reset()
            beaconController.start()
            rescueController.setRescueSubState(RescueSubState.GUIDE, "bystander_guide_started")
            audioGuide.playScriptLine(scriptEngine.currentLine(), _guideLanguage.value)
            dispatchEmergencySmsOnce()
        }
        rescueController.onRescueStoppedOrCancelled = {
            countdownJob?.cancel()
            countdownJob = null
            beaconController.stop()
            cprAudioPlayer.stop()
            audioGuide.stopActivePlayback()
            NotificationHelper.cancelCountdownNotification(applicationContext)
        }
    }

    fun setGuideLanguage(language: AppLanguage) {
        _guideLanguage.value = language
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
