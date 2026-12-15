package app.saakshi.core

enum class ScriptLineKind {
    STEP,
    QUESTION,
    CPR,
    ANSWER,
}

data class ScriptLine(
    val id: String,
    val kind: ScriptLineKind,
    val texts: Map<AppLanguage, String>,
    val nextId: String? = null,
    val yesId: String? = null,
    val noId: String? = null,
) {
    fun textFor(language: AppLanguage): String =
        texts[language] ?: texts[AppLanguage.ENGLISH].orEmpty()
}

/**
 * Pure Kotlin state-driven engine over the fixed versioned medical script (assets/script/v1.json).
 * Medical instructions NEVER come from a generative model.
 */
class ScriptEngine private constructor(
    val version: String,
    val disclaimer: String,
    private val linesById: Map<String, ScriptLine>,
    private val initialLineId: String,
) {
    var currentLineId: String = initialLineId
        private set

    fun currentLine(): ScriptLine =
        linesById[currentLineId] ?: linesById.getValue(initialLineId)

    fun lineById(id: String): ScriptLine? = linesById[id]

    fun allIds(): Set<String> = linesById.keys

    fun reset() {
        currentLineId = initialLineId
    }

    fun next(): ScriptLine {
        val next = currentLine().nextId ?: initialLineId
        if (linesById.containsKey(next)) {
            currentLineId = next
        }
        return currentLine()
    }

    fun answerYes(): ScriptLine {
        val target = currentLine().yesId ?: currentLine().nextId ?: initialLineId
        if (linesById.containsKey(target)) {
            currentLineId = target
        }
        return currentLine()
    }

    fun answerNo(): ScriptLine {
        val target = currentLine().noId ?: currentLine().nextId ?: initialLineId
        if (linesById.containsKey(target)) {
            currentLineId = target
        }
        return currentLine()
    }

    fun jumpTo(lineId: String): ScriptLine? {
        if (!linesById.containsKey(lineId)) return null
        currentLineId = lineId
        return currentLine()
    }

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromJson(json: String): ScriptEngine {
            val root = MiniJsonParser.parse(json) as Map<String, Any?>
            val version = root["version"] as? String ?: "v1"
            val disclaimer = root["disclaimer"] as? String ?: ""
            val flow = (root["flow"] as? List<Any?>)?.filterIsInstance<String>().orEmpty()
            val rawLines = root["lines"] as? List<Map<String, Any?>>
                ?: throw IllegalArgumentException("Missing lines array in script JSON")

            val parsed = linkedMapOf<String, ScriptLine>()
            for (obj in rawLines) {
                val id = obj["id"] as? String ?: continue
                val kind = runCatching {
                    ScriptLineKind.valueOf((obj["kind"] as? String ?: "STEP").uppercase())
                }.getOrDefault(ScriptLineKind.STEP)
                val rawText = obj["text"] as? Map<String, Any?> ?: emptyMap()
                val textMap = buildMap {
                    rawText.forEach { (k, v) ->
                        if (v is String) put(AppLanguage.fromCode(k), v)
                    }
                }
                parsed[id] = ScriptLine(
                    id = id,
                    kind = kind,
                    texts = textMap,
                    nextId = obj["nextId"] as? String,
                    yesId = obj["yesId"] as? String,
                    noId = obj["noId"] as? String,
                )
            }
            require(parsed.isNotEmpty()) { "Script contains no lines" }
            val startId = flow.firstOrNull { parsed.containsKey(it) } ?: parsed.keys.first()
            return ScriptEngine(
                version = version,
                disclaimer = disclaimer,
                linesById = parsed,
                initialLineId = startId,
            )
        }
    }
}
