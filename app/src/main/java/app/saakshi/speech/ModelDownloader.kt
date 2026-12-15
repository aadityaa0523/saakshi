package app.saakshi.speech

import java.io.File
import java.io.InputStream
import java.net.URL
import java.security.MessageDigest

/**
 * One-time download of the offline speech models into filesDir/models, where [ModelLocator] finds them.
 * Every file is pinned to a SHA-256 hash; a file that doesn't match is deleted and never used.
 * Pure Java networking so the verification logic is unit-testable on the JVM.
 */
object ModelDownloader {
    data class ModelFile(val name: String, val url: String, val sha256: String, val bytes: Long)

    val SPEECH_MODELS = listOf(
        ModelFile(
            ModelLocator.SILERO_VAD_FILE,
            "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad.onnx",
            "9e2449e1087496d8d4caba907f23e0bd3f78d91fa552479bb9c23ac09cbb1fd6",
            643_854L,
        ),
        ModelFile(
            ModelLocator.WHISPER_ENCODER_FILE,
            "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-tiny/resolve/main/tiny-encoder.int8.onnx",
            "d24fb083ae3b1041fc24e97971d60e280c9342201fbb67b0ab428a8b4a51a434",
            12_937_772L,
        ),
        ModelFile(
            ModelLocator.WHISPER_DECODER_FILE,
            "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-tiny/resolve/main/tiny-decoder.int8.onnx",
            "d2fece8dd42771f1df975c6c0445770d0c292bf7547c2cae04a6c0cc57540925",
            89_855_401L,
        ),
        ModelFile(
            ModelLocator.WHISPER_TOKENS_FILE,
            "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-tiny/resolve/main/tiny-tokens.txt",
            "b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126",
            816_730L,
        ),
    )

    val totalBytes: Long get() = SPEECH_MODELS.sumOf { it.bytes }

    fun missing(modelsDir: File): List<ModelFile> =
        SPEECH_MODELS.filter { !File(modelsDir, it.name).let { f -> f.exists() && f.length() == it.bytes } }

    /** Downloads every missing model. Calls [onProgress] with bytes done across all files. Throws on failure. */
    fun downloadAll(modelsDir: File, onProgress: (Long) -> Unit = {}) {
        modelsDir.mkdirs()
        var done = SPEECH_MODELS.filter { it !in missing(modelsDir) }.sumOf { it.bytes }
        for (model in missing(modelsDir)) {
            val base = done
            downloadVerified(URL(model.url).openStream(), model.sha256, File(modelsDir, model.name)) { n ->
                onProgress(base + n)
            }
            done += model.bytes
        }
    }

    /** Streams to a temp file, checks SHA-256, and only then moves it into place. */
    fun downloadVerified(input: InputStream, expectedSha256: String, dest: File, onProgress: (Long) -> Unit = {}) {
        val tmp = File(dest.parentFile, dest.name + ".part")
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        input.use { inp ->
            tmp.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = inp.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    digest.update(buf, 0, n)
                    total += n
                    onProgress(total)
                }
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        if (!actual.equals(expectedSha256, ignoreCase = true)) {
            tmp.delete()
            throw SecurityException("Hash mismatch for ${dest.name}")
        }
        if (dest.exists()) dest.delete()
        check(tmp.renameTo(dest)) { "Could not save ${dest.name}" }
    }
}
