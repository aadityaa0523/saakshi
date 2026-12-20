package app.saakshi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CrashDetectorTest {

    @Test
    fun `pothole spike without speed drop never triggers`() {
        val detector = CrashDetector()
        val events = mutableListOf<CrashDetectionEvent>()

        // Riding at 32 km/h (8.9 m/s)
        for (t in 1_000L..5_000L step 500L) {
            events += detector.process(CrashSample(t, 1.0, 0.1, 8.9))
        }
        // Pothole spike 6.2 g, speed dips slightly to 28 km/h (7.8 m/s) and keeps going
        events += detector.process(CrashSample(5_500L, 6.2, 2.0, 8.2))
        for (t in 6_000L..20_000L step 500L) {
            events += detector.process(CrashSample(t, 1.05, 0.1, 7.8))
        }

        assertTrue(events.none { it is CrashDetectionEvent.Suspected || it is CrashDetectionEvent.StartCountdown })
    }

    @Test
    fun `phone drop while walking never triggers`() {
        val detector = CrashDetector()
        val events = mutableListOf<CrashDetectionEvent>()

        // Walking at 4.5 km/h (1.25 m/s)
        for (t in 1_000L..4_000L step 500L) {
            events += detector.process(CrashSample(t, 1.1, 0.4, 1.25))
        }
        // Free-fall and hard floor impact (8.5 g), then stationary
        events += detector.process(CrashSample(4_200L, 0.15, 3.0, 1.2))
        events += detector.process(CrashSample(4_500L, 0.10, 4.0, 1.1))
        events += detector.process(CrashSample(4_700L, 8.5, 5.0, 0.0))
        for (t in 5_500L..18_000L step 500L) {
            events += detector.process(CrashSample(t, 1.0, 0.0, 0.0))
        }

        assertTrue(events.none { it is CrashDetectionEvent.Suspected || it is CrashDetectionEvent.StartCountdown })
    }

    @Test
    fun `hard brake without impact spike never triggers`() {
        val detector = CrashDetector()
        val events = mutableListOf<CrashDetectionEvent>()

        // Riding at 28 km/h (7.8 m/s)
        for (t in 1_000L..4_000L step 500L) {
            events += detector.process(CrashSample(t, 1.0, 0.1, 7.8))
        }
        // Hard braking to 0 km/h: max 1.7 g (< 4 g)
        events += detector.process(CrashSample(4_500L, 1.6, 0.3, 4.0))
        events += detector.process(CrashSample(5_000L, 1.7, 0.2, 1.2))
        events += detector.process(CrashSample(5_500L, 1.1, 0.1, 0.0))
        for (t in 6_000L..18_000L step 500L) {
            events += detector.process(CrashSample(t, 1.0, 0.0, 0.0))
        }

        assertTrue(events.none { it is CrashDetectionEvent.Suspected || it is CrashDetectionEvent.StartCountdown })
    }

    @Test
    fun `synthetic crash trace triggers suspected then countdown after 10s stillness`() {
        val detector = CrashDetector()
        val events = mutableListOf<CrashDetectionEvent>()

        // Riding at 36 km/h (10.0 m/s)
        for (t in 1_000L..5_000L step 1_000L) {
            events += detector.process(CrashSample(t, 1.0, 0.1, 10.0, 945.0))
        }
        // 0.6s free fall (< 0.4 g)
        events += detector.process(CrashSample(5_200L, 0.2, 3.0, 9.5, 945.05))
        events += detector.process(CrashSample(5_500L, 0.15, 4.0, 9.0, 945.10))
        events += detector.process(CrashSample(5_800L, 0.2, 4.2, 8.5, 945.15))

        // Impact > 4g + rapid deceleration
        events += detector.process(CrashSample(5_900L, 7.2, 10.5, 4.0, 945.20))
        events += detector.process(CrashSample(6_400L, 1.8, 1.5, 0.4, 945.20))

        assertTrue(events.any { it is CrashDetectionEvent.Suspected })
        assertFalse(events.any { it is CrashDetectionEvent.StartCountdown })

        // Stillness for 11 s
        for (t in 7_000L..18_000L step 500L) {
            events += detector.process(CrashSample(t, 1.0, 0.01, 0.0, 945.20))
        }

        val countdown = events.filterIsInstance<CrashDetectionEvent.StartCountdown>().single()
        assertTrue(countdown.report.flags.contains(SeverityFlag.HIGH_IMPACT))
        assertTrue(countdown.report.flags.contains(SeverityFlag.LONG_FALL))
        assertTrue(countdown.report.flags.contains(SeverityFlag.NO_MOVEMENT))
        assertTrue(countdown.report.estimatedFallHeightMeters > 1.0)
    }

    @Test
    fun `resuming riding speed after suspected cancels back to riding`() {
        val detector = CrashDetector()
        for (t in 1_000L..4_000L step 1_000L) {
            detector.process(CrashSample(t, 1.0, 0.1, 8.0))
        }
        val impact = detector.process(CrashSample(4_500L, 5.2, 3.0, 0.5))
        assertTrue(impact is CrashDetectionEvent.Suspected)

        // Rider picks up bike and rides away before 10 s stillness completes
        val resume = detector.process(CrashSample(8_000L, 1.2, 0.4, 5.0))
        assertEquals(CrashDetectionEvent.CancelledToRiding, resume)
    }

    @Test
    fun `bundled crash_01 csv asset triggers suspected and countdown`() {
        val csvFile = listOf(
            File("src/main/assets/traces/crash_01.csv"),
            File("app/src/main/assets/traces/crash_01.csv"),
        ).firstOrNull { it.exists() } ?: error("crash_01.csv not found")

        val samples = csvFile.bufferedReader().useLines { CrashTraceCsvParser.parseLines(it) }
        assertTrue(samples.isNotEmpty())

        val detector = CrashDetector()
        val events = samples.map { detector.process(it) }
        assertEquals(1, events.count { it is CrashDetectionEvent.Suspected })
        assertEquals(1, events.count { it is CrashDetectionEvent.StartCountdown })
    }
}
