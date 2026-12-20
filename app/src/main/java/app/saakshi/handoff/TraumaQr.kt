package app.saakshi.handoff

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.createBitmap
import app.saakshi.core.CheckedQr

/**
 * Generates high-contrast QR bitmaps offline using ZXing core.
 */
object TraumaQr {
    internal fun encodeMatrix(payload: String, sizePx: Int) = CheckedQr.encode(payload, sizePx)

    fun encodeBitmap(payload: String, sizePx: Int = 560): Bitmap? {
        return runCatching {
            val matrix = encodeMatrix(payload, sizePx)
            require(matrix.width == sizePx && matrix.height == sizePx)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            createBitmap(sizePx, sizePx).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        }.getOrNull()
    }
}
