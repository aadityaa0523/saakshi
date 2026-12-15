package app.saakshi.llm

import android.app.ActivityManager
import android.content.Context
import android.os.PowerManager
import app.saakshi.core.LlmScriptSelector
import app.saakshi.speech.ModelLocator
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Optional on-device Gemma 4 E2B helper via LiteRT-LM.
 * Loaded asynchronously during the 30 s countdown ONLY if the model file exists and RAM suffices.
 * Never outputs medical advice: may only select an existing fixed script ID or give a 1-sentence scene description.
 */
class GemmaHelper(private val context: Context) {

    private var engine: Engine? = null

    val isLoaded: Boolean
        get() = engine != null

    /** "GPU" or "CPU": which backend Gemma actually runs on, for the AI log. */
    var activeBackend: String? = null
        private set

    fun hasSufficientMemory(): Boolean {
        val am = context.getSystemService(ActivityManager::class.java) ?: return false
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return !info.lowMemory &&
            info.totalMem >= MIN_TOTAL_RAM_BYTES &&
            info.availMem >= MIN_AVAIL_RAM_BYTES
    }

    fun isThermalThrottled(): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return false
        return pm.currentThermalStatus >= PowerManager.THERMAL_STATUS_SEVERE
    }

    suspend fun loadIfAvailable(): Boolean = withContext(Dispatchers.IO) {
        if (engine != null) return@withContext true
        if (!hasSufficientMemory()) return@withContext false
        val modelPath = ModelLocator.resolveModelPath(context, ModelLocator.GEMMA_4_E2B_FILE)
            ?: return@withContext false

        // GPU first (Adreno via OpenCL on the iQOO 16), CPU if the GPU path fails.
        // shortcut: no NPU backend yet; it needs a chip-specific compiled .litertlm, add one for the Final.
        val backends = listOf<Pair<String, () -> Backend>>(
            "GPU" to { Backend.GPU() },
            "CPU" to { Backend.CPU() },
        )
        for ((name, make) in backends) {
            val ok = runCatching {
                val config = EngineConfig(
                    modelPath = modelPath,
                    backend = make(),
                    visionBackend = if (isThermalThrottled()) null else make(),
                    cacheDir = context.cacheDir.path,
                )
                val instance = Engine(config)
                instance.initialize()
                engine = instance
                activeBackend = name
            }.isSuccess
            if (ok) return@withContext true
        }
        false
    }

    suspend fun chooseScriptLineId(
        helperQuestion: String,
        allowedIds: Set<String>,
    ): String? = withContext(Dispatchers.IO) {
        val activeEngine = engine ?: return@withContext null
        if (helperQuestion.isBlank() || allowedIds.isEmpty()) return@withContext null

        val prompt = buildString {
            appendLine("Choose the single best matching script line ID from this exact list:")
            appendLine(allowedIds.sorted().joinToString(", "))
            appendLine("Reply with ONLY the exact ID and nothing else.")
            appendLine("Question: $helperQuestion")
        }

        val raw = runCatching {
            val convConfig = ConversationConfig(
                systemInstruction = Contents.of("Return only one exact script ID from the provided list."),
            )
            activeEngine.createConversation(convConfig).use { conv ->
                conv.sendMessage(prompt).toString()
            }
        }.getOrNull()

        LlmScriptSelector.acceptValidLineId(raw, allowedIds)
    }

    suspend fun describeScenePhoto(jpegBytes: ByteArray): String? = withContext(Dispatchers.IO) {
        val activeEngine = engine ?: return@withContext null
        if (!hasSufficientMemory() || isThermalThrottled()) {
            return@withContext null
        }

        runCatching {
            val convConfig = ConversationConfig(
                systemInstruction = Contents.of(
                    "Describe road crash scenes factually in one short sentence. Never give medical advice.",
                ),
            )
            activeEngine.createConversation(convConfig).use { conv ->
                val msg = Contents.of(
                    listOf(
                        Content.ImageBytes(jpegBytes),
                        Content.Text(
                            "In one short sentence describe: rider position, helmet on or off, and nearby traffic.",
                        ),
                    ),
                )
                conv.sendMessage(msg).toString().trim().take(200).ifBlank { null }
            }
        }.getOrNull()
    }

    fun release() {
        runCatching { engine?.close() }
        engine = null
        activeBackend = null
    }

    companion object {
        private const val MIN_TOTAL_RAM_BYTES = 6_000_000_000L
        private const val MIN_AVAIL_RAM_BYTES = 2_200_000_000L
    }
}
