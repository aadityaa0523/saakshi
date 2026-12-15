package app.saakshi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HospitalTrackerTest {

    private fun loadHyderabadHospitals(): List<HospitalEntry> {
        val file = listOf(
            File("src/main/assets/hospitals/hyderabad.json"),
            File("app/src/main/assets/hospitals/hyderabad.json"),
        ).firstOrNull { it.exists() } ?: error("hyderabad.json not found")
        return HospitalTracker.parseHospitalsJson(file.readText())
    }

    @Test
    fun `bundled hyderabad hospital dataset loads and resolves nearest hospital`() {
        val hospitals = loadHyderabadHospitals()
        assertTrue(hospitals.size >= 15)

        val tracker = HospitalTracker(hospitals)
        val nearest = tracker.nearestHospital(17.4426, 78.3665) // AIG Gachibowli
        assertNotNull(nearest)
        assertTrue(nearest!!.hospital.name.contains("AIG"))
        assertTrue(nearest.distanceMeters < 50.0)
    }

    @Test
    fun `arrival triggers only after 60s within 150m and sets golden hour correctly`() {
        val tracker = HospitalTracker(loadHyderabadHospitals())
        val crashTs = 1_000_000L

        // Within 150 m of AIG Hospitals for < 60 s -> null
        assertNull(tracker.update(17.4426, 78.3665, crashTs + 60_000L, crashTs))
        assertNull(tracker.update(17.4426, 78.3665, crashTs + 119_000L, crashTs))

        // At 60 s dwell -> arrives within golden hour (2 min < 60 min)
        val arrival = tracker.update(17.4426, 78.3665, crashTs + 120_000L, crashTs)
        assertNotNull(arrival)
        assertTrue(arrival!!.withinGoldenHour)
        assertEquals(2L, arrival.minutesSinceCrash)

        // > 60 min after crash -> withinGoldenHour is false
        val lateTracker = HospitalTracker(loadHyderabadHospitals())
        assertNull(lateTracker.update(17.4426, 78.3665, crashTs + 65 * 60_000L, crashTs))
        val lateArrival = lateTracker.update(17.4426, 78.3665, crashTs + 66 * 60_000L, crashTs)
        assertNotNull(lateArrival)
        assertFalse(lateArrival!!.withinGoldenHour)
    }
}
