package app.saakshi.demo

import android.content.Context
import app.saakshi.core.CrashTraceCsvParser
import app.saakshi.core.HospitalEntry
import app.saakshi.core.RescueState
import app.saakshi.service.RescueController
import kotlinx.coroutines.delay

/**
 * Replays recorded CSV traces and simulates end-to-end crash -> rescue -> hospital arrival
 * for judges and demo recordings.
 */
object TraceReplay {
    const val DEFAULT_TRACE_ASSET = "traces/crash_01.csv"

    // Sample crash coordinates in Hyderabad (Gachibowli) for trace replay.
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

    /**
     * Runs the complete end-to-end story:
     * trace replay -> fast-forwarded countdown -> RESCUE -> helper joins -> simulated GPS route -> hospital arrival.
     */
    suspend fun runFullStoryDemo(
        context: Context,
        rescueController: RescueController,
    ) {
        replayAsset(context, rescueController, speedMultiplier = 40)

        // Allow judges to see the lock-screen countdown briefly, then complete countdown.
        delay(2_500L)
        if (rescueController.snapshot.value.state == RescueState.COUNTDOWN) {
            rescueController.onCountdownExpired()
        }

        delay(1_500L)
        if (rescueController.snapshot.value.state == RescueState.RESCUE) {
            rescueController.recordHelperJoined("Rah-Veer Helper", photoSha256 = null)
            rescueController.startTransport()
        }

        // Simulate 3 GPS steps moving toward AIG Hospitals, Gachibowli
        val waypoints = listOf(
            17.4410 to 78.3550,
            17.4418 to 78.3610,
            17.4426 to 78.3665,
        )
        for ((lat, lon) in waypoints) {
            delay(800L)
            rescueController.updateLocation(lat, lon, speedMps = 8.0)
        }

        if (rescueController.snapshot.value.state == RescueState.RESCUE) {
            rescueController.simulateHospitalArrival(
                HospitalEntry("AIG Hospitals, Gachibowli", 17.4426, 78.3665),
            )
        }
    }
}
