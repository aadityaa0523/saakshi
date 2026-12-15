package app.saakshi.service

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import app.saakshi.rescue.RescueActivity

/**
 * Posts the high-priority Full-Screen Intent notification when SUSPECTED -> COUNTDOWN occurs.
 */
object NotificationHelper {
    private const val COUNTDOWN_CHANNEL_ID = "saakshi_countdown_alarm"
    const val COUNTDOWN_NOTIFICATION_ID = 2001

    fun ensureCountdownChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(COUNTDOWN_CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            COUNTDOWN_CHANNEL_ID,
            "Crash Countdown Alert",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Full-screen lock-screen alert when a two-wheeler crash is suspected"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            setBypassDnd(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun showCountdownFullScreenIntent(context: Context, remainingSeconds: Int) {
        ensureCountdownChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val launchIntent = Intent(context, RescueActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val fullScreenPendingIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val options = ActivityOptions.makeBasic().apply {
                setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
                )
            }
            PendingIntent.getActivity(context, 0, launchIntent, pendingFlags, options.toBundle())
        } else {
            PendingIntent.getActivity(context, 0, launchIntent, pendingFlags)
        }

        val notification = NotificationCompat.Builder(context, COUNTDOWN_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("ARE YOU OKAY?")
            .setContentText("Crash detected. Rescue starts in ${remainingSeconds}s unless cancelled.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .build()

        runCatching { manager.notify(COUNTDOWN_NOTIFICATION_ID, notification) }
        // Also attempt direct launch when the app is already foregrounded (e.g. DemoScreen replay).
        runCatching { context.startActivity(launchIntent) }
    }

    fun cancelCountdownNotification(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching { manager.cancel(COUNTDOWN_NOTIFICATION_ID) }
    }
}
