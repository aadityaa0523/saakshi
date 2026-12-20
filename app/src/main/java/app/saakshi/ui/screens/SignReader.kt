package app.saakshi.ui.screens

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import app.saakshi.core.SignClue
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

internal enum class SignScript(val label: String) { LATIN("English"), DEVANAGARI("हिन्दी") }
internal data class SignLine(val label: String, val bounds: Rect?)
internal data class SignRead(val lines: List<SignLine>, val elapsedMs: Long, val unavailable: Boolean)

/** Camera, bundled photos and measured tests share this reader. No expected labels or photo ID. */
internal suspend fun readSign(image: Bitmap, script: SignScript): SignRead = withContext(Dispatchers.IO) {
    val start = SystemClock.elapsedRealtime()
    try {
        val reader = when (script) {
            SignScript.LATIN -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            SignScript.DEVANAGARI -> TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        }
        try {
            val result = Tasks.await(reader.process(InputImage.fromBitmap(image, 0)), 10, TimeUnit.SECONDS)
            val lines = result.textBlocks.flatMap { it.lines }.mapNotNull { line ->
                val label = SignClue.suggest(line.text, script == SignScript.DEVANAGARI)
                label?.let { SignLine(it, line.boundingBox) }
            }.sortedByDescending { it.bounds?.height() ?: 0 }
                .distinctBy { it.label.lowercase() }.take(4)
            SignRead(lines, SystemClock.elapsedRealtime() - start, false)
        } finally {
            reader.close()
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        SignRead(emptyList(), SystemClock.elapsedRealtime() - start, true)
    }
}
