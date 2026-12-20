package app.saakshi.core

/**
 * Supported spoken and UI languages for Saakshi.
 */
enum class AppLanguage(
    val code: String,
    val displayName: String,
    val shortLabel: String,
) {
    ENGLISH(code = "en", displayName = "English", shortLabel = "EN"),
    HINDI(code = "hi", displayName = "हिन्दी (Hindi)", shortLabel = "हिं"),
    TELUGU(code = "te", displayName = "తెలుగు (Telugu)", shortLabel = "తె"),
    ;

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

/**
 * Standard blood groups displayed on the trauma QR and spoken summary.
 */
enum class BloodGroup(val label: String) {
    A_POS("A+"),
    A_NEG("A-"),
    B_POS("B+"),
    B_NEG("B-"),
    AB_POS("AB+"),
    AB_NEG("AB-"),
    O_POS("O+"),
    O_NEG("O-"),
    UNKNOWN("Unknown"),
    ;

    companion object {
        fun fromLabel(label: String?): BloodGroup =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) } ?: UNKNOWN
    }
}

/**
 * Emergency contact notified via offline SMS when RESCUE begins.
 */
data class EmergencyContact(
    val name: String,
    val phone: String,
) {
    val normalizedPhone: String
        get() = phone.trim().filterNot { it in " ()-" }

    fun isValid(): Boolean = name.isNotBlank() && NUMBER.matches(normalizedPhone)

    val destination: String
        get() = when {
            normalizedPhone.startsWith("+91") -> normalizedPhone.drop(3)
            else -> normalizedPhone
        }

    private companion object {
        // India mobile numbers, or a full international number. Exclude service codes and extensions.
        val NUMBER = Regex("""(?:[6-9][0-9]{9}|[+]91[6-9][0-9]{9}|[+](?!91)[1-9][0-9]{7,14})""")
    }
}

/**
 * Rider medical and emergency profile stored locally on device.
 */
data class RiderProfile(
    val name: String = "",
    val bloodGroup: BloodGroup = BloodGroup.UNKNOWN,
    val allergies: String = "",
    val emergencyContacts: List<EmergencyContact> = emptyList(),
    val preferredLanguage: AppLanguage = AppLanguage.ENGLISH,
    val consentAccepted: Boolean = false,
    val consentTimestampMs: Long = 0L,
) {
    fun validContacts(): List<EmergencyContact> =
        emergencyContacts.filter { it.isValid() }.distinctBy { it.destination }.take(MAX_EMERGENCY_CONTACTS)

    fun isOnboardingComplete(): Boolean =
        name.isNotBlank() &&
            validContacts().isNotEmpty() &&
            consentAccepted

    companion object {
        const val MAX_EMERGENCY_CONTACTS = 3
    }
}

/**
 * Persisted application preferences and detection thresholds.
 */
data class SaakshiSettings(
    val profile: RiderProfile = RiderProfile(),
    val impactThresholdG: Float = 4.0f,
    val isRideActive: Boolean = false,
)

/**
 * Top-level states of the RescueController state machine.
 */
enum class RescueState {
    IDLE,
    RIDING,
    SUSPECTED,
    COUNTDOWN,
    RESCUE,
    CANCELLED,
}

/**
 * Sub-states inside RESCUE.
 */
enum class RescueSubState {
    NONE,
    BEACON,
    GUIDE,
    CPR,
    HANDOFF,
    TRANSPORT,
    ARRIVED,
    CLOSED,
}
