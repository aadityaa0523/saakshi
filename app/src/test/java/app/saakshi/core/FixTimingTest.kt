package app.saakshi.core

import app.saakshi.service.RescueController
import org.junit.Assert.assertEquals
import org.junit.Test

class FixTimingTest {
    private val epoch = 1_798_000_000_000L

    private fun RescueController.feed(t: Long, speed: Double, age: Long = 0, g: Double = 1.0) {
        onCrashSample(CrashSample(epoch + t, g, 0.1, speed, speedAgeMs = age))
    }

    @Test fun preImpactStopCannotStartCountdownEvenIfRepeatedAfterImpact() {
        val ride = RescueController()
        ride.startRide()
        ride.feed(0, 9.0)
        ride.feed(500, 0.0)
        ride.feed(1000, 0.0, 500, g = 6.0)
        for (t in 1100L..3500L step 100) ride.feed(t, 0.0, t - 500)
        assertEquals(RescueState.RIDING, ride.snapshot.value.state)
        ride.feed(3600, 0.0, 100)
        assertEquals(RescueState.SUSPECTED, ride.snapshot.value.state)
        assertEquals(epoch + 1000, ride.snapshot.value.crashTimestampMs)
        for (t in 3700L..14000L step 100) ride.feed(t, 0.0, t % 500)
        assertEquals(RescueState.COUNTDOWN, ride.snapshot.value.state)
    }

    @Test fun anOldFastFixCannotExtendTheFiveSecondLookback() {
        val ride = RescueController()
        ride.startRide()
        for (t in 0L..3000L step 500) ride.feed(t, 9.0, t)
        for (t in 3500L..5000L step 500) ride.feed(t, 1.0)
        ride.feed(5100, 0.0, g = 6.0)
        assertEquals(RescueState.RIDING, ride.snapshot.value.state)
    }

    @Test fun lateDropWithContinuousMotionDoesNotCount() {
        val ride = RescueController()
        ride.startRide()
        ride.feed(0, 9.0)
        ride.feed(500, 9.0, g = 6.0)
        for (t in 1000L..5500L step 500) ride.feed(t, 9.0)
        ride.feed(5501, 0.0)
        assertEquals(RescueState.RIDING, ride.snapshot.value.state)
    }

    @Test fun impossibleOrRegressingFixResetsSuspicion() {
        for (age in listOf(-1L, 3001L, 501L)) {
            val ride = RescueController()
            ride.startRide()
            ride.feed(0, 9.0)
            ride.feed(500, 0.0, g = 6.0)
            assertEquals(RescueState.SUSPECTED, ride.snapshot.value.state)
            ride.feed(1000, 0.0, age)
            assertEquals(RescueState.RIDING, ride.snapshot.value.state)
        }
    }
}
