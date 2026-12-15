package app.saakshi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeverityEstimatorTest {

    @Test
    fun `estimate computes fall height and flags accurately`() {
        // h = 0.5 * 9.81 * 0.6^2 = 1.7658 m
        val report = SeverityEstimator.estimate(
            peakG = 7.4,
            peakGyroRadS = 9.2,
            freeFallSeconds = 0.6,
            noMovementSeconds = 11.0,
            pressureDeltaHpa = 0.14,
        )

        assertEquals(1.7658, report.estimatedFallHeightMeters, 0.001)
        assertTrue(report.flags.contains(SeverityFlag.HIGH_IMPACT))
        assertTrue(report.flags.contains(SeverityFlag.LONG_FALL))
        assertTrue(report.flags.contains(SeverityFlag.NO_MOVEMENT))
        assertEquals(0.14, report.pressureDeltaHpa!!, 0.0001)
    }

    @Test
    fun `estimate omits flags below thresholds`() {
        val report = SeverityEstimator.estimate(
            peakG = 4.3,
            peakGyroRadS = 2.0,
            freeFallSeconds = 0.1,
            noMovementSeconds = 5.0,
        )

        assertFalse(report.flags.contains(SeverityFlag.HIGH_IMPACT))
        assertFalse(report.flags.contains(SeverityFlag.LONG_FALL))
        assertFalse(report.flags.contains(SeverityFlag.NO_MOVEMENT))
    }
}
