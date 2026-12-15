package app.saakshi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreModelsTest {

    @Test
    fun `language fromCode falls back to English for unknown codes`() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.HINDI, AppLanguage.fromCode("HI"))
        assertEquals(AppLanguage.TELUGU, AppLanguage.fromCode("te"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("fr"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode(null))
    }

    @Test
    fun `bloodGroup fromLabel resolves valid labels and defaults to UNKNOWN`() {
        assertEquals(BloodGroup.O_POS, BloodGroup.fromLabel("O+"))
        assertEquals(BloodGroup.AB_NEG, BloodGroup.fromLabel("ab-"))
        assertEquals(BloodGroup.UNKNOWN, BloodGroup.fromLabel("Z+"))
    }

    @Test
    fun `onboarding requires rider name, at least one valid contact, and consent`() {
        val validContact = EmergencyContact(name = "Amma", phone = "+91 98765 43210")
        val incomplete = RiderProfile(
            name = "Aarav",
            emergencyContacts = listOf(validContact),
            consentAccepted = false,
        )
        assertFalse(incomplete.isOnboardingComplete())

        val shortPhone = RiderProfile(
            name = "Aarav",
            emergencyContacts = listOf(EmergencyContact(name = "Amma", phone = "123")),
            consentAccepted = true,
        )
        assertFalse(shortPhone.isOnboardingComplete())

        val complete = RiderProfile(
            name = "Aarav",
            bloodGroup = BloodGroup.B_POS,
            emergencyContacts = listOf(validContact),
            preferredLanguage = AppLanguage.TELUGU,
            consentAccepted = true,
            consentTimestampMs = 1_700_000_000_000L,
        )
        assertTrue(complete.isOnboardingComplete())
        assertEquals("+919876543210", validContact.normalizedPhone)
    }

    @Test
    fun `validContacts caps at three contacts`() {
        val contacts = (1..5).map { idx ->
            EmergencyContact(name = "Contact $idx", phone = "987654321$idx")
        }
        val profile = RiderProfile(
            name = "Aarav",
            emergencyContacts = contacts,
            consentAccepted = true,
        )
        assertEquals(3, profile.validContacts().size)
    }
}
