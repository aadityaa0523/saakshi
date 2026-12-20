package app.saakshi.service

import app.saakshi.core.CrashSample
import app.saakshi.core.HospitalEntry
import app.saakshi.core.HospitalTracker
import app.saakshi.core.ProofEventType
import app.saakshi.core.RescueState
import app.saakshi.core.SeverityEstimator
import org.junit.Assert.*
import org.junit.Test

class RideLifecycleTest {
    private val report = SeverityEstimator.estimate(6.5, 4.0, 0.5, 10.0)

    @Test fun locationStartupFailureEndsMonitoringAndAllowsCleanRetry() {
        val controller = RescueController()
        controller.startRide()
        controller.updateLocation(17.4, 78.3, 7.0)
        controller.rideFailed("GPS unavailable")
        val stopped = controller.snapshot.value
        assertEquals(RescueState.IDLE, stopped.state)
        assertEquals("GPS unavailable", stopped.rideError)
        assertFalse(stopped.speedAvailable)
        assertNull(stopped.currentLat)
        controller.startRide()
        assertNull(controller.snapshot.value.rideError)
    }

    @Test fun cancellationAfterMonitoringStopsDoesNotResumeAPhantomRide() {
        val controller = RescueController()
        controller.startRide()
        controller.beginCountdown(report, 17.4, 78.3)
        controller.rideFailed("Monitoring stopped")
        assertEquals(RescueState.COUNTDOWN, controller.snapshot.value.state)
        controller.cancelRescue()
        controller.tickCountdown(30)
        val snap = controller.snapshot.value
        assertEquals(RescueState.IDLE, snap.state)
        assertEquals("Monitoring stopped", snap.rideError)
        assertNull(snap.crashLat)
    }

    @Test fun serviceFailureDoesNotDismissOrRepeatAConfirmedAlert() {
        var alerts = 0
        val controller = RescueController()
        controller.onRescueStarted = { alerts++ }
        controller.startRide()
        controller.beginCountdown(report, 17.4, 78.3)
        controller.rideFailed("Monitoring stopped")
        controller.tickCountdown(30)
        controller.rideFailed("Monitoring stopped")
        controller.onCountdownExpired()
        assertEquals(1, alerts)
        assertEquals(RescueState.RESCUE, controller.snapshot.value.state)
        assertEquals(17.4, controller.snapshot.value.crashLat!!, 0.0)
    }

    @Test fun rejectedCandidateLeavesOnlyItsHistoricalRecord() {
        for (reason in listOf("speed", "motion", "gps")) {
            val controller = RescueController()
            controller.startRide()
            controller.onCrashSample(CrashSample(1_000, 1.0, 0.0, 10.0), 17.4, 78.3)
            controller.onCrashSample(CrashSample(1_500, 7.0, 0.0, 0.0), 17.4, 78.3)
            assertEquals(RescueState.SUSPECTED, controller.snapshot.value.state)
            when (reason) {
                "speed" -> controller.updateLocation(17.5, 78.4, Double.NaN)
                "motion" -> controller.onCrashSample(CrashSample(2_000, 1.0, 0.0, 8.0))
                "gps" -> controller.signalLost()
            }
            val snap = controller.snapshot.value
            assertEquals(RescueState.RIDING, snap.state)
            assertNull(snap.crashLat)
            assertNull(snap.crashLon)
            assertEquals(0L, snap.crashTimestampMs)
            assertEquals(1, snap.logEntries.count { it.type == ProofEventType.CRASH })
        }
    }

    @Test fun transportNeedsContinuousPositionsButDoesNotRequireSpeed() {
        var now = 50_000L
        val tracker = HospitalTracker(listOf(HospitalEntry("Test", 17.0, 78.0)))
        val controller = RescueController(clockMs = { now }, hospitalTracker = tracker)
        controller.startRide()
        controller.beginCountdown(report, 17.1, 78.1)
        controller.onCountdownExpired()
        controller.startTransport()
        fun fix() {
            now += 1_000
            controller.updateLocation(17.0, 78.0, Double.NaN)
            controller.signalLost(positionLost = false)
        }
        repeat(50) { fix() }
        assertNotNull(controller.snapshot.value.nearestHospital)
        assertFalse(controller.snapshot.value.speedAvailable)
        controller.signalLost()
        assertNull(controller.snapshot.value.nearestHospital)
        repeat(60) { fix() }
        assertNull(controller.snapshot.value.hospitalArrival)
        fix()
        assertNotNull(controller.snapshot.value.hospitalArrival)
        assertEquals(17.1, controller.snapshot.value.crashLat!!, 0.0)
    }
}
