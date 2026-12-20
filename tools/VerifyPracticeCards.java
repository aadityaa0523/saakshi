import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.imageio.ImageIO;

/** Read the actual PNGs embedded in the exported drill. Each input line contains
 * the expected UTF-8 report and PNG bytes, both Base64, separated by a tab. */
class VerifyPracticeCards {
    public static void main(String[] args) throws Exception {
        var reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.US_ASCII));
        var decoder = Base64.getDecoder();
        ImageIO.setUseCache(false);
        int count = 0;
        for (String row; (row = reader.readLine()) != null;) {
            int id = ++count;
            String[] pair = row.split("\\t", -1);
            if (pair.length != 2 || pair[1].length() > 32768) {
                throw new IllegalArgumentException("Invalid data at card " + id);
            }
            String expected = new String(decoder.decode(pair[0]), StandardCharsets.UTF_8);
            byte[] png = decoder.decode(pair[1]);
            var header = ByteBuffer.wrap(png);
            if (png.length < 33 || header.getLong(0) != 0x89504e470d0a1a0aL
                    || header.getInt(12) != 0x49484452 || header.getInt(16) != 720 || header.getInt(20) != 720) {
                throw new IllegalArgumentException("Unexpected PNG header at card " + id);
            }
            var image = ImageIO.read(new ByteArrayInputStream(png));
            int[] pixels = image.getRGB(0, 0, 720, 720, null, 0, 720);
            var source = new RGBLuminanceSource(720, 720, pixels);
            var actual = new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(source))).getText();
            if (!expected.equals(actual)) {
                throw new IllegalStateException("Embedded QR does not match the report at card " + id);
            }
        }
        if (count != 60) throw new IllegalStateException("Expected 60 cards, found " + count);
    }
}
