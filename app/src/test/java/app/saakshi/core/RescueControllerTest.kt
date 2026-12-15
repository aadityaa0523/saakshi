package app.saakshi.core

import app.cash.turbine.test
import app.saakshi.service.RescueController
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
}
