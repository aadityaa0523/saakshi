package app.saakshi.handoff

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.core.graphics.scale
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A second implementation reads pixels, never the writer's matrix or a cached result. */
internal enum class ScanVerdict { EXACT, DIFFERENT, UNREADABLE, UNAVAILABLE }

internal data class ScanReading(val size: Int, val verdict: ScanVerdict, val elapsedMs: Long)

internal object PracticeScan {
    // Compare the entire string, including line breaks, script and practice warning.
    suspend fun read(image: Bitmap, expected: String, width: Int): ScanReading = withContext(Dispatchers.IO) {
        val started = SystemClock.elapsedRealtime()
        val result = try {
            val square = image.scale(width, width, false)
            val options = BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
            val scanner = BarcodeScanning.getClient(options)
            try {
                val codes = Tasks.await(scanner.process(InputImage.fromBitmap(square, 0)), 12, TimeUnit.SECONDS)
                val recovered = codes.singleOrNull()?.rawValue
                when {
                    recovered == null -> ScanVerdict.UNREADABLE
                    recovered == expected -> ScanVerdict.EXACT
                    else -> ScanVerdict.DIFFERENT
                }
            } finally {
                scanner.close()
            }
        } catch (e: java.util.concurrent.CancellationException) {
            throw e
        } catch (_: Exception) {
            ScanVerdict.UNAVAILABLE
        }
        ScanReading(width, result, SystemClock.elapsedRealtime() - started)
    }
}
