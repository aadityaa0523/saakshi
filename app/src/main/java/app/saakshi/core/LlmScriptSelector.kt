package app.saakshi.core

/**
 * Pure Kotlin strict allow-list validator for LLM script-line routing.
 * Medical advice NEVER comes from an LLM: any output that is not an exact ID
 * in [allowedIds] is rejected.
 */
object LlmScriptSelector {
    fun acceptValidLineId(rawOutput: String?, allowedIds: Set<String>): String? {
        if (rawOutput.isNullOrBlank()) return null
        val cleaned = rawOutput
            .trim()
            .trim('`', '"', '\'', '.', ' ')
            .lines()
            .firstOrNull()
            ?.trim()
            .orEmpty()
        return if (cleaned in allowedIds) cleaned else null
    }
}
