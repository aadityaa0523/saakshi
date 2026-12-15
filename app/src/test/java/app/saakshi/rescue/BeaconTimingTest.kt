package app.saakshi.rescue

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BeaconTimingTest {

    @Test
    fun `siren alternates 3s bursts with 2s gaps so speech can be heard`() {
        assertTrue(BeaconTiming.isSirenBurstActive(0L))
        assertTrue(BeaconTiming.isSirenBurstActive(2_999L))
        assertFalse(BeaconTiming.isSirenBurstActive(3_000L))
        assertFalse(BeaconTiming.isSirenBurstActive(4_999L))
        assertTrue(BeaconTiming.isSirenBurstActive(5_000L))
    }

    @Test
    fun `two-tone wail generates non-silent 3s PCM buffer`() {
        val pcm = BeaconController.generateTwoToneWailPcm(sampleRate = 22_050, durationMs = 3_000)
        assertEquals(66_150, pcm.size)
        assertTrue(pcm.maxOf { kotlin.math.abs(it.toInt()) } > 20_000)
    }
}
