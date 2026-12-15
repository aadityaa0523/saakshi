package app.saakshi.speech

import android.content.Context
import java.io.File
import java.io.FileOutputStream

/**
 * Resolves offline model files from external app storage (adb push), internal filesDir,
 * or APK assets/models/ (copying assets once to filesDir/models when present).
 */
object ModelLocator {
    const val SILERO_VAD_FILE = "silero_vad.onnx"
    const val WHISPER_ENCODER_FILE = "tiny-encoder.int8.onnx"
    const val WHISPER_DECODER_FILE = "tiny-decoder.int8.onnx"
    const val WHISPER_TOKENS_FILE = "tiny-tokens.txt"
    const val GEMMA_4_E2B_FILE = "gemma-4-E2B-it.litertlm"

    fun resolveModelPath(context: Context, fileName: String): String? {
        val extFile = context.getExternalFilesDir(null)?.let { File(it, "models/$fileName") }
        if (extFile != null && extFile.exists() && extFile.length() > 0L) {
            return extFile.absolutePath
        }

        val intFile = File(context.filesDir, "models/$fileName")
        if (intFile.exists() && intFile.length() > 0L) {
            return intFile.absolutePath
        }

        // Check APK assets/models/<fileName> and copy once if bundled.
        val assetPath = "models/$fileName"
        val copied = runCatching {
            context.assets.open(assetPath).use { input ->
                intFile.parentFile?.mkdirs()
                FileOutputStream(intFile).use { output -> input.copyTo(output) }
            }
            intFile.absolutePath
        }.getOrNull()

        return copied
    }
}
