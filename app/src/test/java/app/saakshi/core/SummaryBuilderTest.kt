package app.saakshi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SummaryBuilderTest {

    private val profile = RiderProfile(
        name = "Aarav Reddy",
        bloodGroup = BloodGroup.O_POS,
        allergies = "Penicillin",
        emergencyContacts = listOf(EmergencyContact("Amma", "+919876543210")),
        preferredLanguage = AppLanguage.ENGLISH,
        consentAccepted = true,
    )

    private val severity = SeverityEstimator.estimate(
        peakG = 7.2,
        peakGyroRadS = 9.0,
        freeFallSeconds = 0.6,
        noMovementSeconds = 12.0,
    )

    @Test
    fun `spoken summary includes key trauma details in all 3 languages`() {
        val en = SummaryBuilder.buildSpokenSummary(
            AppLanguage.ENGLISH, profile, 17.4401, 78.3489, null, 2, severity,
        )
        val hi = SummaryBuilder.buildSpokenSummary(
            AppLanguage.HINDI, profile, 17.4401, 78.3489, null, 2, severity,
        )
        val te = SummaryBuilder.buildSpokenSummary(
            AppLanguage.TELUGU, profile, 17.4401, 78.3489, null, 2, severity,
        )

        assertTrue(en.contains("Aarav Reddy") && en.contains("O+") && en.contains("estimated fall"))
        assertTrue(en.contains("HIGH_IMPACT") && en.contains("17.44010, 78.34890"))
        assertTrue(hi.contains("Aarav Reddy") && hi.contains("अनुमानित गिरावट"))
        assertTrue(te.contains("Aarav Reddy") && te.contains("అంచనా పతనం"))
    }

    @Test
    fun `family sms contains coordinates and Google Maps link`() {
        val sms = SummaryBuilder.buildFamilySms(profile, 17.4401, 78.3489, severity)
        assertTrue(sms.contains("https://maps.google.com/?q=17.44010,78.34890"))
        assertTrue(!sms.contains("O+") && !sms.contains("Penicillin"))
        assertTrue(sms.contains("unconfirmed"))
    }

    @Test
    fun `trauma QR JSON parses cleanly and contains proofHead`() {
        val json = SummaryBuilder.buildTraumaQrJson(
            profile = profile,
            crashTimestampMs = 1_700_000_000_000L,
            lat = 17.4401,
            lon = 78.3489,
            severity = severity,
            proofHeadHash = "abc123head",
        )
        @Suppress("UNCHECKED_CAST")
        val parsed = MiniJsonParser.parse(json) as Map<String, Any?>
        assertEquals("Aarav Reddy", parsed["rider"])
        assertEquals("O+", parsed["blood"])
        assertEquals("Penicillin", parsed["allergies"])
        assertEquals("abc123head", parsed["proofHead"])
    }
}
