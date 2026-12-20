package app.saakshi.handoff

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/**
 * Opens the system dialer pre-filled with tel:112 (Intent.ACTION_DIAL).
 * Never calls 112 automatically (third-party apps cannot place emergency calls).
 */
object DialerLauncher {
    fun isDeviceLocked(context: Context): Boolean {
        val km = context.getSystemService(KeyguardManager::class.java) ?: return false
        return km.isKeyguardLocked
    }

    fun open112Dialer(context: Context): Boolean {
        val intent = Intent(Intent.ACTION_DIAL, "tel:112".toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
