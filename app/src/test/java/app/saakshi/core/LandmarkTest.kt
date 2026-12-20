package app.saakshi.core

import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class LandmarkTest {
    @Test fun suggestionsAreBoundedAndRejectObviousPhoneNumbersAndLinks() {
        val lines = listOf(" ", "112", "  Exit   27 ", "EXit 27", "Family +91 98765-43210",
            "www.example.com", "http://example.org", "a@b.in", "X".repeat(65), "NH 44",
            "बस स्टैंड", "బస్ స్టాప్", "Gate 5")
        assertEquals(listOf("Exit 27", "NH 44", "बस स्टैंड", "బస్ స్టాప్"), Landmark.candidates(lines))
        assertNull(Landmark.clean("1122334455"))
        assertNull(Landmark.clean("gate ९८७६५४३२१०"))
        assertEquals("Gate 7", Landmark.clean("Gate\n\u202e7"))
    }

    @Test fun onlyConfirmedSafeDetailsEnterThePublicCard() {
        val r = Relay(1700000000000, null, null, practice = true)
        AppLanguage.entries.forEach { language ->
            val original = r.summary(language)
            assertEquals(original, r.copy(confirmedLandmark = "call 1234567890").summary(language))
            val edited = r.copy(confirmedLandmark = "Lake Gate 8").summary(language)
            assertTrue(edited.contains("Lake Gate 8"))
            assertEquals(original.lineSequence().count() + 1, edited.lineSequence().count())
            assertEquals(original.lineSequence().first(), edited.lineSequence().first())
        }
    }

    @Test fun punctuationSplitNumbersAndNumberedDomainsStayOffBothHandoffs() {
        val clues = listOf("Gate 98765,43210", "Shop ९८७'६५४'३२१०", "site2.in", "bridge7.com/entry")
        assertTrue(Landmark.candidates(clues).isEmpty())
        val empty = Relay(0, null, null)
        for (clue in clues) {
            val report = empty.copy(confirmedLandmark = clue, toward = clue)
            assertFalse(report.canDraftSms())
            for (lang in AppLanguage.entries) {
                assertEquals(empty.summary(lang), report.summary(lang))
                assertEquals(empty.callBrief(lang), report.callBrief(lang))
            }
        }
        assertEquals("NH 44, Exit 24", Landmark.clean("NH 44, Exit 24"))
    }

    @Test fun witnessLocationIsExplicitlyAttributedToTheHelper() {
        val witness = Relay(1700000000000, 17.5, 78.6, witness = true)
        val text = witness.summary(AppLanguage.ENGLISH)
        assertTrue("Helper GPS" in text && "Report time" in text)
        assertFalse("Incident GPS" in text || "PRACTICE" in text)
        assertTrue("No fix" in witness.copy(lat = null).summary(AppLanguage.ENGLISH))
    }

    @Test fun everyAnswerCombinationFitsThePublicQrInAllLanguages() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.FRANCE)
            for (lang in AppLanguage.entries) for (a in Observation.entries)
                for (b in Observation.entries) for (c in Observation.entries) {
                    val relay = Relay(1700000000000, -89.12345, -179.99999, a, b, c, true, "अ".repeat(64))
                    val text = relay.summary(lang)
                    assertTrue("-89.12345, -179.99999" in text)
                    assertTrue(text.toByteArray().size < 1100)
                }
        } finally { Locale.setDefault(previous) }
    }
}
