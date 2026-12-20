package app.saakshi.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saakshi.core.*
import app.saakshi.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class Photo(val file: String, val credit: String)

private val photos = listOf(
    Photo("metro.jpg", "Ashish itct · CC BY-SA 4.0"),
    Photo("highway.jpg", "Bernard Gagnon · CC BY-SA 3.0"),
    Photo("station.jpg", "MikeLynch · CC BY-SA 3.0"),
    Photo("terminal.jpg", "Kool Nerd 123 · CC BY-SA 4.0"),
    Photo("junction.jpg", "Ravi Dwivedi · CC BY-SA 4.0"),
    Photo("oblique.jpg", "Ravi Dwivedi · CC BY-SA 4.0"),
    Photo("warning.jpg", "Pappinupappi1001 · CC0 1.0"),
    Photo("curve.jpg", "Billjones94 · CC BY-SA 4.0"),
)

@Composable
internal fun ScriptPicker(selectedScript: SignScript, enabled: Boolean, pick: (SignScript) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SignScript.entries.forEach { option ->
            val active = option == selectedScript
            Surface(onClick = { pick(option) }, enabled = enabled,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { selected = active },
                shape = RoundedCornerShape(10.dp),
                color = if (active) SaakshiYellow else SaakshiSurfaceElevated,
                contentColor = if (active) SaakshiBlack else SaakshiWhite) {
                Box(contentAlignment = Alignment.Center) {
                    Text(option.label, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** A separate exercise. No incoming or outgoing incident, camera, link, file picker or account. */
@Composable
internal fun PhotoDrill(lang: AppLanguage, exit: () -> Unit) = with(lang) {
    val assets = LocalContext.current.assets
    var index by rememberSaveable { mutableIntStateOf(0) }
    var script by rememberSaveable { mutableStateOf(if (lang == AppLanguage.HINDI) SignScript.DEVANAGARI else SignScript.LATIN) }
    var credits by remember { mutableStateOf(false) }
    var confirmed by remember { mutableStateOf<String?>(null) }
    val back = words("Back to practice", "अभ्यास पर लौटें", "సాధనకు తిరిగి వెళ్లండి")
    fun leave() {
        when {
            credits -> credits = false
            confirmed != null -> confirmed = null
            else -> exit()
        }
    }
    BackHandler { leave() }
    if (credits) {
        PhonePage {
            Action(words("Back to sign", "बोर्ड पर वापस", "బోర్డుకు తిరిగి")) { leave() }
            Kicker(words("PHOTO CREDITS", "तस्वीरों का श्रेय", "ఫోటోల వివరాలు"))
            val attribution = remember { assets.open("licenses/Indian-signs.txt").bufferedReader().use { it.readText() } }
            Note(attribution, SaakshiWhite)
        }
        return@with
    }
    confirmed?.let { clue ->
        PhonePage {
            Kicker(words("PRACTICE  /  DO NOT CALL", "अभ्यास  /  कॉल न करें", "సాధన  /  కాల్ చేయవద్దు"))
            Text(clue, style = MaterialTheme.typography.headlineMedium, color = SaakshiWhite)
            Note(words("Only the text you approved goes into this practice QR. A destination sign does not locate you.",
                "केवल आपकी चुनी पंक्ति अभ्यास QR में है। बोर्ड पर लिखा शहर आपकी जगह नहीं बताता।",
                "మీరు ఆమోదించిన పాఠ్యం మాత్రమే సాధన QRలో ఉంటుంది. బోర్డు మీ స్థానం చెప్పదు."))
            Action(words("Read another sign", "दूसरा बोर्ड पढ़ें", "మరో బోర్డు చదవండి")) {
                confirmed = null
                index = (index + 1) % photos.size
            }
            HandoffQr(lang, words("PRACTICE • DO NOT CALL\nSign text only. Location unverified.",
                "अभ्यास • कॉल न करें\nसिर्फ़ बोर्ड का पाठ। जगह की पुष्टि नहीं।",
                "సాధన • కాల్ చేయవద్దు\nబోర్డు పాఠ్యం మాత్రమే. స్థానం నిర్ధారణ కాలేదు.") + "\n" + clue, true)
            Action(back, onClick = exit)
        }
        return@with
    }
    val photo = photos[index]
    key(photo.file) {
        val image by produceState<Bitmap?>(null) {
            value = withContext(Dispatchers.IO) {
                runCatching { assets.open("signs/" + photo.file).use { BitmapFactory.decodeStream(it) } }.getOrNull()
            }
        }
        PhonePage {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Kicker(words("SIGN READER", "बोर्ड पढ़ें", "బోర్డు చదవండి") + "   ·   ${index + 1} / ${photos.size}")
                Spacer(Modifier.weight(1f))
                TextButton(onClick = exit) { Text(back) }
            }
            Note(words("Practice only. Pick the script, read the photo and check each suggestion.",
                "अभ्यास। लिपि चुनें, तस्वीर पढ़ें और हर सुझाव जाँचें।",
                "సాధన మాత్రమే. లిపిని ఎంచుకోండి, ఫోటో చదివి ప్రతి సూచన తనిఖీ చేయండి."))
            key(script) {
                val scope = rememberCoroutineScope()
                var busy by remember { mutableStateOf(false) }
                var result by remember { mutableStateOf<SignRead?>(null) }
                var chosen by remember { mutableStateOf<SignLine?>(null) }
                var draft by remember { mutableStateOf("") }
                val bitmap = image
                if (bitmap != null) {
                    SignPhoto(bitmap, chosen, words("Sign photo", "बोर्ड की तस्वीर", "బోర్డు ఫోటో") + " ${index + 1}")
                } else Note(words("Photo unavailable or loading", "तस्वीर नहीं मिली या लोड हो रही है", "ఫోటో లేదు లేదా లోడ్ అవుతోంది"))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Action(words("Previous", "पिछला", "మునుపటి"), Modifier.weight(1f), enabled = !busy) {
                        index = (index + photos.lastIndex) % photos.size
                    }
                    Action(words("Next photo", "अगली तस्वीर", "తదుపరి ఫోటో"), Modifier.weight(1f), enabled = !busy) {
                        index = (index + 1) % photos.size
                    }
                }
                ScriptPicker(script, !busy) { script = it }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (result == null) Action(words("Read on this phone", "फ़ोन पर पढ़ें", "ఫోన్‌లో చదవండి"),
                    primary = true, enabled = !busy && bitmap != null) {
                    if (busy || bitmap == null) return@Action
                    busy = true
                    scope.launch {
                        try { result = readSign(bitmap, script) } finally { busy = false }
                    }
                }
                result?.let { read ->
                    val status = when {
                        read.unavailable -> words("Reader unavailable", "रीडर उपलब्ध नहीं", "రీడర్ అందుబాటులో లేదు")
                        read.lines.isEmpty() -> words("No place suggestion", "जगह का सुझाव नहीं", "స్థలం సూచన లేదు")
                        else -> words("Tap a line to find it above", "ऊपर देखने के लिए पंक्ति चुनें", "పైన చూడటానికి పంక్తిని ఎంచుకోండి")
                    }
                    Text(status + "  ·  ${read.elapsedMs} ms", color = SaakshiYellow, fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    read.lines.forEach { line ->
                        Action(line.label, Modifier.semantics { selected = chosen == line }) {
                            chosen = line
                            draft = line.label
                        }
                    }
                    if (bitmap != null) SelectedLine(bitmap, chosen, lang)
                    Note(words("Check spelling. Reject warnings, personal details and distant destinations. Never infer your position.",
                        "वर्तनी जाँचें। चेतावनी, निजी विवरण या दूर के शहर को अपनी जगह न मानें।",
                        "అక్షరాలు తనిఖీ చేయండి. హెచ్చరికలు, వ్యక్తిగత వివరాలు లేదా దూరంలోని ఊరిని మీ స్థానంగా భావించవద్దు."))
                    OutlinedTextField(draft, { draft = it.take(Landmark.LIMIT) }, Modifier.fillMaxWidth(),
                        label = { Text(words("Correct the sign text", "बोर्ड का पाठ सुधारें", "బోర్డు పాఠ్యం సవరించండి")) }, singleLine = true)
                    val checked = SignClue.suggest(draft, script == SignScript.DEVANAGARI)
                    if (checked == null && draft.isNotBlank()) Note(words("Use the selected script. Leave out links, plates and phone numbers.",
                        "चुनी हुई लिपि में लिखें। लिंक, नंबर प्लेट और फ़ोन नंबर हटाएँ।",
                        "ఎంచుకున్న లిపి వాడండి. లింకులు, వాహన నంబర్లు, ఫోన్ నంబర్లు తీసివేయండి."))
                    Action(words("Confirm for practice QR", "अभ्यास QR के लिए पुष्टि करें", "సాధన QR కోసం నిర్ధారించండి"),
                        primary = true, enabled = checked != null) { confirmed = checked }
                    Action(words("Reject and clear", "हटाएँ और फिर शुरू करें", "తీసివేసి మళ్లీ ప్రయత్నించండి")) {
                        draft = ""
                        chosen = null
                        result = null
                    }
                }
            }
            TextButton(onClick = { credits = true }) { Text("© " + photo.credit + "  ·  Wikimedia Commons") }
        }
    }
}

@Composable
private fun SignPhoto(bitmap: Bitmap, line: SignLine?, description: String) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(SaakshiSurface)) {
        Image(bitmap.asImageBitmap(), description, Modifier.fillMaxWidth().aspectRatio(bitmap.width.toFloat() / bitmap.height))
        line?.bounds?.let { box ->
            Canvas(Modifier.matchParentSize()) {
                val sx = size.width / bitmap.width
                val sy = size.height / bitmap.height
                val offset = Offset(box.left * sx, box.top * sy)
                val dimensions = Size(box.width() * sx, box.height() * sy)
                drawRect(Color.Black, offset, dimensions, style = Stroke(5.dp.toPx()))
                drawRect(SaakshiYellow, offset, dimensions, style = Stroke(3.dp.toPx()))
            }
        }
    }
}

/** Magnify the actual pixels at the selected bounds. Invalid or missing geometry hides the crop. */
@Composable
internal fun SelectedLine(bitmap: Bitmap, selected: SignLine?, lang: AppLanguage) {
    val box = selected?.bounds ?: return
    val detail = remember(bitmap, box) {
        val pad = (box.height() / 5).coerceAtLeast(2)
        val left = (box.left - pad).coerceIn(0, bitmap.width)
        val right = (box.right + pad).coerceIn(0, bitmap.width)
        val top = (box.top - pad).coerceIn(0, bitmap.height)
        val bottom = (box.bottom + pad).coerceIn(0, bitmap.height)
        if (right <= left || bottom <= top) null
        else Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top).asImageBitmap()
    } ?: return
    Image(detail, lang.words("Selected sign detail", "बोर्ड का चुना हिस्सा", "ఎంచుకున్న బోర్డు భాగం"),
        Modifier.fillMaxWidth().heightIn(min = 48.dp, max = 108.dp).clip(RoundedCornerShape(12.dp)))
}
