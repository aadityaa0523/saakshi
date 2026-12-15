package app.saakshi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProofChainTest {

    @Test
    fun `append builds deterministic hash-linked chain that verifies cleanly`() {
        val chain = ProofChain()
        val first = chain.append(
            type = ProofEventType.STATE_TRANSITION,
            ts = 1_000L,
            payload = mapOf("to" to "RIDING", "from" to "IDLE"),
        )
        val second = chain.append(
            type = ProofEventType.CRASH,
            ts = 2_000L,
            lat = 17.385,
            lon = 78.4867,
            payload = mapOf("peakG" to "5.2"),
        )

        assertEquals(0, first.seq)
        assertEquals(ProofChain.GENESIS_HASH, first.prevHash)
        assertEquals(1, second.seq)
        assertEquals(first.recordHash, second.prevHash)
        assertEquals(second.recordHash, chain.headHash)
        assertNull(chain.findFirstHashTamperIndex())
    }

    @Test
    fun `canonicalJson sorts payload keys alphabetically`() {
        val record = ProofRecord(
            seq = 0,
            prevHash = ProofChain.GENESIS_HASH,
            type = ProofEventType.STATE_TRANSITION,
            ts = 100L,
            lat = null,
            lon = null,
            payload = mapOf("z" to "last", "a" to "first"),
        )
        val json = ProofChain.canonicalJson(record)
        assertEquals(
            """{"lat":null,"lon":null,"payload":{"a":"first","z":"last"},"prevHash":"${ProofChain.GENESIS_HASH}","seq":0,"ts":100,"type":"STATE_TRANSITION","v":1}""",
            json,
        )
    }

    @Test
    fun `modified payload is detected by findFirstHashTamperIndex`() {
        val chain = ProofChain()
        val r0 = chain.append(ProofEventType.STATE_TRANSITION, 1_000L, payload = mapOf("state" to "RIDING"))
        val r1 = chain.append(ProofEventType.CRASH, 2_000L, payload = mapOf("peakG" to "5.1"))

        val tampered = ProofChain(
            listOf(
                r0,
                r1.copy(payload = mapOf("peakG" to "9.9")),
            ),
        )
        assertEquals(1, tampered.findFirstHashTamperIndex())
        assertNotEquals(r1.recordHash, ProofChain.sha256Hex(ProofChain.canonicalJson(r1.copy(payload = mapOf("peakG" to "9.9"))).toByteArray()))
    }

    @Test
    fun `reordered records fail verification at index zero`() {
        val chain = ProofChain()
        val r0 = chain.append(ProofEventType.STATE_TRANSITION, 1_000L)
        val r1 = chain.append(ProofEventType.CRASH, 2_000L)

        val reordered = ProofChain(listOf(r1, r0))
        assertEquals(0, reordered.findFirstHashTamperIndex())
    }
}
