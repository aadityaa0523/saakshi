package app.saakshi.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.saakshi.core.AppLanguage
import app.saakshi.core.words
import app.saakshi.handoff.PracticeScan
import app.saakshi.handoff.ScanReading
import app.saakshi.handoff.ScanVerdict
import app.saakshi.handoff.TraumaQr
import app.saakshi.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Live cards only display the code and fallback text. Practice can run a local reader. */
@Composable
internal fun HandoffQr(language: AppLanguage, message: String, practice: Boolean) = with(language) {
    Kicker(words("SCAN WITH ANOTHER PHONE", "दूसरे फ़ोन से स्कैन करें", "మరో ఫోన్‌తో స్కాన్ చేయండి"))
    Note(words("Anyone can scan this text. If scanning fails, read it aloud.",
        "यह जानकारी कोई भी स्कैन कर सकता है। ज़रूरत हो तो पढ़कर सुनाएँ।",
        "ఈ వివరాలను ఎవరైనా స్కాన్ చేయవచ్చు. కుదరకపోతే చదివి చెప్పండి."))
    key(message) {
        var ready by remember { mutableStateOf(false) }
        var pixels by remember { mutableIntStateOf(0) }
        val bitmap by produceState<android.graphics.Bitmap?>(null, message) {
            value = withContext(Dispatchers.Default) { TraumaQr.encodeBitmap(message, 960) }
            ready = true
        }
        bitmap?.let { image ->
            Image(image.asImageBitmap(), words("Incident QR", "घटना का QR", "ఘటన QR"),
                Modifier.widthIn(max = 460.dp).fillMaxWidth().aspectRatio(1f).onSizeChanged { pixels = it.width },
                filterQuality = FilterQuality.None)
            if (practice && pixels > 1) key(pixels) {
                val scope = rememberCoroutineScope()
                var reading by remember { mutableStateOf(false) }
                var results by remember { mutableStateOf(listOf<ScanReading>()) }
                Action(if (reading) words("Reading pixels…", "QR पढ़ रहे हैं…", "QR చదువుతోంది…")
                    else words("Test this QR offline", "QR ऑफ़लाइन जाँचें", "QR ఆఫ్‌లైన్‌లో పరీక్షించండి"),
                    enabled = !reading, primary = results.isEmpty()) {
                    if (!reading) {
                        reading = true
                        results = emptyList()
                        scope.launch {
                            try {
                                for (size in listOf(pixels, pixels / 2)) {
                                    results = results + PracticeScan.read(image, message, size)
                                }
                            } finally {
                                reading = false
                            }
                        }
                    }
                }
                if (reading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (results.isNotEmpty()) Panel {
                    Kicker(words("OFFLINE READ-BACK", "ऑफ़लाइन जाँच", "ఆఫ్‌లైన్ తనిఖీ"))
                    results.forEach { result ->
                        val status = when (result.verdict) {
                            ScanVerdict.EXACT -> words("Exact match", "पूरा मेल", "పూర్తిగా సరిపోయింది")
                            ScanVerdict.DIFFERENT -> words("Text differs", "अलग पाठ", "వచనం వేరు")
                            ScanVerdict.UNREADABLE -> words("Unreadable", "पढ़ा नहीं गया", "చదవలేకపోయింది")
                            ScanVerdict.UNAVAILABLE -> words("Reader unavailable", "रीडर उपलब्ध नहीं", "రీడర్ అందుబాటులో లేదు")
                        }
                        Text("${result.size} px   ·   $status   ·   ${result.elapsedMs} ms",
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            color = if (result.verdict == ScanVerdict.EXACT) SaakshiSuccessGreen else SaakshiYellow,
                            style = MaterialTheme.typography.titleMedium)
                    }
                }
                Note(words("ML Kit checks the QR image at display width and half width. This tests the text only. No camera or second phone is involved.",
                    "ML Kit स्क्रीन की पूरी और आधी चौड़ाई पर QR की जाँच करता है। केवल पाठ की जाँच है। कैमरा या दूसरा फ़ोन इस्तेमाल नहीं हुआ।",
                    "ML Kit పూర్తి, సగం వెడల్పుల్లో QRలోని వచనాన్ని తనిఖీ చేస్తుంది. కెమెరా లేదా రెండో ఫోన్ వాడదు."))
            }
        }
        if (!ready) LinearProgressIndicator(Modifier.fillMaxWidth())
        else if (bitmap == null) Note(words("QR unavailable", "QR उपलब्ध नहीं", "QR అందుబాటులో లేదు"), SaakshiYellow)
    }
    Text(message, color = SaakshiWhite, style = MaterialTheme.typography.bodyLarge)
}
