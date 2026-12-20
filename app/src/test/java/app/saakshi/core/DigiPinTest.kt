package app.saakshi.core

import org.junit.Assert.*
import org.junit.Test
import java.util.Random

class DigiPinTest {
    @Test fun examplesFromIndiaPost() {
        assertEquals("4T396F42L7", DigiPin.encode(13.11179621, 80.20264269))
        val center = DigiPin.center("4P3JK852C9")!!
        assertEquals(12.971601, center.latitude, 0.00000051)
        assertEquals(77.594584, center.longitude, 0.00000051)
    }

    @Test fun oppositeCornersAndInvalidPoints() {
        assertEquals("LLLLLLLLLL", DigiPin.encode(2.5,63.5))
        assertEquals("8888888888", DigiPin.encode(38.5,99.5))
        assertNull(DigiPin.encode(Double.NaN, 84.0))
        assertNull(DigiPin.encode(28.0, null))
        assertNull(DigiPin.encode(39.0, 88.0))
        assertNull(DigiPin.encode(28.0, 63.4999))
        listOf("", "1234567890", "4P3J-K852C9", "zzzzzzzzzz").forEach { assertNull(DigiPin.center(it)) }
    }

    @Test fun tenThousandReproducibleRoundTrips() {
        val random = Random(803)
        repeat(10000) {
            val lat = 2.5 + random.nextDouble() * 36
            val lon = 63.5 + random.nextDouble() * 36
            val code = DigiPin.encode(lat, lon)!!
            val center = DigiPin.center(code)!!
            assertEquals(lat, center.latitude, 18.0 / (1 shl 20))
            assertEquals(lon, center.longitude, 18.0 / (1 shl 20))
            assertEquals(code, DigiPin.encode(center.latitude, center.longitude))
        }
    }

    @Test fun printedCoordinatesAndFamilyMapStayInTheMeasuredGridCell() {
        // These measured points round across different cell edges at five decimal places.
        val points = listOf(
            17.440102 to 78.3489, 17.4401 to 78.348881,
            17.440067291259766 to 78.34891510009766,
            2.4999999 to 63.5, 38.5 to 99.5000001,
        )
        for ((lat, lon) in points) {
            val relay = Relay(0, lat, lon)
            val printed = requireNotNull(relay.location)
            val (a, b) = printed.split(", ").map { it.toDouble() }
            assertEquals(DigiPin.encode(lat, lon), DigiPin.encode(a, b))
            assertEquals(lat, a, 0.000005)
            assertEquals(lon, b, 0.000005)
            for (lang in AppLanguage.entries) {
                assertTrue(printed in relay.summary(lang))
                assertTrue(printed in relay.callBrief(lang))
            }
            val sms = SummaryBuilder.buildFamilySms(RiderProfile(), lat, lon, null)
            assertTrue("https://maps.google.com/?q=" + printed.replace(" ", "") in sms)
        }
        assertEquals("17.44010, 78.34890", Relay(0, RoadDrill.LAT, RoadDrill.LON).location)
    }

    @Test fun codeAloneCannotEstablishTheRightCarriageway() {
        val pin = RoadDrill.code
        fun check(code: String, toward: String) = compareReadback(pin, RoadDrill.TOWARD, code, toward)
        assertEquals(Readback.INCOMPLETE, check(pin, ""))
        assertEquals(Readback.INVALID_CODE, check("0000000000", RoadDrill.TOWARD))
        assertEquals(Readback.DIFFERENT_CODE, check("4P3JK852C9", RoadDrill.TOWARD))
        assertEquals(Readback.DIFFERENT_DIRECTION, check(pin, RoadDrill.OTHER_SIDE))
        assertEquals(Readback.MATCH, check(pin.lowercase(), " Bengaluru "))
    }

    @Test fun publicReportCanLoseGpsAndStillPassTheRoadClue() {
        for (lang in AppLanguage.entries) {
            val r = Relay(0, RoadDrill.LAT, RoadDrill.LON, practice = true, toward = RoadDrill.TOWARD)
            assertTrue(r.summary(lang).contains(RoadDrill.code))
            val missing = r.copy(lon = null).summary(lang)
            assertFalse(missing.contains("DIGIPIN"))
            assertTrue(missing.contains(RoadDrill.TOWARD))
            assertFalse(r.copy(toward = "call 919876543210").summary(lang).contains("9876543210"))
        }
    }
}
