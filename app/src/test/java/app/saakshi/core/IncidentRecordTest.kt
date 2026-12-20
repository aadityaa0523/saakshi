package app.saakshi.core

import org.junit.Assert.*
import org.junit.Test
import java.util.Base64
import java.util.zip.DeflaterOutputStream
import java.io.ByteArrayOutputStream

class IncidentRecordTest {
    @Test fun exportedImpactUsesMostRecentIncidentInsteadOfRideStart() {
        val chain = ProofChain()
        fun bundle() = ProofBundle(publicKeyDerBase64 = "", attested = false, records = chain.records)
        fun event(type: ProofEventType, ts: Long) = chain.append(type, ts, 17.0, 78.0, emptyMap())
        event(ProofEventType.STATE_TRANSITION, 1)
        assertNull(bundle().latestImpact())
        event(ProofEventType.CRASH, 20)
        event(ProofEventType.STATE_TRANSITION, 40)
        val impact = event(ProofEventType.CRASH, 50)
        event(ProofEventType.HELPER_JOINED, 70)
        assertEquals(impact, bundle().latestImpact())
    }

    @Test fun unreadableOrOversizedCodesDoNotBlockTheScanner() {
        fun zip(text: String): ByteArray {
            val bytes = ByteArrayOutputStream()
            DeflaterOutputStream(bytes).use { it.write(text.toByteArray()) }
            return bytes.toByteArray()
        }
        for (raw in listOf(zip(" ".repeat(140000) + "{}"), zip("{}").dropLast(1).toByteArray(), byteArrayOf())) {
            val code = Base64.getUrlEncoder().withoutPadding().encodeToString(raw)
            assertTrue(runCatching { ProofBundleCodec.decodeFromQrOrJson(code) }.isFailure)
        }
        assertThrows(IllegalArgumentException::class.java) { MiniJsonParser.parse("[".repeat(50) + "]".repeat(50)) }
    }

    @Test fun uncertaintyIsNotAnAffirmativeAnswer() {
        val guide = ScriptEngine.fromJson(java.io.File("src/main/assets/script/v1.json").readText())
        val uncertain = guide.jumpTo("breathing_unsure")!!
        AppLanguage.entries.forEach { assertTrue(uncertain.texts.getValue(it).contains("112")) }
        assertEquals("check_breathing", guide.next().id)
    }
}
