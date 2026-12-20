package app.saakshi.core

import java.io.ByteArrayOutputStream
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Append-only, hash-chained record type for Proof of Rescue and state transitions.
 */
enum class ProofEventType {
    STATE_TRANSITION,
    CRASH,
    COUNTDOWN_EXPIRED,
    HELPER_JOINED,
    TRANSPORT_STARTED,
    HOSPITAL_ARRIVED,
    CLOSED,
}

/**
 * Single immutable record in the ProofChain.
 */
data class ProofRecord(
    val v: Int = 1,
    val seq: Int,
    val prevHash: String,
    val type: ProofEventType,
    val ts: Long,
    val lat: Double?,
    val lon: Double?,
    val payload: Map<String, String>,
    val recordHash: String = "",
    val signature: String = "",
)

/**
 * Portable Proof of Rescue bundle exported via QR or JSON file.
 */
data class ProofBundle(
    val version: Int = 1,
    val publicKeyDerBase64: String,
    val attested: Boolean,
    val certChainBase64: List<String> = emptyList(),
    val records: List<ProofRecord>,
)

/** Earlier cancelled impacts and the ride-start transition are not this incident. */
fun ProofBundle.latestImpact(): ProofRecord? = records.lastOrNull { it.type == ProofEventType.CRASH }

sealed interface ProofVerificationResult {
    data class Verified(val recordCount: Int, val attested: Boolean) : ProofVerificationResult
    data class Tampered(val recordIndex: Int, val reason: String) : ProofVerificationResult
}

/**
 * Pure Kotlin canonical hashing, ECDSA verification, and append-only chain builder.
 */
class ProofChain(initialRecords: List<ProofRecord> = emptyList()) {
    private val _records = initialRecords.toMutableList()
    val records: List<ProofRecord>
        get() = _records.toList()

    val headHash: String
        get() = _records.lastOrNull()?.recordHash ?: GENESIS_HASH

    fun append(
        type: ProofEventType,
        ts: Long,
        lat: Double? = null,
        lon: Double? = null,
        payload: Map<String, String> = emptyMap(),
        signer: ((ByteArray) -> String)? = null,
    ): ProofRecord {
        val seq = _records.size
        val prevHash = headHash
        val unsigned = ProofRecord(
            v = 1,
            seq = seq,
            prevHash = prevHash,
            type = type,
            ts = ts,
            lat = lat,
            lon = lon,
            payload = payload.toSortedMap(),
        )
        val canonicalBytes = canonicalJson(unsigned).toByteArray(Charsets.UTF_8)
        val hashHex = sha256Hex(canonicalBytes)
        val signature = signer?.invoke(canonicalBytes).orEmpty()
        val signed = unsigned.copy(recordHash = hashHex, signature = signature)
        _records.add(signed)
        return signed
    }

    /**
     * Verifies hash links and sequential order across all records in the chain.
     * Returns the index of the first tampered record, or null if valid.
     */
    fun findFirstHashTamperIndex(): Int? {
        var expectedPrev = GENESIS_HASH
        for ((index, record) in _records.withIndex()) {
            if (record.seq != index) return index
            if (record.prevHash != expectedPrev) return index
            val recomputed = sha256Hex(canonicalJson(record).toByteArray(Charsets.UTF_8))
            if (record.recordHash != recomputed) return index
            expectedPrev = record.recordHash
        }
        return null
    }

    companion object {
        const val GENESIS_HASH = "0000000000000000000000000000000000000000000000000000000000000000"

        fun verifyBundle(bundle: ProofBundle): ProofVerificationResult {
            if (bundle.records.isEmpty()) {
                return ProofVerificationResult.Tampered(0, "Proof contains no records.")
            }
            val chain = ProofChain(bundle.records)
            val hashIssue = chain.findFirstHashTamperIndex()
            if (hashIssue != null) {
                return ProofVerificationResult.Tampered(hashIssue, "Hash or sequence mismatch at record #$hashIssue")
            }

            if (bundle.publicKeyDerBase64.isBlank()) {
                return ProofVerificationResult.Tampered(0, "Missing public key in proof bundle.")
            }

            val publicKey = runCatching {
                val bytes = Base64.getDecoder().decode(bundle.publicKeyDerBase64)
                KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(bytes))
            }.getOrElse { err ->
                return ProofVerificationResult.Tampered(0, "Invalid EC public key: ${err.message}")
            }

            for ((index, record) in bundle.records.withIndex()) {
                if (record.signature.isBlank()) {
                    return ProofVerificationResult.Tampered(index, "Missing ECDSA signature at record #$index")
                }
                val validSig = runCatching {
                    val sigBytes = Base64.getDecoder().decode(record.signature)
                    val verifier = Signature.getInstance("SHA256withECDSA")
                    verifier.initVerify(publicKey)
                    verifier.update(canonicalJson(record).toByteArray(Charsets.UTF_8))
                    verifier.verify(sigBytes)
                }.getOrDefault(false)
                if (!validSig) {
                    return ProofVerificationResult.Tampered(index, "Invalid signature at record #$index")
                }
            }
            return ProofVerificationResult.Verified(
                recordCount = bundle.records.size,
                attested = bundle.attested,
            )
        }

        /**
         * Canonical JSON with keys in strict alphabetical order:
         * lat, lon, payload, prevHash, seq, ts, type, v
         */
        fun canonicalJson(record: ProofRecord): String {
            val sb = StringBuilder()
            sb.append('{')
            sb.append("\"lat\":").append(record.lat?.toString() ?: "null").append(',')
            sb.append("\"lon\":").append(record.lon?.toString() ?: "null").append(',')
            sb.append("\"payload\":{")
            val sortedPayload = record.payload.toSortedMap()
            sortedPayload.entries.forEachIndexed { idx, (k, v) ->
                if (idx > 0) sb.append(',')
                sb.append(jsonString(k)).append(':').append(jsonString(v))
            }
            sb.append("},")
            sb.append("\"prevHash\":").append(jsonString(record.prevHash)).append(',')
            sb.append("\"seq\":").append(record.seq).append(',')
            sb.append("\"ts\":").append(record.ts).append(',')
            sb.append("\"type\":").append(jsonString(record.type.name)).append(',')
            sb.append("\"v\":").append(record.v)
            sb.append('}')
            return sb.toString()
        }

        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString(separator = "") { "%02x".format(it) }
        }

        internal fun jsonString(value: String): String {
            val sb = StringBuilder(value.length + 2)
            sb.append('"')
            for (ch in value) {
                when (ch) {
                    '"' -> sb.append("\\\"")
                    '\\' -> sb.append("\\\\")
                    '\b' -> sb.append("\\b")
                    '\u000C' -> sb.append("\\f")
                    '\n' -> sb.append("\\n")
                    '\r' -> sb.append("\\r")
                    '\t' -> sb.append("\\t")
                    else -> {
                        if (ch.code < 0x20) {
                            sb.append("\\u%04x".format(ch.code))
                        } else {
                            sb.append(ch)
                        }
                    }
                }
            }
            sb.append('"')
            return sb.toString()
        }
    }
}

/**
 * Serializes and deflate+base64 compresses [ProofBundle] for QR transport and local file persistence.
 */
object ProofBundleCodec {
    private const val QR_PREFIX = "SAAKSHI1:"
    const val SINGLE_QR_MAX_CHARS = 2_200

    fun toJson(bundle: ProofBundle, includeCertChain: Boolean = true): String {
        val sb = StringBuilder()
        sb.append('{')
        sb.append("\"v\":").append(bundle.version).append(',')
        sb.append("\"pub\":").append(ProofChain.jsonString(bundle.publicKeyDerBase64)).append(',')
        sb.append("\"att\":").append(bundle.attested).append(',')
        if (includeCertChain && bundle.certChainBase64.isNotEmpty()) {
            sb.append("\"certs\":[")
            bundle.certChainBase64.forEachIndexed { idx, cert ->
                if (idx > 0) sb.append(',')
                sb.append(ProofChain.jsonString(cert))
            }
            sb.append("],")
        }
        sb.append("\"records\":[")
        bundle.records.forEachIndexed { idx, r ->
            if (idx > 0) sb.append(',')
            sb.append('{')
            sb.append("\"v\":").append(r.v).append(',')
            sb.append("\"seq\":").append(r.seq).append(',')
            sb.append("\"prevHash\":").append(ProofChain.jsonString(r.prevHash)).append(',')
            sb.append("\"type\":").append(ProofChain.jsonString(r.type.name)).append(',')
            sb.append("\"ts\":").append(r.ts).append(',')
            sb.append("\"lat\":").append(r.lat?.toString() ?: "null").append(',')
            sb.append("\"lon\":").append(r.lon?.toString() ?: "null").append(',')
            sb.append("\"payload\":{")
            r.payload.toSortedMap().entries.forEachIndexed { pIdx, (k, v) ->
                if (pIdx > 0) sb.append(',')
                sb.append(ProofChain.jsonString(k)).append(':').append(ProofChain.jsonString(v))
            }
            sb.append("},")
            sb.append("\"hash\":").append(ProofChain.jsonString(r.recordHash)).append(',')
            sb.append("\"sig\":").append(ProofChain.jsonString(r.signature))
            sb.append('}')
        }
        sb.append("]}")
        return sb.toString()
    }

    @Suppress("UNCHECKED_CAST")
    fun fromJson(json: String): ProofBundle {
        val root = MiniJsonParser.parse(json) as Map<String, Any?>
        val version = (root["v"] as? Number)?.toInt() ?: 1
        val pub = root["pub"] as? String ?: ""
        val attested = root["att"] as? Boolean ?: false
        val certs = (root["certs"] as? List<Any?>)?.filterIsInstance<String>().orEmpty()
        val rawRecords = root["records"] as? List<Map<String, Any?>> ?: emptyList()

        val records = rawRecords.map { obj ->
            val rawPayload = obj["payload"] as? Map<String, Any?> ?: emptyMap()
            val payload = linkedMapOf<String, String>()
            rawPayload.forEach { (k, v) -> payload[k] = v?.toString().orEmpty() }
            ProofRecord(
                v = (obj["v"] as? Number)?.toInt() ?: 1,
                seq = (obj["seq"] as? Number)?.toInt() ?: 0,
                prevHash = obj["prevHash"] as? String ?: "",
                type = ProofEventType.valueOf(obj["type"] as? String ?: "STATE_TRANSITION"),
                ts = (obj["ts"] as? Number)?.toLong() ?: 0L,
                lat = (obj["lat"] as? Number)?.toDouble(),
                lon = (obj["lon"] as? Number)?.toDouble(),
                payload = payload,
                recordHash = obj["hash"] as? String ?: "",
                signature = obj["sig"] as? String ?: "",
            )
        }
        return ProofBundle(
            version = version,
            publicKeyDerBase64 = pub,
            attested = attested,
            certChainBase64 = certs,
            records = records,
        )
    }

    fun compressForQr(bundle: ProofBundle): String {
        val compactJson = toJson(bundle, includeCertChain = false)
        val input = compactJson.toByteArray(Charsets.UTF_8)
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        deflater.setInput(input)
        deflater.finish()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!deflater.finished()) {
            val count = deflater.deflate(buf)
            out.write(buf, 0, count)
        }
        deflater.end()
        return QR_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    }

    fun decodeFromQrOrJson(raw: String): ProofBundle {
        require(raw.length <= 8192) { "Code too large" }
        val trimmed = raw.trim()
        if (trimmed.startsWith("{")) {
            return fromJson(trimmed)
        }
        val b64 = if (trimmed.startsWith(QR_PREFIX)) trimmed.removePrefix(QR_PREFIX) else trimmed
        val compressed = Base64.getUrlDecoder().decode(b64)
        val inflater = Inflater()
        try {
            inflater.setInput(compressed)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(1024)
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                require(count > 0 || inflater.finished()) { "Incomplete code" }
                require(out.size() + count <= 128 * 1024) { "Record too large" }
                out.write(buf, 0, count)
            }
            return fromJson(out.toString(Charsets.UTF_8.name()))
        } finally {
            inflater.end()
        }
    }

    /**
     * Flips one character in the last record's payload (preserving its stored hash/sig) for Tamper Demo.
     */
    fun createTamperedCopy(bundle: ProofBundle): ProofBundle {
        if (bundle.records.isEmpty()) return bundle
        val targetIdx = bundle.records.lastIndex
        val mutable = bundle.records.toMutableList()
        val target = mutable[targetIdx]
        val modifiedPayload = target.payload.toMutableMap()
        modifiedPayload["tamperedByte"] = "1"
        mutable[targetIdx] = target.copy(payload = modifiedPayload)
        return bundle.copy(records = mutable)
    }
}
