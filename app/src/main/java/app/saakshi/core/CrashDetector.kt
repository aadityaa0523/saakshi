package app.saakshi.core

import kotlin.math.sqrt

/**
 * One fused sensor + speed sample consumed by [CrashDetector].
 */
data class CrashSample(
    val timestampMs: Long,
    val accelMagnitudeG: Double,
    val gyroMagnitudeRadS: Double,
    val speedMps: Double,
    val pressureHpa: Double? = null,
    /** Age of the GPS speed observation when this motion event occurred. */
    val speedAgeMs: Long = 0L,
) {
    internal val speedMeasuredAtMs: Long get() = timestampMs - speedAgeMs
}

/**
 * Output emitted by [CrashDetector.process].
 */
sealed interface CrashDetectionEvent {
    data object None : CrashDetectionEvent
    data class Suspected(
        val impactTimestampMs: Long,
        val peakG: Double,
        val peakGyroRadS: Double,
    ) : CrashDetectionEvent

    data class StartCountdown(
        val report: SeverityReport,
    ) : CrashDetectionEvent

    data object CancelledToRiding : CrashDetectionEvent
}

/**
 * Pure Kotlin crash detector implementing:
 *  a) Impact > impactThresholdG (default 4 g), optionally preceded by free-fall (< 0.4 g)
 *  b) Speed drop: GPS speed > 15 km/h in the 5 s before impact and < 3 km/h within 5 s after
 *  c) Countdown starts only after 10 s of stillness (accel variance below threshold)
 */
class CrashDetector(
    private var impactThresholdG: Double = DEFAULT_IMPACT_THRESHOLD_G,
    private val freeFallThresholdG: Double = DEFAULT_FREE_FALL_G,
    private val preImpactMinSpeedMps: Double = PRE_IMPACT_SPEED_KMH / 3.6,
    private val postImpactMaxSpeedMps: Double = POST_IMPACT_SPEED_KMH / 3.6,
    private val speedWindowMs: Long = SPEED_WINDOW_MS,
    private val stillnessDurationMs: Long = STILLNESS_DURATION_MS,
    private val stillnessMaxVarianceG2: Double = STILLNESS_MAX_VARIANCE_G2,
    private val suspectedTimeoutMs: Long = SUSPECTED_TIMEOUT_MS,
) {
    private enum class Phase {
        MONITORING,
        IMPACT_WAIT_SPEED_DROP,
        SUSPECTED_WAIT_STILLNESS,
    }

    private data class TimedValue(val ts: Long, val value: Double)

    private var phase = Phase.MONITORING

    private val recentSpeeds = ArrayDeque<TimedValue>()
    private val recentFreeFalls = ArrayDeque<TimedValue>()
    private val stillnessAccel = ArrayDeque<TimedValue>()

    private var lastSampleMs: Long? = null
    private var impactTsMs: Long = 0L
    private var peakG: Double = 0.0
    private var peakGyro: Double = 0.0
    private var freeFallSeconds: Double = 0.0
    private var impactPressureHpa: Double? = null
    private var latestPressureHpa: Double? = null
    private var suspectedStartedTsMs: Long = 0L

    fun updateThresholdG(newThresholdG: Double) {
        impactThresholdG = newThresholdG.coerceIn(2.5, 12.0)
    }

    fun reset() {
        lastSampleMs = null
        phase = Phase.MONITORING
        recentSpeeds.clear()
        recentFreeFalls.clear()
        stillnessAccel.clear()
        impactTsMs = 0L
        peakG = 0.0
        peakGyro = 0.0
        freeFallSeconds = 0.0
        impactPressureHpa = null
        latestPressureHpa = null
        suspectedStartedTsMs = 0L
    }

    fun process(sample: CrashSample): CrashDetectionEvent {
        val ts = sample.timestampMs
        val previous = lastSampleMs
        val lastFix = recentSpeeds.lastOrNull()
        // A missing speed is never evidence of stopping. Gaps cannot count as stillness.
        if (ts < 0 || !sample.speedMps.isFinite() || sample.speedMps < 0 ||
            !sample.accelMagnitudeG.isFinite() || sample.accelMagnitudeG < 0 ||
            !sample.gyroMagnitudeRadS.isFinite() || sample.gyroMagnitudeRadS < 0 ||
            sample.speedAgeMs !in 0L..MAX_SPEED_AGE_MS || sample.speedAgeMs > ts ||
            (lastFix != null && (sample.speedMeasuredAtMs < lastFix.ts ||
                (sample.speedMeasuredAtMs == lastFix.ts && sample.speedMps != lastFix.value))) ||
            (previous != null && (ts <= previous || ts - previous > MAX_GAP_MS))
        ) {
            val suspected = phase == Phase.SUSPECTED_WAIT_STILLNESS
            reset()
            return if (suspected) CrashDetectionEvent.CancelledToRiding else CrashDetectionEvent.None
        }
        lastSampleMs = ts
        if (sample.pressureHpa?.isFinite() == true) {
            latestPressureHpa = sample.pressureHpa
        }

        // Maintain 5s rolling pre-impact speed buffer and 1.5s free-fall window
        // A GPS fix keeps its measurement time even when delivered to 50 motion events.
        if (lastFix?.ts != sample.speedMeasuredAtMs) {
            recentSpeeds.addLast(TimedValue(sample.speedMeasuredAtMs, sample.speedMps))
        }
        while (recentSpeeds.isNotEmpty() && ts - recentSpeeds.first().ts > speedWindowMs) {
            recentSpeeds.removeFirst()
        }

        if (sample.accelMagnitudeG < freeFallThresholdG) {
            recentFreeFalls.addLast(TimedValue(ts, sample.accelMagnitudeG))
        }
        while (recentFreeFalls.isNotEmpty() && ts - recentFreeFalls.first().ts > FREE_FALL_LOOKBACK_MS) {
            recentFreeFalls.removeFirst()
        }

        return when (phase) {
            Phase.MONITORING -> handleMonitoring(sample)
            Phase.IMPACT_WAIT_SPEED_DROP -> handleWaitSpeedDrop(sample)
            Phase.SUSPECTED_WAIT_STILLNESS -> handleWaitStillness(sample)
        }
    }

    private fun handleMonitoring(sample: CrashSample): CrashDetectionEvent {
        if (sample.accelMagnitudeG <= impactThresholdG) {
            return CrashDetectionEvent.None
        }

        val maxSpeedBefore = recentSpeeds.asSequence().filter { it.ts < sample.timestampMs }.maxOfOrNull { it.value } ?: 0.0
        if (maxSpeedBefore <= preImpactMinSpeedMps) {
            // Not moving at riding speed (e.g. dropped phone while walking or stationary).
            return CrashDetectionEvent.None
        }

        impactTsMs = sample.timestampMs
        peakG = sample.accelMagnitudeG
        peakGyro = sample.gyroMagnitudeRadS
        impactPressureHpa = latestPressureHpa
        freeFallSeconds = computeFreeFallSeconds()
        phase = Phase.IMPACT_WAIT_SPEED_DROP

        // If speed is already < 3 km/h on the impact sample itself, declare SUSPECTED immediately.
        if (sample.speedMps < postImpactMaxSpeedMps && sample.speedMeasuredAtMs >= impactTsMs) {
            return enterSuspected(sample)
        }
        return CrashDetectionEvent.None
    }

    private fun handleWaitSpeedDrop(sample: CrashSample): CrashDetectionEvent {
        if (sample.accelMagnitudeG > peakG) peakG = sample.accelMagnitudeG
        if (sample.gyroMagnitudeRadS > peakGyro) peakGyro = sample.gyroMagnitudeRadS

        val elapsed = sample.timestampMs - impactTsMs
        if (elapsed > speedWindowMs) {
            // Speed stayed high (pothole / speed breaker) -> ignore.
            resetToMonitoringPreservingHistory()
            return CrashDetectionEvent.None
        }

        if (sample.speedMps < postImpactMaxSpeedMps && sample.speedMeasuredAtMs >= impactTsMs &&
            sample.speedMeasuredAtMs - impactTsMs <= speedWindowMs
        ) {
            return enterSuspected(sample)
        }
        return CrashDetectionEvent.None
    }

    private fun enterSuspected(sample: CrashSample): CrashDetectionEvent {
        phase = Phase.SUSPECTED_WAIT_STILLNESS
        suspectedStartedTsMs = sample.timestampMs
        stillnessAccel.clear()
        stillnessAccel.addLast(TimedValue(sample.timestampMs, sample.accelMagnitudeG))
        return CrashDetectionEvent.Suspected(
            impactTimestampMs = impactTsMs,
            peakG = peakG,
            peakGyroRadS = peakGyro,
        )
    }

    private fun handleWaitStillness(sample: CrashSample): CrashDetectionEvent {
        val ts = sample.timestampMs

        // Rider resumed moving -> false alarm, return to RIDING.
        if (sample.speedMps > preImpactMinSpeedMps) {
            resetToMonitoringPreservingHistory()
            return CrashDetectionEvent.CancelledToRiding
        }

        if (ts - suspectedStartedTsMs > suspectedTimeoutMs) {
            resetToMonitoringPreservingHistory()
            return CrashDetectionEvent.CancelledToRiding
        }

        if (sample.speedMps >= postImpactMaxSpeedMps || sample.gyroMagnitudeRadS > 1.0 ||
            sample.accelMagnitudeG !in 0.65..1.35
        ) {
            stillnessAccel.clear()
            return CrashDetectionEvent.None
        }
        stillnessAccel.addLast(TimedValue(ts, sample.accelMagnitudeG))
        while (stillnessAccel.size > 2 && ts - stillnessAccel.first().ts > stillnessDurationMs) {
            val secondTs = stillnessAccel.elementAt(1).ts
            if (ts - secondTs >= stillnessDurationMs) {
                stillnessAccel.removeFirst()
            } else {
                break
            }
        }

        val spanMs = stillnessAccel.last().ts - stillnessAccel.first().ts
        if (spanMs >= stillnessDurationMs && stillnessAccel.size >= MIN_STILLNESS_SAMPLES) {
            val variance = computeVariance(stillnessAccel)
            if (variance < stillnessMaxVarianceG2 && sample.speedMps < postImpactMaxSpeedMps) {
                val pressureDelta = if (impactPressureHpa != null && latestPressureHpa != null) {
                    latestPressureHpa!! - impactPressureHpa!!
                } else {
                    null
                }
                val report = SeverityEstimator.estimate(
                    peakG = peakG,
                    peakGyroRadS = peakGyro,
                    freeFallSeconds = freeFallSeconds,
                    noMovementSeconds = spanMs / 1000.0,
                    pressureDeltaHpa = pressureDelta,
                )
                resetToMonitoringPreservingHistory()
                return CrashDetectionEvent.StartCountdown(report)
            }
        }
        return CrashDetectionEvent.None
    }

    private fun computeFreeFallSeconds(): Double {
        if (recentFreeFalls.size < 2) return 0.0
        val spanMs = (recentFreeFalls.last().ts - recentFreeFalls.first().ts).coerceAtLeast(0L)
        return spanMs / 1000.0
    }

    private fun resetToMonitoringPreservingHistory() {
        phase = Phase.MONITORING
        stillnessAccel.clear()
        impactTsMs = 0L
        peakG = 0.0
        peakGyro = 0.0
        freeFallSeconds = 0.0
        impactPressureHpa = null
        suspectedStartedTsMs = 0L
    }

    companion object {
        private const val MAX_GAP_MS = 1_500L
        private const val MAX_SPEED_AGE_MS = 3_000L
        const val DEFAULT_IMPACT_THRESHOLD_G = 4.0
        const val DEFAULT_FREE_FALL_G = 0.4
        const val PRE_IMPACT_SPEED_KMH = 15.0
        const val POST_IMPACT_SPEED_KMH = 3.0
        const val SPEED_WINDOW_MS = 5_000L
        const val STILLNESS_DURATION_MS = 10_000L
        const val STILLNESS_MAX_VARIANCE_G2 = 0.04
        const val SUSPECTED_TIMEOUT_MS = 30_000L
        private const val FREE_FALL_LOOKBACK_MS = 1_500L
        private const val MIN_STILLNESS_SAMPLES = 10
        private const val EARTH_GRAVITY = 9.80665

        fun magnitude3d(x: Double, y: Double, z: Double): Double =
            sqrt(x * x + y * y + z * z)

        fun accelMps2ToG(x: Double, y: Double, z: Double): Double =
            magnitude3d(x, y, z) / EARTH_GRAVITY

        private fun computeVariance(values: Iterable<TimedValue>): Double {
            var count = 0
            var mean = 0.0
            var m2 = 0.0
            for (item in values) {
                count++
                val delta = item.value - mean
                mean += delta / count
                val delta2 = item.value - mean
                m2 += delta * delta2
            }
            return if (count <= 1) 0.0 else m2 / count
        }
    }
}

/**
 * Pure Kotlin CSV parser for crash trace playback.
 * Expected header: timestamp_ms,ax,ay,az,gx,gy,gz,speed_mps[,pressure_hpa]
 */
object CrashTraceCsvParser {
    fun parseLines(lines: Sequence<String>): List<CrashSample> {
        val out = mutableListOf<CrashSample>()
        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("timestamp")) continue
            val cols = line.split(',')
            if (cols.size < 8) continue
            val ts = cols[0].toLongOrNull() ?: continue
            val ax = cols[1].toDoubleOrNull() ?: continue
            val ay = cols[2].toDoubleOrNull() ?: continue
            val az = cols[3].toDoubleOrNull() ?: continue
            val gx = cols[4].toDoubleOrNull() ?: continue
            val gy = cols[5].toDoubleOrNull() ?: continue
            val gz = cols[6].toDoubleOrNull() ?: continue
            val speed = cols[7].toDoubleOrNull() ?: continue
            val pressure = cols.getOrNull(8)?.toDoubleOrNull()
            out.add(
                CrashSample(
                    timestampMs = ts,
                    accelMagnitudeG = CrashDetector.accelMps2ToG(ax, ay, az),
                    gyroMagnitudeRadS = CrashDetector.magnitude3d(gx, gy, gz),
                    speedMps = speed,
                    pressureHpa = pressure,
                ),
            )
        }
        return out
    }
}
