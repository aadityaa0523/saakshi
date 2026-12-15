package app.saakshi.speech

import android.content.Context
import app.saakshi.core.AppLanguage
import app.saakshi.core.RescueVoiceIntent
import app.saakshi.core.SpeechIntentClassifier
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig

data class SpotterResult(
    val transcript: String,
    val intent: RescueVoiceIntent,
)

/**
 * Offline multilingual intent spotter backed by sherpa-onnx Whisper INT8 ASR + SpeechIntentClassifier.
 * Loaded only during RESCUE and released on CLOSED.
 */
class IntentSpotter {
    private var recognizer: OfflineRecognizer? = null
    var loadTimeMs: Long = 0L
        private set

    val isLoaded: Boolean
        get() = recognizer != null

    @Synchronized
    fun load(context: Context): Boolean {
        if (recognizer != null) return true
        val encoder = ModelLocator.resolveModelPath(context, ModelLocator.WHISPER_ENCODER_FILE) ?: return false
        val decoder = ModelLocator.resolveModelPath(context, ModelLocator.WHISPER_DECODER_FILE) ?: return false
        val tokens = ModelLocator.resolveModelPath(context, ModelLocator.WHISPER_TOKENS_FILE) ?: return false

        val start = System.currentTimeMillis()
        val ok = runCatching {
            val modelConfig = OfflineModelConfig(
                whisper = OfflineWhisperModelConfig(
                    encoder = encoder,
                    decoder = decoder,
                    language = "",
                    task = "transcribe",
                ),
                tokens = tokens,
                numThreads = 2,
                provider = "cpu",
                debug = false,
            )
            recognizer = OfflineRecognizer(
                config = OfflineRecognizerConfig(modelConfig = modelConfig),
            )
            true
        }.getOrDefault(false)
        loadTimeMs = System.currentTimeMillis() - start
        return ok
    }

    @Synchronized
    fun recognizeAndClassify(
        samples: FloatArray,
        sampleRate: Int = 16_000,
        hintLanguage: AppLanguage = AppLanguage.ENGLISH,
    ): SpotterResult {
        val engine = recognizer ?: return SpotterResult("", RescueVoiceIntent.UNKNOWN)
        return runCatching {
            val stream = engine.createStream()
            stream.acceptWaveform(samples, sampleRate)
            engine.decode(stream)
            val result = engine.getResult(stream)
            stream.release()
            val text = result.text.trim()
            SpotterResult(
                transcript = text,
                intent = SpeechIntentClassifier.classify(text),
            )
        }.getOrDefault(SpotterResult("", RescueVoiceIntent.UNKNOWN))
    }

    @Synchronized
    fun release() {
        runCatching { recognizer?.release() }
        recognizer = null
    }
}
