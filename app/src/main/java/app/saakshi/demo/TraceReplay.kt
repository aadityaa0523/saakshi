package app.saakshi.demo

import android.content.Context
import app.saakshi.core.CrashTraceCsvParser
import app.saakshi.service.RescueController
import kotlinx.coroutines.delay

/**
 * Replays recorded CSV traces from assets through the exact same RescueController / CrashDetector pipeline.
 */
object TraceReplay {
    const val DEFAULT_TRACE_ASSET = "traces/crash_01.csv"

    // Sample crash coordinates in Hyderabad for trace replay when GPS hasn't fixed yet.
    const val DEMO_LAT = 17.4401
    const val DEMO_LON = 78.3489

    suspend fun replayAsset(
        context: Context,
        rescueController: RescueController,
        assetPath: String = DEFAULT_TRACE_ASSET,
        speedMultiplier: Int = 20,
    ): Int {
        val samples = context.assets.open(assetPath).bufferedReader().useLines { lines ->
            CrashTraceCsvParser.parseLines(lines)
        }
        if (samples.isEmpty()) return 0

        rescueController.startRide()
        var prevTs = samples.first().timestampMs
        for (sample in samples) {
            val deltaMs = (sample.timestampMs - prevTs).coerceAtLeast(0L)
            prevTs = sample.timestampMs
            if (deltaMs > 0L) {
                delay((deltaMs / speedMultiplier.coerceAtLeast(1)).coerceAtLeast(5L))
            }
            rescueController.onCrashSample(
                sample = sample,
                lat = DEMO_LAT,
                lon = DEMO_LON,
            )
        }
        return samples.size
    }
}
