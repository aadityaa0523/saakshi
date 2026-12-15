package app.saakshi.speech

import android.content.Context
import app.saakshi.core.AppLanguage
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import com.k2fsa.sherpa.onnx.SpokenLanguageIdentification
import com.k2fsa.sherpa.onnx.SpokenLanguageIdentificationConfig
import com.k2fsa.sherpa.onnx.SpokenLanguageIdentificationWhisperConfig

/**
 * Offline spoken language identification (en / hi / te) via sherpa-onnx Whisper.
 * Loaded only when RESCUE starts and released on CLOSED.
 */
class LanguageId {
    private var lid: SpokenLanguageIdentification? = null
    var loadTimeMs: Long = 0L
        private set

    val isLoaded: Boolean
        get() = lid != null

    @Synchronized
    fun load(context: Context): Boolean {
        if (lid != null) return true
        val encoder = ModelLocator.resolveModelPath(context, ModelLocator.WHISPER_ENCODER_FILE) ?: return false
        val decoder = ModelLocator.resolveModelPath(context, ModelLocator.WHISPER_DECODER_FILE) ?: return false

        val start = System.currentTimeMillis()
        val ok = runCatching {
            val config = SpokenLanguageIdentificationConfig(
                whisper = SpokenLanguageIdentificationWhisperConfig(
                    encoder = encoder,
                    decoder = decoder,
                ),
                numThreads = 2,
                debug = false,
                provider = "cpu",
            )
            lid = SpokenLanguageIdentification(config = config)
            true
        }.getOrDefault(false)
        loadTimeMs = System.currentTimeMillis() - start
        return ok
    }

    /**
     * Runs LID on up to the first 3 seconds of 16 kHz mono speech samples.
     */
    @Synchronized
    fun identify(samples: FloatArray, sampleRate: Int = 16_000): AppLanguage? {
        val engine = lid ?: return null
        val maxSamples = (sampleRate * 3).coerceAtMost(samples.size)
        if (maxSamples < sampleRate / 2) return null
        val slice = if (samples.size == maxSamples) samples else samples.copyOf(maxSamples)

        return runCatching {
            val stream = engine.createStream()
            stream.acceptWaveform(slice, sampleRate)
            val langCode = engine.compute(stream)
            stream.release()
            when (langCode.trim().lowercase()) {
                "hi" -> AppLanguage.HINDI
                "te" -> AppLanguage.TELUGU
                "en" -> AppLanguage.ENGLISH
                else -> null
            }
        }.getOrNull()
    }

    @Synchronized
    fun release() {
        runCatching { lid?.release() }
        lid = null
    }
}
