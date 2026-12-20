package app.saakshi.core

/** Filters for OCR proposals only. No candidate, however clear, identifies an incident on its own. */
object SignClue {
    private val warnings = setOf(
        "go", "slow", "go slow", "stop", "caution", "danger", "keep left", "keep right",
        "no parking", "one way", "give way", "speed limit", "रुकें", "धीरे", "धीरे चलें", "सावधान"
    )
    private val registration = Regex("""(?i)(?<![\p{L}\p{Nd}])(?:[a-z]{2}[\s-]*\p{Nd}{1,2}[\s-]*[a-z]{1,3}[\s-]*\p{Nd}{4}|\p{Nd}{2}[\s-]*BH[\s-]*\p{Nd}{4}[\s-]*[a-z]{1,2})(?![\p{L}\p{Nd}])""")
    private val marks = setOf(CharCategory.NON_SPACING_MARK, CharCategory.COMBINING_SPACING_MARK, CharCategory.ENCLOSING_MARK)
    private val mixed = Regex("""[a-zA-Z]""")
    private val indic = Regex("""[\u0900-\u097f]""")

    fun manual(input: String): String? {
        val line = Landmark.clean(input) ?: return null
        if (line.lowercase().trim(' ','.',',','-') in warnings || registration.containsMatchIn(line)) return null
        return line
    }

    fun suggest(input: String, devanagari: Boolean): String? {
        val line = manual(input) ?: return null
        val letters = line.filter { it.isLetter() }
        if (letters.length < 2) return null
        val script = if (devanagari) indic else mixed
        if (letters.any { !script.matches(it.toString()) }) return null
        // A mark from an unrelated script can survive even if all base letters look correct.
        if (line.any { it.category in marks && (!devanagari || it !in '\u0900'..'\u097f') }) return null
        return line
    }
}
