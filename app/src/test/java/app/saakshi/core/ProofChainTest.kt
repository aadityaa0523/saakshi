package app.saakshi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

class ProofChainTest {

    private fun generateEcKeyPair(): KeyPair {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"))
        return kpg.generateKeyPair()
    }

    private fun signWith(keyPair: KeyPair): (ByteArray) -> String = { data ->
        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initSign(keyPair.private)
        sig.update(data)
        Base64.getEncoder().encodeToString(sig.sign())
    }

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
    fun `signed bundle verifies cleanly and survives deflate base64 QR roundtrip`() {
        val kp = generateEcKeyPair()
        val signer = signWith(kp)
        val chain = ProofChain()
        chain.append(ProofEventType.CRASH, 1_000L, 17.44, 78.34, mapOf("peakG" to "7.1"), signer)
        chain.append(ProofEventType.HELPER_JOINED, 2_000L, 17.44, 78.34, mapOf("helperName" to "Kiran"), signer)
        chain.append(ProofEventType.HOSPITAL_ARRIVED, 600_000L, 17.4426, 78.3665, mapOf("hospital" to "AIG"), signer)

        val bundle = ProofBundle(
            publicKeyDerBase64 = Base64.getEncoder().encodeToString(kp.public.encoded),
            attested = true,
            records = chain.records,
        )

        val res = ProofChain.verifyBundle(bundle)
        assertTrue(res is ProofVerificationResult.Verified)
        assertEquals(3, (res as ProofVerificationResult.Verified).recordCount)

        val qrString = ProofBundleCodec.compressForQr(bundle)
        val decoded = ProofBundleCodec.decodeFromQrOrJson(qrString)
        assertTrue(ProofChain.verifyBundle(decoded) is ProofVerificationResult.Verified)
    }

    @Test
    fun `edited payload reordered records and swapped key all fail verification`() {
        val kp1 = generateEcKeyPair()
        val kp2 = generateEcKeyPair()
        val signer = signWith(kp1)
        val chain = ProofChain()
        val r0 = chain.append(ProofEventType.CRASH, 1_000L, payload = mapOf("peakG" to "5.1"), signer = signer)
        val r1 = chain.append(ProofEventType.HELPER_JOINED, 2_000L, payload = mapOf("helper" to "Ravi"), signer = signer)

        val pub1 = Base64.getEncoder().encodeToString(kp1.public.encoded)
        val pub2 = Base64.getEncoder().encodeToString(kp2.public.encoded)

        // 1. Edited payload
        val editedBundle = ProofBundle(
            publicKeyDerBase64 = pub1,
            attested = false,
            records = listOf(r0, r1.copy(payload = mapOf("helper" to "Mallesh"))),
        )
        val editedRes = ProofChain.verifyBundle(editedBundle)
        assertTrue(editedRes is ProofVerificationResult.Tampered)
        assertEquals(1, (editedRes as ProofVerificationResult.Tampered).recordIndex)

        // 2. Reordered records
        val reorderedBundle = ProofBundle(
            publicKeyDerBase64 = pub1,
            attested = false,
            records = listOf(r1, r0),
        )
        val reorderedRes = ProofChain.verifyBundle(reorderedBundle)
        assertTrue(reorderedRes is ProofVerificationResult.Tampered)
        assertEquals(0, (reorderedRes as ProofVerificationResult.Tampered).recordIndex)

        // 3. Swapped key
        val swappedKeyBundle = ProofBundle(
            publicKeyDerBase64 = pub2,
            attested = false,
            records = listOf(r0, r1),
        )
        val swappedRes = ProofChain.verifyBundle(swappedKeyBundle)
        assertTrue(swappedRes is ProofVerificationResult.Tampered)
        assertNotEquals(pub1, pub2)
    }
}
