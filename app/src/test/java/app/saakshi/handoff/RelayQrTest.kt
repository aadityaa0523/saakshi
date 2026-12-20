package app.saakshi.handoff

import app.saakshi.core.*
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Test

class RelayQrTest {
    @Test fun utf8HandoffSurvivesQrEncodingAndReading() {
        for (language in AppLanguage.entries) for (practice in listOf(false, true)) for (level in FlyoverReport.entries) {
            val text = Relay(1700000000000L, 17.44, 78.34, Observation.YES, Observation.UNKNOWN,
                Observation.NO, practice, "NH 44 ఎగ్జిట్ २४", flyover = level).summary(language)
            val side = 720
            val matrix = TraumaQr.encodeMatrix(text, side)
            val pixels = IntArray(side * side) { if (matrix[it % side, it / side]) 0xff000000.toInt() else -1 }
            val frame = RGBLuminanceSource(side, side, pixels)
            val decoded = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(frame)))
            assertEquals(text, decoded.text)
        }
    }
}
