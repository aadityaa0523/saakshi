package app.saakshi.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.saakshi.core.AppLanguage
import app.saakshi.core.BloodGroup
import app.saakshi.core.EmergencyContact
import app.saakshi.core.RiderProfile
import app.saakshi.core.SaakshiSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.saakshiDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "saakshi_settings",
)

/**
 * Local-only DataStore persistence for onboarding profile, contacts, consent, and ride preferences.
 */
class SettingsRepository(private val context: Context) {

    val settings: Flow<SaakshiSettings> = context.saakshiDataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { prefs -> prefs.toSaakshiSettings() }

    suspend fun saveOnboardingProfile(profile: RiderProfile) {
        val cleanedContacts = profile.validContacts()
        context.saakshiDataStore.edit { prefs ->
            prefs[Keys.RIDER_NAME] = profile.name.trim()
            prefs[Keys.BLOOD_GROUP] = profile.bloodGroup.label
            prefs[Keys.ALLERGIES] = profile.allergies.trim()
            prefs[Keys.PREFERRED_LANGUAGE] = profile.preferredLanguage.code
            prefs[Keys.CONSENT_ACCEPTED] = profile.consentAccepted
            prefs[Keys.CONSENT_TIMESTAMP_MS] = profile.consentTimestampMs
            prefs[Keys.CONTACTS_SERIALIZED] = encodeContacts(cleanedContacts)
        }
    }

    suspend fun setRideActive(active: Boolean) {
        context.saakshiDataStore.edit { prefs ->
            prefs[Keys.IS_RIDE_ACTIVE] = active
        }
    }

    suspend fun setPreferredLanguage(language: AppLanguage) {
        context.saakshiDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_LANGUAGE] = language.code
        }
    }

    suspend fun setImpactThresholdG(thresholdG: Float) {
        context.saakshiDataStore.edit { prefs ->
            prefs[Keys.IMPACT_THRESHOLD_G] = thresholdG
        }
    }

    suspend fun clearAllData() {
        context.saakshiDataStore.edit { prefs -> prefs.clear() }
    }

    private fun Preferences.toSaakshiSettings(): SaakshiSettings {
        val profile = RiderProfile(
            name = this[Keys.RIDER_NAME].orEmpty(),
            bloodGroup = BloodGroup.fromLabel(this[Keys.BLOOD_GROUP]),
            allergies = this[Keys.ALLERGIES].orEmpty(),
            emergencyContacts = decodeContacts(this[Keys.CONTACTS_SERIALIZED].orEmpty()),
            preferredLanguage = AppLanguage.fromCode(this[Keys.PREFERRED_LANGUAGE]),
            consentAccepted = this[Keys.CONSENT_ACCEPTED] ?: false,
            consentTimestampMs = this[Keys.CONSENT_TIMESTAMP_MS] ?: 0L,
        )
        return SaakshiSettings(
            profile = profile,
            impactThresholdG = this[Keys.IMPACT_THRESHOLD_G] ?: 4.0f,
            isRideActive = this[Keys.IS_RIDE_ACTIVE] ?: false,
        )
    }

    private object Keys {
        val RIDER_NAME = stringPreferencesKey("rider_name")
        val BLOOD_GROUP = stringPreferencesKey("blood_group")
        val ALLERGIES = stringPreferencesKey("allergies")
        val CONTACTS_SERIALIZED = stringPreferencesKey("emergency_contacts")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val CONSENT_ACCEPTED = booleanPreferencesKey("consent_accepted")
        val CONSENT_TIMESTAMP_MS = longPreferencesKey("consent_timestamp_ms")
        val IMPACT_THRESHOLD_G = floatPreferencesKey("impact_threshold_g")
        val IS_RIDE_ACTIVE = booleanPreferencesKey("is_ride_active")
    }

    companion object {
        private const val CONTACT_SEP = "\n"
        private const val FIELD_SEP = "\t"

        internal fun encodeContacts(contacts: List<EmergencyContact>): String =
            contacts.take(RiderProfile.MAX_EMERGENCY_CONTACTS).joinToString(CONTACT_SEP) { contact ->
                val safeName = contact.name.replace(FIELD_SEP, " ").replace(CONTACT_SEP, " ").trim()
                val safePhone = contact.normalizedPhone
                "$safeName$FIELD_SEP$safePhone"
            }

        internal fun decodeContacts(raw: String): List<EmergencyContact> {
            if (raw.isBlank()) return emptyList()
            return raw.split(CONTACT_SEP)
                .mapNotNull { line ->
                    val parts = line.split(FIELD_SEP, limit = 2)
                    if (parts.size == 2) {
                        EmergencyContact(name = parts[0], phone = parts[1])
                    } else {
                        null
                    }
                }
                .take(RiderProfile.MAX_EMERGENCY_CONTACTS)
        }
    }
}
