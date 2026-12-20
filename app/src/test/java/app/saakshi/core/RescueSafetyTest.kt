package app.saakshi.core

import app.saakshi.service.RescueController
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class RescueSafetyTest {
    private val report = SeverityEstimator.estimate(6.5, 4.0, 0.5, 10.0)

    @Test fun onlyTheImpactTraceStartsAnAlert() {
        val trace = File("src/main/assets/traces/crash_01.csv").bufferedReader()
            .useLines { CrashTraceCsvParser.parseLines(it) }
        for (scenario in Practice.entries) {
            val detector = CrashDetector()
            val events = scenario.samples(trace).map(detector::process)
            assertTrue(events.isNotEmpty())
            assertEquals(scenario.name, if (scenario == Practice.IMPACT) 1 else 0,
                events.count { it is CrashDetectionEvent.StartCountdown })
        }
    }

    @Test fun intermittentOrInvalidMotionCannotFinishStillness() {
        for (bad in listOf(CrashSample(7_000, 1.0, 0.0, 0.0), CrashSample(1_300, 1.0, 0.0, 0.0),
            CrashSample(1_800, Double.NaN, 0.0, 0.0), CrashSample(1_800, 1.0, 0.0, -1.0))) {
            val detector = CrashDetector()
            detector.process(CrashSample(1000, 1.0, 0.0, 10.0))
            assertTrue(detector.process(CrashSample(1500, 7.0, 0.0, 0.1)) is CrashDetectionEvent.Suspected)
            assertEquals(CrashDetectionEvent.CancelledToRiding, detector.process(bad))
        }
    }

    @Test fun highRotationDoesNotCountAsStillness() {
        val detector = CrashDetector()
        detector.process(CrashSample(1000, 1.0, 0.0, 10.0))
        detector.process(CrashSample(1500, 7.0, 0.0, 0.1))
        for (t in 2000L..15000L step 500L)
            assertFalse(detector.process(CrashSample(t, 1.0, 3.0, 0.0)) is CrashDetectionEvent.StartCountdown)
    }

    @Test fun staleOrInvalidLocationNeverSuppliesStoppedSpeed() {
        val fix = RideFix(10_000L, 17.4, 78.3, 0.0, 12f, 0.3f)
        assertEquals(0.0, fix.reliableSpeed(13_000L)!!, 0.001)
        assertNull(fix.reliableSpeed(13_001L))
        assertNull(fix.reliableSpeed(9_999L))
        listOf(fix.copy(speedMps = null), fix.copy(lat = Double.NaN), fix.copy(lon = -190.0),
            fix.copy(accuracyMeters = 51f), fix.copy(speedAccuracyMps = 4f), fix.copy(speedAccuracyMps = null),
            fix.copy(speedMps = Double.POSITIVE_INFINITY), fix.copy(speedMps = -1.0),
        ).forEach { assertNull(it.reliableSpeed(10_001)) }
    }

    @Test fun doubleStartsAndStaleCallbacksCannotOverwriteAnAlert() {
        var sends = 0
        val c = RescueController()
        c.onRescueStarted = { sends++ }
        c.startRide()
        c.beginCountdown(report, 17.3, 78.3)
        c.tickCountdown(7)
        c.startRide()
        c.beginCountdown(report, 9.0, 8.0)
        c.stopRide()
        assertEquals(23, c.snapshot.value.countdownSecondsRemaining)
        c.tickCountdown(50)
        c.onCountdownExpired()
        c.startRide()
        assertEquals(RescueState.RESCUE, c.snapshot.value.state)
        assertEquals(1, sends)
        c.closeIncident()
        c.cancelRescue()
        c.startRide()
        assertNull(c.snapshot.value.crashLat)
        assertEquals(1, c.snapshot.value.logEntries.size)
    }

    @Test fun helpButtonAndAnOldCancelTapCannotUndoAnActiveRescue() {
        val c = RescueController()
        var starts = 0
        c.onRescueStarted = { starts++ }
        c.startRide()
        c.beginCountdown(report)
        c.tickCountdown(4)
        c.onCountdownExpired(requestedEarly = true)
        c.cancelRescue()
        c.tickCountdown(30)
        assertEquals(RescueState.RESCUE, c.snapshot.value.state)
        assertEquals(1, starts)
        val event = c.snapshot.value.logEntries.single { it.type == ProofEventType.COUNTDOWN_EXPIRED }
        assertEquals("help_button", event.payload["trigger"])
        assertEquals("4", event.payload["countdownSec"])
    }

    @Test fun cancellationCannotReuseLocationOrTriggerDelayedSms() {
        val c = RescueController()
        c.onRescueStarted = { fail("cancelled incident started") }
        c.startRide()
        c.beginCountdown(report, 17.4, 78.3)
        c.cancelRescue()
        c.onCountdownExpired()
        assertEquals(RescueState.RIDING, c.snapshot.value.state)
        assertNull(c.snapshot.value.crashLon)
        assertEquals(0L, c.snapshot.value.crashTimestampMs)
    }

    @Test fun theHandoffDefaultsToUnknownInEveryLanguage() {
        val card = Relay(1_700_000_000_000L, Double.NaN, 88.0, practice = true)
        for (lang in AppLanguage.entries) {
            val text = card.summary(lang)
            assertTrue(text.contains(Observation.UNKNOWN.label(lang)))
            assertFalse(text.contains("NaN"))
            assertTrue(text.contains("IST"))
            assertTrue(text.toByteArray().size < 720)
            assertNotEquals(text, card.copy(connected = Observation.YES).summary(lang))
        }
        assertNull(card.copy(lat = 12.0, lon = null).location)
        assertTrue(card.summary(AppLanguage.ENGLISH).contains("DO NOT CALL"))
        assertEquals("0.00000, -1.00000", card.copy(lat = 0.0, lon = -1.0).location)
    }

    @Test fun duplicateFormattedContactsOnlyGetOneAlert() {
        val contacts = listOf("98765 43210", "+91-9876543210", "91++12345678", "112", "*1234567890#",
            "9876543210 ext 999", "123456", "123456789012345678").map { EmergencyContact("Family", it) }
        assertEquals(1, RiderProfile(emergencyContacts = contacts).validContacts().size)
    }

    @Test fun proximityRequiresTransportAndContinuousFreshPositions() {
        var now = 50_000L
        val tracker = HospitalTracker(listOf(HospitalEntry("Test", 17.0, 78.0)))
        val c = RescueController(clockMs = { now }, hospitalTracker = tracker)
        c.startRide()
        c.beginCountdown(report, 17.0, 78.0)
        c.onCountdownExpired()
        fun fix() = c.updateLocation(17.0, 78.0, 0.0)
        repeat(62) { now += 1_000; fix() }
        assertNull(c.snapshot.value.hospitalArrival)
        c.startTransport()
        fix()
        now += 70_000
        fix()
        assertNull(c.snapshot.value.hospitalArrival)
        repeat(60) { now += 1_000; fix() }
        assertNotNull(c.snapshot.value.hospitalArrival)
    }
}
