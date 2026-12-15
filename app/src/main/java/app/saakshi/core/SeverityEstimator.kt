package app.saakshi.core

/**
 * Severity flags derived purely from crash kinematics and stillness.
 */
enum class SeverityFlag {
    HIGH_IMPACT,
    LONG_FALL,
    NO_MOVEMENT,
}

/**
 * Kinematic summary of a detected crash event.
 * Fall height is an estimate computed from free-fall duration (h = 0.5 * 9.81 * t^2).
 */
data class SeverityReport(
    val peakG: Double,
    val peakGyroRadS: Double,
    val freeFallSeconds: Double,
    val estimatedFallHeightMeters: Double,
    val noMovementSeconds: Double,
    val pressureDeltaHpa: Double? = null,
    val flags: Set<SeverityFlag>,
)

/**
 * Pure Kotlin crash severity estimator.
 */
object SeverityEstimator {
    private const val GRAVITY_MPS2 = 9.81
    private const val HIGH_IMPACT_G = 6.0
    private const val LONG_FALL_SEC = 0.45
    private const val NO_MOVEMENT_SEC = 10.0

    fun estimate(
        peakG: Double,
        peakGyroRadS: Double,
        freeFallSeconds: Double,
        noMovementSeconds: Double,
        pressureDeltaHpa: Double? = null,
    ): SeverityReport {
        val safeFreeFall = freeFallSeconds.coerceAtLeast(0.0)
        val estimatedHeight = 0.5 * GRAVITY_MPS2 * safeFreeFall * safeFreeFall

        val flags = buildSet {
            if (peakG >= HIGH_IMPACT_G) add(SeverityFlag.HIGH_IMPACT)
            if (safeFreeFall >= LONG_FALL_SEC || estimatedHeight >= 1.0) add(SeverityFlag.LONG_FALL)
            if (noMovementSeconds >= NO_MOVEMENT_SEC) add(SeverityFlag.NO_MOVEMENT)
        }

        return SeverityReport(
            peakG = peakG,
            peakGyroRadS = peakGyroRadS,
            freeFallSeconds = safeFreeFall,
            estimatedFallHeightMeters = estimatedHeight,
            noMovementSeconds = noMovementSeconds,
            pressureDeltaHpa = pressureDeltaHpa,
            flags = flags,
        )
    }
}
