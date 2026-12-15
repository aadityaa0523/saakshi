package app.saakshi

import android.app.Application
import app.saakshi.core.AppLanguage
import app.saakshi.core.RescueState
import app.saakshi.core.RescueSubState
import app.saakshi.core.ScriptEngine
import app.saakshi.data.SettingsRepository
import app.saakshi.rescue.AudioGuide
import app.saakshi.rescue.BeaconController
import app.saakshi.rescue.CprAudioPlayer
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Application container keeping local repositories, RescueController, BeaconController,
 * AudioGuide, and CprAudioPlayer alive.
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

    private val _guideLanguage = MutableStateFlow(AppLanguage.ENGLISH)
    val guideLanguage: StateFlow<AppLanguage> = _guideLanguage.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(applicationContext)
        rescueController = RescueController()
        beaconController = BeaconController(applicationContext)
        audioGuide = AudioGuide(applicationContext)
        cprAudioPlayer = CprAudioPlayer(audioGuide)

        val scriptJson = assets.open("script/v1.json").bufferedReader().use { it.readText() }
        scriptEngine = ScriptEngine.fromJson(scriptJson)

        appScope.launch {
            val saved = runCatching { settingsRepository.settings.first() }.getOrNull()
            if (saved != null) {
                _guideLanguage.value = saved.profile.preferredLanguage
            }
        }

        rescueController.onCountdownRequested = {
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
