package app.saakshi.core

import java.text.Normalizer

/**
 * A short public place clue, never a command. Keep OCR drafts out of the
 * handoff until a helper explicitly confirms the visible sign.
 */
object Landmark {
    const val LIMIT = 64
    private val unsafe = Regex("""[^\p{L}\p{M}\p{Nd} ./,()'-]+""")
    // OCR can split a number with punctuation. Count digits across any non-letter separator.
    private val phone = Regex("""\p{Nd}(?:[^\p{L}\p{Nd}]*\p{Nd}){6}""")
    private val link = Regex("""(?i)(https?[:/]|www\.|@|[a-z0-9]\.[a-z]{2,}\b)""")

    fun clean(input: String): String? {
        if (input.length > 256 || link.containsMatchIn(input)) return null
        val text = Normalizer.normalize(input, Normalizer.Form.NFC).replace(unsafe, " ").replace(Regex("""\s+"""), " ").trim()
        return text.takeIf {
            it.length in 2..LIMIT && it.any { ch -> ch.isLetter() } && !phone.containsMatchIn(it)
        }
    }

    /** Equivalent decimal glyphs can be read across scripts. Keep digits and place names exact. */
    fun sameSpelling(left: String?, right: String?): Boolean {
        fun key(raw: String?) = raw?.let(::clean)?.map { c ->
            if (c.isDigit()) c.digitToInt().digitToChar() else c
        }?.joinToString("")
        val a = key(left) ?: return false
        return a.equals(key(right), ignoreCase = true)
    }

    fun candidates(lines: List<String>): List<String> =
        lines.asSequence().mapNotNull(::clean).distinctBy { it.lowercase() }.take(4).toList()
}

enum class LandmarkReadback { INCOMPLETE, DIFFERENT_LANDMARK, DIFFERENT_DIRECTION, MATCH }

/** A repeat confirms two pieces of text only. It cannot verify a location or dispatch. */
fun compareLandmarkReadback(
    expectedLandmark: String?, expectedToward: String?,
    heardLandmark: String?, heardToward: String?,
): LandmarkReadback {
    val place = expectedLandmark?.let(Landmark::clean) ?: return LandmarkReadback.INCOMPLETE
    val direction = expectedToward?.let(Landmark::clean) ?: return LandmarkReadback.INCOMPLETE
    if (heardLandmark.isNullOrBlank() || heardToward.isNullOrBlank()) return LandmarkReadback.INCOMPLETE
    if (!Landmark.sameSpelling(place, heardLandmark)) return LandmarkReadback.DIFFERENT_LANDMARK
    if (!Landmark.sameSpelling(direction, heardToward)) return LandmarkReadback.DIFFERENT_DIRECTION
    return LandmarkReadback.MATCH
}
