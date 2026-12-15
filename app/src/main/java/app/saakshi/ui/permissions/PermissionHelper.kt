package app.saakshi.ui.permissions

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Snapshot of runtime and special-access permissions checked in onboarding & settings.
 */
data class PermissionSnapshot(
    val fineLocation: Boolean,
    val backgroundLocation: Boolean,
    val sendSms: Boolean,
    val postNotifications: Boolean,
    val fullScreenIntent: Boolean,
    val camera: Boolean,
    val recordAudio: Boolean,
    val ignoringBatteryOptimizations: Boolean,
) {
    val coreRideReady: Boolean
        get() = fineLocation && sendSms && postNotifications && fullScreenIntent
}

object PermissionHelper {
    fun inspect(context: Context): PermissionSnapshot {
        val fine = hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val background = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            hasPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        } else {
            fine
        }
        val sms = hasPermission(context, Manifest.permission.SEND_SMS)
        val notifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
        val fsi = canUseFullScreenIntent(context)
        val camera = hasPermission(context, Manifest.permission.CAMERA)
        val audio = hasPermission(context, Manifest.permission.RECORD_AUDIO)
        val powerManager = context.getSystemService(PowerManager::class.java)
        val batteryExempt = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false

        return PermissionSnapshot(
            fineLocation = fine,
            backgroundLocation = background,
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
                Uri.parse("package:${context.packageName}"),
            )
        } else {
            appDetailsSettingsIntent(context)
        }
    }

    fun appDetailsSettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        )

    fun ignoreBatteryOptimizationIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}"),
        )

    private fun hasPermission(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
