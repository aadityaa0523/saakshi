package app.saakshi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CprPacerTest {

    @Test
    fun `cpr pacer measures 105 to 115 bpm over 60 seconds`() {
        val pacer = CprPacer()
        val startNs = 1_000_000_000L
        val endNs = startNs + 60_000_000_000L // 60 seconds

        val beats = mutableListOf<CprBeatEvent>()
        var t = startNs
        // Step every 10 ms like the audio scheduler loop
        while (t < endNs) {
            pacer.pollBeat(t)?.let { beats.add(it) }
            t += 10_000_000L
        }

        // At 110 BPM over 60s, count should be 110 (allow 105..115 per acceptance)
        assertTrue("Expected 105..115 beats, got ${beats.size}", beats.size in 105..115)
        // Hands-only default never prompts rescue breaths
        assertTrue(beats.none { it.promptTwoBreaths })
    }

    @Test
    fun `cpr pacer cycles 1 to 30 and emits two breaths only when enabled`() {
        val pacer = CprPacer().apply { includeRescueBreaths = true }
        val stepNs = 550_000_000L // just over 545.45 ms
        val beats = (0 until 32).mapNotNull { idx ->
            pacer.pollBeat(idx * stepNs)
        }

        assertEquals(32, beats.size)
        assertEquals(1, beats[0].beatIndex)
        assertEquals(30, beats[29].beatIndex)
        assertTrue(beats[29].promptTwoBreaths)
        assertEquals(1, beats[30].beatIndex)
        assertEquals(2, beats[30].cycleNumber)
        assertFalse(beats[30].promptTwoBreaths)
    }
}
