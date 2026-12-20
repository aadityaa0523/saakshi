package app.saakshi.core

import org.junit.Assert.*
import org.junit.Test

class SignClueTest {
    @Test fun compareLocalNumeralsAndCanonicalSpellingWithoutInventingTranslations() {
        assertTrue(Landmark.sameSpelling("Exit १२", "exit 12"))
        assertTrue(Landmark.sameSpelling("Gate ౩", "Gate ३"))
        assertTrue(Landmark.sameSpelling("सड़क १", "सड़क 1"))
        assertFalse(Landmark.sameSpelling("Gate 7", "Gate 17"))
        assertFalse(Landmark.sameSpelling("Gate ७", "Gate 1"))
        assertFalse(Landmark.sameSpelling("Bengaluru", "बेंगलुरु"))
        assertFalse(Landmark.sameSpelling(null, null))
        assertFalse(Landmark.sameSpelling("www.road.com", "www.road.com"))
        assertEquals(LandmarkReadback.MATCH, compareLandmarkReadback("Gate १२","NH 7","Gate 12","NH ७"))
        assertEquals(Readback.MATCH, compareReadback("4223PCC624", "NH १२", "4223PCC624", "NH 12"))
    }

    @Test fun keepScriptChoiceAndBlockSomeObviousNonLandmarks() {
        assertEquals("नई दिल्ली", SignClue.suggest("नई दिल्ली", true))
        assertEquals("Lake Gate 7", SignClue.suggest(" Lake Gate 7 ", false))
        assertNull(SignClue.suggest("नई दिल्ली", false))
        assertNull(SignClue.suggest("DELHI", true))
        assertEquals("గేట్ ౩", SignClue.manual("గేట్ ౩"))
        assertNull(SignClue.manual("KA ०१ AB १२३४"))
        assertNull(SignClue.suggest("दिल्ली\u09c1", true))
        for (text in listOf("GO SLOW", "Caution!", "Stop.", "UP 12 AB 1234", "KA01AA1234",
            "22 BH 1234 AB", "gate 123456789", "a@foo.com", "धीरे चलें", "ಸಿಗ್ನಲ್")) {
            assertNull(text, SignClue.suggest(text, false))
            assertNull(text, SignClue.suggest(text, true))
        }
    }
}
