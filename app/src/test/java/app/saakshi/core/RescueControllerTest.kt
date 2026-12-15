package app.saakshi.core

import app.cash.turbine.test
import app.saakshi.service.RescueController
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RescueControllerTest {

    @Test
    fun `startRide and stopRide emit state updates and append ProofChain entries`() = runTest {
        var now = 1_000L
        val controller = RescueController(clockMs = { now })

        controller.snapshot.test {
            val initial = awaitItem()
            assertEquals(RescueState.IDLE, initial.state)
            assertEquals(0, initial.logEntries.size)

            now = 2_000L
            controller.startRide()
            val riding = awaitItem()
            assertEquals(RescueState.RIDING, riding.state)
            assertEquals(1, riding.logEntries.size)
            assertEquals("RIDING", riding.logEntries[0].payload["to"])

            now = 3_000L
            controller.stopRide()
            val stopped = awaitItem()
            assertEquals(RescueState.IDLE, stopped.state)
            assertEquals(2, stopped.logEntries.size)
            assertEquals("IDLE", stopped.logEntries[1].payload["to"])
        }
    }

    @Test
    fun `cancelling countdown returns to RIDING and logs false alarm`() {
        var now = 10_000L
        val controller = RescueController(clockMs = { now })
        controller.startRide()

        val report = SeverityEstimator.estimate(6.5, 4.0, 0.5, 10.0)
        now = 20_000L
        controller.beginCountdown(report, lat = 17.4, lon = 78.3)
        assertEquals(RescueState.COUNTDOWN, controller.snapshot.value.state)

        now = 25_000L
        controller.cancelRescue()
        val snap = controller.snapshot.value
        assertEquals(RescueState.RIDING, snap.state)
        assertTrue(snap.logEntries.any { it.payload["to"] == "CANCELLED" })
        assertTrue(snap.logEntries.last().payload["reason"] == "false_alarm_returned_to_riding")
    }

    @Test
    fun `30s countdown expiry transitions to RESCUE BEACON and logs COUNTDOWN_EXPIRED`() {
        var now = 10_000L
        val controller = RescueController(clockMs = { now })
        controller.startRide()

        val report = SeverityEstimator.estimate(7.0, 5.0, 0.5, 10.0)
        controller.beginCountdown(report, lat = 17.4, lon = 78.3)

        repeat(30) {
            now += 1_000L
            controller.tickCountdown()
        }

        val snap = controller.snapshot.value
        assertEquals(RescueState.RESCUE, snap.state)
        assertEquals(RescueSubState.BEACON, snap.subState)
        assertEquals(0, snap.countdownSecondsRemaining)
        assertTrue(snap.logEntries.any { it.type == ProofEventType.COUNTDOWN_EXPIRED })
    }
}
