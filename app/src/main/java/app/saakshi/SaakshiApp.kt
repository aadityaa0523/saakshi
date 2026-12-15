package app.saakshi

import android.app.Application
import app.saakshi.data.SettingsRepository
import app.saakshi.service.RescueController

/**
 * Application container keeping local repositories and the single RescueController alive.
 */
class SaakshiApp : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var rescueController: RescueController
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(applicationContext)
        rescueController = RescueController()
    }
}
