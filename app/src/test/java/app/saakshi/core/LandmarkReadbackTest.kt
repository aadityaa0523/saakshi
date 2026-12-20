package app.saakshi.core

import org.junit.Assert.assertEquals
import org.junit.Test

class LandmarkReadbackTest {
    @Test fun placeAndDirectionAreCheckedIndependentlyWithoutGps() {
        fun compare(place: String?, direction: String?) =
            compareLandmarkReadback("Lake Gate 7", "Bengaluru", place, direction)
        assertEquals(LandmarkReadback.MATCH, compare(" lake   gate 7 ", "BENGALURU"))
        assertEquals(LandmarkReadback.DIFFERENT_DIRECTION, compare("Lake Gate 7", "Hyderabad"))
        assertEquals(LandmarkReadback.DIFFERENT_LANDMARK, compare("Lake Gate 1", "Bengaluru"))
        assertEquals(LandmarkReadback.DIFFERENT_LANDMARK, compare("Gate 98765,43210", "Bengaluru"))
        assertEquals(LandmarkReadback.INCOMPLETE, compare(null, "Bengaluru"))
        assertEquals(LandmarkReadback.INCOMPLETE, compare("Lake Gate 7", " "))
        assertEquals(LandmarkReadback.INCOMPLETE, compareLandmarkReadback(null, "City", "Gate", "City"))
        assertEquals(LandmarkReadback.INCOMPLETE, compareLandmarkReadback("Gate", null, "Gate", "City"))
    }

    @Test fun preserveTheScriptAndNumbersOfTheConfirmedSign() {
        val gate = "द्वार ७"
        val direction = "హైదరాబాద్"
        assertEquals(LandmarkReadback.MATCH, compareLandmarkReadback(gate, direction, gate, direction))
        assertEquals(LandmarkReadback.DIFFERENT_LANDMARK,
            compareLandmarkReadback(gate, direction, "द्वार ९", direction))
    }
}
