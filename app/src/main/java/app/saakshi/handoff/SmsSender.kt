package app.saakshi.handoff

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import app.saakshi.core.EmergencyContact

data class SmsDispatchResult(
    val attemptedContacts: Int,
    val dispatchedContacts: Int,
    val error: String? = null,
)

/**
 * Sends offline multipart SMS alerts via SmsManager without requiring mobile data.
 */
object SmsSender {
    fun sendEmergencySms(
        context: Context,
        contacts: List<EmergencyContact>,
        message: String,
    ): SmsDispatchResult {
        if (contacts.isEmpty()) {
            return SmsDispatchResult(0, 0, "No emergency contacts configured.")
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            return SmsDispatchResult(contacts.size, 0, "SEND_SMS permission not granted.")
        }

        val manager = resolveSmsManager(context)
            ?: return SmsDispatchResult(contacts.size, 0, "SmsManager unavailable on this device.")

        var sent = 0
        var lastError: String? = null
        for (contact in contacts) {
            val number = contact.normalizedPhone
            if (number.isBlank()) continue
            runCatching {
                val parts = manager.divideMessage(message)
                if (parts.size > 1) {
                    manager.sendMultipartTextMessage(number, null, parts, null, null)
                } else {
                    manager.sendTextMessage(number, null, message, null, null)
                }
                sent++
            }.onFailure { err ->
                lastError = err.message ?: err::class.java.simpleName
            }
        }
        return SmsDispatchResult(contacts.size, sent, lastError)
    }

    private fun resolveSmsManager(context: Context): SmsManager? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val defaultSub = SubscriptionManager.getDefaultSmsSubscriptionId()
                val base = context.getSystemService(SmsManager::class.java)
                if (defaultSub != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                    base?.createForSubscriptionId(defaultSub) ?: base
                } else {
                    base
                }
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
        }.getOrNull()
    }
}
