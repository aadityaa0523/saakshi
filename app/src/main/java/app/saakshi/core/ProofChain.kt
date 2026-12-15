package app.saakshi.core

import java.security.MessageDigest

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
 * Pure Kotlin canonical hashing and append-only chain builder.
 * Full Keystore ECDSA signing is layered on top in milestone 6.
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

        private fun jsonString(value: String): String {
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
