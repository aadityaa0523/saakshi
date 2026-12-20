package app.saakshi

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.util.Log
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import app.saakshi.core.*
import app.saakshi.handoff.PracticeScan
import app.saakshi.handoff.ScanVerdict
import app.saakshi.handoff.TraumaQr
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Synthetic optical transfer exercise. No camera, network, or physical-device claim is made. */
class OpticalTransferTest {
    private fun transfer(source: Bitmap, angle: Float, lowContrast: Boolean, damage: Boolean): Bitmap {
        val small = source.scale(480, 480, false)
        val sample = createBitmap(480, 480)
        val canvas = Canvas(sample)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
            if (lowContrast) colorFilter = android.graphics.ColorMatrixColorFilter(
                floatArrayOf(.62f,0f,0f,0f,72f, 0f,.62f,0f,0f,72f, 0f,0f,.62f,0f,72f, 0f,0f,0f,1f,0f))
        }
        canvas.drawBitmap(small, 0f, 0f, paint)
        val rotated = createBitmap(560, 560)
        Canvas(rotated).apply {
            drawColor(Color.WHITE)
            drawBitmap(sample, Matrix().apply {
                postTranslate(-240f, -240f)
                postRotate(angle)
                postTranslate(280f, 280f)
            }, Paint(Paint.FILTER_BITMAP_FLAG))
            // Erase the top two finder patterns. Small central marks can be corrected by QR redundancy.
            if (damage) drawRect(0f, 0f, 560f, 200f, Paint().apply { color = Color.WHITE })
        }
        return rotated
    }

    @Test fun samePinOppositeLevelsNeverPassAsTheSameHandoff() = runBlocking {
        val base = Relay(1_798_000_000_000L, RoadDrill.LAT, RoadDrill.LON, practice = true,
            confirmedLandmark = RoadDrill.LANDMARK, toward = RoadDrill.TOWARD)
        val rows = mutableListOf("language,encoded_level,expected_level,verdict,reader_ms")
        for (lang in AppLanguage.entries) for (level in FlyoverReport.entries) {
            val message = base.copy(flyover = level).summary(lang)
            val image = requireNotNull(TraumaQr.encodeBitmap(message, 960))
            val opposite = if (level == FlyoverReport.ON) FlyoverReport.BELOW else FlyoverReport.ON
            for (expected in listOf(level, opposite)) {
                val check = PracticeScan.read(image, base.copy(flyover = expected).summary(lang), 960)
                rows += "$lang,$level,$expected,${check.verdict},${check.elapsedMs}"
                assertEquals("$lang $level vs $expected",
                    if (level == expected) ScanVerdict.EXACT else ScanVerdict.DIFFERENT, check.verdict)
            }
            image.recycle()
        }
        if (InstrumentationRegistry.getArguments().getString("capturePractice") == "true") {
            val dir = requireNotNull(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null))
            File(dir, "flyover-qr.csv").writeText(rows.joinToString("\n", postfix = "\n"))
        }
        Unit
    }

    @Test fun degradedPracticeQrDecodesExactlyAndDamagedControlIsRejected() = runBlocking {
        val scene = Relay(1_798_000_000_000L, RoadDrill.LAT, RoadDrill.LON, practice = true,
            confirmedLandmark = RoadDrill.LANDMARK, toward = RoadDrill.TOWARD,
            connected = Observation.NO, scene = Scene(caller = Caller.OTHER))
        val expected = scene.summary(AppLanguage.ENGLISH)
        val original = requireNotNull(TraumaQr.encodeBitmap(expected, 960))
        val cases = listOf("mild" to transfer(original, 4f, false, false),
            "low_contrast" to transfer(original, -5f, true, false),
            "damaged" to transfer(original, 3f, false, true))
        val rows = mutableListOf("case,source_px,reader_px,verdict,elapsed_ms")
        val results = cases.associate { (name, bitmap) ->
            val reading = PracticeScan.read(bitmap, expected, bitmap.width)
            rows += "$name,${bitmap.width},${reading.size},${reading.verdict},${reading.elapsedMs}"
            name to reading.verdict
        }
        val wrong = scene.copy(toward = RoadDrill.OTHER_SIDE).summary(AppLanguage.ENGLISH)
        val mild = cases.first().second
        val mismatch = PracticeScan.read(mild, wrong, mild.width)
        rows += "wrong_direction,${mild.width},${mismatch.size},${mismatch.verdict},${mismatch.elapsedMs}"
        if (InstrumentationRegistry.getArguments().getString("capturePractice") == "true") {
            val dir = requireNotNull(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null))
            File(dir, "optical-transfer.csv").writeText(rows.joinToString("\n", postfix = "\n"))
        }
        Log.i("OpticalTransferTest", "Synthetic only. $results, wrong direction ${mismatch.verdict}")
        assertEquals(ScanVerdict.EXACT, results["mild"])
        assertEquals(ScanVerdict.EXACT, results["low_contrast"])
        assertEquals(ScanVerdict.UNREADABLE, results["damaged"])
        assertEquals(ScanVerdict.DIFFERENT, mismatch.verdict)
    }
}
