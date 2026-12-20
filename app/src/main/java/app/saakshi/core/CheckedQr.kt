package app.saakshi.core

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** Check the actual raster using ordinary QR detection, including UTF-8 and line breaks.
 * This checks one software reader, never the camera or the truth of the message. */
object CheckedQr {
    fun encode(text: String, side: Int): BitMatrix {
        require(side in 128..1024)
        val hints = mutableMapOf<EncodeHintType, Any>(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 4,
        )
        val writer = QRCodeWriter()
        val pixels = IntArray(side * side)
        // Try the encoder's default first, then the eight legal QR mask patterns.
        // Leave the content, error correction and quiet zone unchanged.
        for (mask in -1..7) {
            if (mask >= 0) hints[EncodeHintType.QR_MASK_PATTERN] = mask
            val matrix = writer.encode(text, BarcodeFormat.QR_CODE, side, side, hints)
            require(matrix.width == side && matrix.height == side)
            for (y in 0 until side) for (x in 0 until side) {
                pixels[y * side + x] = if (matrix[x, y]) 0xff000000.toInt() else -1
            }
            val input = RGBLuminanceSource(side, side, pixels)
            val decoded = try {
                QRCodeReader().decode(BinaryBitmap(HybridBinarizer(input))).text
            } catch (_: ReaderException) {
                continue
            }
            if (decoded == text) return matrix
        }
        error("No exact QR read-back at this size")
    }
}
