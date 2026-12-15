package app.saakshi

import android.app.Application
import app.saakshi.core.RescueState
import app.saakshi.data.SettingsRepository
import app.saakshi.rescue.BeaconController
import app.saakshi.service.NotificationHelper
import app.saakshi.service.RescueController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Application container keeping local repositories, RescueController, BeaconController, and countdown alive.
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

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(applicationContext)
        rescueController = RescueController()
        beaconController = BeaconController(applicationContext)

        rescueController.onCountdownRequested = {
            NotificationHelper.showCountdownFullScreenIntent(
                applicationContext,
                rescueController.snapshot.value.countdownSecondsRemaining,
            )
            startCountdownTicker()
        }
        rescueController.onRescueStarted = {
            beaconController.start()
        }
        rescueController.onRescueStoppedOrCancelled = {
            countdownJob?.cancel()
            countdownJob = null
            beaconController.stop()
            NotificationHelper.cancelCountdownNotification(applicationContext)
        }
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
