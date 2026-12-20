package app.saakshi.service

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
    const val COUNTDOWN_CHANNEL_ID = "saakshi_countdown_alarm"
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
        val fullScreenPendingIntent = PendingIntent.getActivity(context, 0, launchIntent, pendingFlags)
        val countdown = remainingSeconds > 0
        val fullScreen = Build.VERSION.SDK_INT < 34 || manager.canUseFullScreenIntent()
        val notification = NotificationCompat.Builder(context, COUNTDOWN_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(if (countdown) "Possible crash • Are you okay?" else "Help needed • Open rescue guide")
            .setContentText(if (countdown) "Tap to cancel the alert or get help." else "Open for 112 and the incident location.")
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .apply { if (fullScreen && countdown) setFullScreenIntent(fullScreenPendingIntent, true) }
            .build()

        runCatching { manager.notify(COUNTDOWN_NOTIFICATION_ID, notification) }
    }

    fun cancelCountdownNotification(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching { manager.cancel(COUNTDOWN_NOTIFICATION_ID) }
    }
}
