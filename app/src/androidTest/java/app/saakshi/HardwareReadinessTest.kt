package app.saakshi

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Color
import android.os.Build
import androidx.core.graphics.createBitmap
import androidx.test.platform.app.InstrumentationRegistry
import app.saakshi.core.Landmark
import app.saakshi.ui.screens.SignScript
import app.saakshi.ui.screens.readSign
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Camera-free inference check using the same ML Kit recognizer and candidate filter as LandmarkEditor. */
class HardwareReadinessTest {
    private data class SignCase(
        val label: String,
        val text: String,
        val expected: String?,
        val size: Int,
        val tilt: Float = 0f,
        val dim: Boolean = false,
    )

    private fun sign(spec: SignCase): Bitmap {
        val width = spec.size
        val height = (width * .42f).toInt()
        val bitmap = createBitmap(width, height)
        Canvas(bitmap).apply {
            drawColor(if (spec.dim) 0xff26362f.toInt() else 0xff075040.toInt())
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (spec.dim) 0xffc9d2ce.toInt() else Color.WHITE
                isFakeBoldText = true
                textSize = width * .095f
            }
            save()
            rotate(spec.tilt, width / 2f, height / 2f)
            drawText(spec.text, width * .05f, height * .59f, paint)
            restore()
        }
        return bitmap
    }

    @Test fun timedSyntheticSignOcrAndCandidateFiltering() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val cases = listOf(
            SignCase("bright-level", "Lake Gate 7", "Lake Gate 7", 960),
            SignCase("bright-small", "Willow Quay 8", "Willow Quay 8", 720, -2f),
            SignCase("dim", "Pine Ferry 3", "Pine Ferry 3", 800, 1f, dim = true),
            SignCase("tilted", "Cedar Loop 5", "Cedar Loop 5", 900, 7f),
            // Every digit matters. A prefix match is a miss.
            SignCase("ambiguous-detail", "Maple Row 6 8", "Maple Row 6 8", 840, -4f),
            // This must never produce a usable candidate after the production filter.
            SignCase("negative-phone", "Call 1234567890", null, 760),
        )
        val csv = mutableListOf("case,manufacturer,model,api,abi,width_px,input,expected,candidates,outcome,elapsed_ms")
        var positiveMatches = 0
        var negativeRejected = false
        runBlocking {
            cases.forEach { spec ->
                val image = sign(spec)
                val result = readSign(image, SignScript.LATIN)
                val elapsed = result.elapsedMs
                val candidates = result.lines.map { it.label }
                val matched = spec.expected?.let { expected ->
                    candidates.any { it.equals(expected, ignoreCase = true) }
                } ?: false
                val outcome = when {
                    result.unavailable -> "TIMEOUT_OR_ERROR"
                    spec.expected == null && candidates.isEmpty() -> "REJECTED"
                    spec.expected == null -> "UNEXPECTED_CANDIDATE"
                    matched -> "MATCH"
                    candidates.isEmpty() -> "EMPTY"
                    else -> "MISMATCH"
                }
                if (spec.expected != null && matched) positiveMatches++
                if (spec.expected == null && !result.unavailable && candidates.isEmpty()) negativeRejected = true
                csv += listOf(
                    spec.label, Build.MANUFACTURER, Build.MODEL, Build.VERSION.SDK_INT.toString(),
                    Build.SUPPORTED_ABIS.firstOrNull().orEmpty(), spec.size.toString(), spec.text,
                    spec.expected.orEmpty(), candidates.joinToString(" | "), outcome, elapsed.toString(),
                ).joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }
            }
        }

        if (InstrumentationRegistry.getArguments().getString("capturePractice") == "true") {
            val dir = requireNotNull(context.getExternalFilesDir(null))
            File(dir, "hardware-readiness.csv").writeText(csv.joinToString("\n", postfix = "\n"))
        }
        val filtered = Landmark.candidates(listOf("Lake Gate 7", "https://example.com", "Call 1234567890", "Lake Gate 7"))
        assertTrue("filter should retain the safe sign clue and remove URL, phone, and duplicate", filtered == listOf("Lake Gate 7"))
        assertTrue("at least 3 of 5 varied positive signs should match; got $positiveMatches; see CSV", positiveMatches >= 3)
        assertTrue("negative phone sign should yield no safe candidate", negativeRejected)
        android.util.Log.i("HardwareReadiness", "Positive OCR matches $positiveMatches/5; negative phone rejected=$negativeRejected; ABI=${Build.SUPPORTED_ABIS.firstOrNull()}")
    }
}
