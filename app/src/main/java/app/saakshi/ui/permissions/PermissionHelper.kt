package app.saakshi.ui.permissions

import android.Manifest
import android.app.NotificationManager
import android.location.LocationManager
import app.saakshi.service.NotificationHelper
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Snapshot of runtime and special-access permissions checked in onboarding & settings.
 */
data class PermissionSnapshot(
    val fineLocation: Boolean,
    val locationEnabled: Boolean,
    val sendSms: Boolean,
    val postNotifications: Boolean,
    val fullScreenIntent: Boolean,
    val camera: Boolean,
    val recordAudio: Boolean,
    val ignoringBatteryOptimizations: Boolean,
) {
    val coreRideReady: Boolean
        get() = fineLocation && locationEnabled && postNotifications
}

object PermissionHelper {
    fun inspect(context: Context): PermissionSnapshot {
        val fine = hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val locationEnabled = context.getSystemService(LocationManager::class.java)?.isLocationEnabled == true
        val sms = hasPermission(context, Manifest.permission.SEND_SMS)
        val allowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        val notifications = allowed && manager?.areNotificationsEnabled() == true &&
            manager.getNotificationChannel(NotificationHelper.COUNTDOWN_CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
        val fsi = canUseFullScreenIntent(context)
        val camera = hasPermission(context, Manifest.permission.CAMERA)
        val audio = hasPermission(context, Manifest.permission.RECORD_AUDIO)
        val powerManager = context.getSystemService(PowerManager::class.java)
        val batteryExempt = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false

        return PermissionSnapshot(
            fineLocation = fine,
            locationEnabled = locationEnabled,
            sendSms = sms,
            postNotifications = notifications,
            fullScreenIntent = fsi,
            camera = camera,
            recordAudio = audio,
            ignoringBatteryOptimizations = batteryExempt,
        )
    }

    fun canUseFullScreenIntent(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return true
        }
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        return notificationManager?.canUseFullScreenIntent() ?: false
    }

    fun fullScreenIntentSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(
                Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                "package:${context.packageName}".toUri(),
            )
        } else {
            appDetailsSettingsIntent(context)
        }
    }

    fun appDetailsSettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "package:${context.packageName}".toUri(),
        )

    private fun hasPermission(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
