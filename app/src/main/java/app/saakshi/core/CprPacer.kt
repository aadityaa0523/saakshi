package app.saakshi.core

/**
 * One beat emitted by [CprPacer].
 * Default CPR mode is hands-only (110 BPM continuous compressions).
 */
data class CprBeatEvent(
    val beatIndex: Int, // 1..30
    val cycleNumber: Int,
    val promptTwoBreaths: Boolean,
)

/**
 * Pure Kotlin 110 BPM CPR compression pacer using exact nanosecond accumulation
 * so long runs stay locked at 110.0 BPM without integer-millisecond drift.
 * No accelerometer depth claims are made.
 */
class CprPacer(
    val targetBpm: Double = DEFAULT_BPM,
    val compressionsPerCycle: Int = DEFAULT_CYCLE_BEATS,
) {
    private val beatIntervalNs: Long = ((60.0 / targetBpm) * 1_000_000_000.0).toLong()

    var includeRescueBreaths: Boolean = false
    private var started = false
    private var nextBeatNs: Long = 0L
    private var beatInCycle: Int = 0
    private var cycleNumber: Int = 1

    fun reset() {
        started = false
        nextBeatNs = 0L
        beatInCycle = 0
        cycleNumber = 1
    }

    /**
     * Advances the pacer to [nowNs] and returns a [CprBeatEvent] if a beat is due.
     */
    fun pollBeat(nowNs: Long): CprBeatEvent? {
        if (!started) {
            started = true
            nextBeatNs = nowNs + beatIntervalNs
            beatInCycle = 1
            return CprBeatEvent(
                beatIndex = 1,
                cycleNumber = cycleNumber,
                promptTwoBreaths = false,
            )
        }
        if (nowNs < nextBeatNs) return null

        // Advance one beat interval deterministically without accumulating drift.
        nextBeatNs += beatIntervalNs
        if (nextBeatNs <= nowNs) {
            // Resync cleanly if thread was paused longer than one beat.
            nextBeatNs = nowNs + beatIntervalNs
        }

        beatInCycle++
        var breathsPrompt = false
        if (beatInCycle > compressionsPerCycle) {
            beatInCycle = 1
            cycleNumber++
        } else if (includeRescueBreaths && beatInCycle == compressionsPerCycle) {
            breathsPrompt = true
        }

        return CprBeatEvent(
            beatIndex = beatInCycle,
            cycleNumber = cycleNumber,
            promptTwoBreaths = breathsPrompt,
        )
    }

    fun nextBeatDelayMs(nowNs: Long): Long {
        if (!started) return 0L
        return ((nextBeatNs - nowNs).coerceAtLeast(0L) / 1_000_000L)
    }

    companion object {
        const val DEFAULT_BPM = 110.0
        const val DEFAULT_CYCLE_BEATS = 30
    }
}
