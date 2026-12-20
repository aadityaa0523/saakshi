package app.saakshi.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.saakshi.core.*
import app.saakshi.ui.theme.*
import kotlinx.coroutines.launch

/** Draw a fictional road sign for a reproducible, camera-free inference. No expected text is passed to ML Kit. */
private fun practiceSign(): Bitmap {
    val sign = createBitmap(960, 340)
    Canvas(sign).apply {
        drawColor(0xff075040.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 8f
        }
        drawRoundRect(14f, 14f, 946f, 326f, 24f, 24f, p)
        p.style = Paint.Style.FILL
        p.isFakeBoldText = true
        p.textSize = 90f
        drawText("Lake Gate 7", 70f, 150f, p)
        p.textSize = 64f
        drawText("Exit 24", 72f, 260f, p)
        p.strokeWidth = 20f
        drawLine(740f, 222f, 855f, 107f, p)
        drawLine(766f, 110f, 860f, 110f, p)
        drawLine(850f, 100f, 850f, 194f, p)
    }
    return sign
}

/** One visible frame on explicit tap. The app never saves images or sends them to a server. */
@Composable
fun LandmarkEditor(language: AppLanguage, practice: Boolean, current: String?, onDone: (String?) -> Unit) = with(language) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var draft by remember { mutableStateOf(current.orEmpty()) }
    var camera by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var candidates by remember { mutableStateOf(emptyList<SignLine>()) }
    var frame by remember { mutableStateOf<Bitmap?>(null) }
    var selected by remember { mutableStateOf<SignLine?>(null) }
    fun discardFrame() {
        selected = null
        frame = null
        candidates = emptyList()
    }
    var duration by remember { mutableStateOf<Long?>(null) }
    var processing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var script by remember { mutableStateOf(if (practice || language != AppLanguage.HINDI) SignScript.LATIN else SignScript.DEVANAGARI) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        camera = granted
        failed = !granted
    }
    fun read(bitmap: Bitmap?) {
        if (processing) return
        failed = bitmap == null
        discardFrame()
        duration = null
        if (bitmap == null) { camera = false; return }
        processing = true
        camera = false
        scope.launch {
            try {
                val reading = readSign(bitmap, script)
                duration = reading.elapsedMs
                candidates = reading.lines
                if (candidates.isNotEmpty()) frame = bitmap
                failed = candidates.isEmpty()
            } finally {
                processing = false
            }
        }
    }
    Kicker(words("LANDMARK • OPTIONAL", "निशानी • वैकल्पिक", "గుర్తు • ఐచ్ఛికం"))
    if (!practice) Note(words("ML Kit reads on this phone. Google may receive usage metrics.",
        "ML Kit फ़ोन पर पढ़ता है। Google को उपयोग के आँकड़े मिल सकते हैं।",
        "ML Kit ఫోన్‌లో చదువుతుంది. వినియోగ గణాంకాలు Googleకు వెళ్లవచ్చు."))
    Note(words("Stay safe. Only use a visible sign. Check the text before sharing. Leave out names and phone numbers.",
        "सुरक्षित रहें। सामने दिख रहे बोर्ड का ही उपयोग करें। साझा करने से पहले जाँचें। नाम या नंबर न लिखें।",
        "సురక్షితంగా ఉండండి. కనిపించే బోర్డు మాత్రమే వాడండి. వివరాలు తనిఖీ చేయండి. పేర్లు, ఫోన్ నంబర్లు వద్దు."))
    if (practice) {
        val sample = remember { practiceSign() }
        Image(sample.asImageBitmap(), words("Practice sign", "अभ्यास का बोर्ड", "సాధన బోర్డు") +
            ", Lake Gate 7, Exit 24", Modifier.fillMaxWidth().aspectRatio(960f / 340f))
        Action(words("Read sample sign offline", "नमूना बोर्ड ऑफ़लाइन पढ़ें",
            "నమూనా బోర్డు ఆఫ్‌లైన్‌లో చదవండి"), enabled = !processing) { read(sample) }
    } else if (camera) {
        val preview = remember(context) { PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
        var streaming by remember(preview) { mutableStateOf(false) }
        DisposableEffect(preview, owner) {
            val observer = Observer<PreviewView.StreamState> { streaming = it == PreviewView.StreamState.STREAMING }
            preview.previewStreamState.observe(owner, observer)
            onDispose { preview.previewStreamState.removeObserver(observer) }
        }
        LifecycleResumeEffect(Unit, lifecycleOwner = owner) {
            val controller = runCatching {
                LifecycleCameraController(context).apply { setEnabledUseCases(0) }
            }.getOrNull()
            if (controller == null) { camera = false; failed = true }
            else runCatching {
                preview.controller = controller
                controller.bindToLifecycle(owner)
            }.onFailure { camera = false; failed = true }
            onPauseOrDispose {
                preview.controller = null
                controller?.unbind()
                camera = false
            }
        }
        AndroidView(factory = { preview }, modifier = Modifier.fillMaxWidth().height(195.dp))
        if (!streaming) Note(words("Waiting for camera. Close it to type instead.",
            "कैमरे का इंतज़ार है। लिखने के लिए कैमरा बंद करें।", "కెమెరా సిద్ధమవుతోంది. టైప్ చేయాలంటే దాన్ని మూసివేయండి."))
        Action(words("Read this sign", "बोर्ड पढ़ें", "బోర్డు చదవండి"), enabled = streaming) {
            read(runCatching { preview.bitmap }.getOrNull())
        }
        Action(words("Close camera", "कैमरा बंद करें", "కెమెరా మూసివేయండి")) { camera = false }
    } else {
        Note(words("Choose the writing on the sign. For Telugu, type the place below.",
            "बोर्ड की लिपि चुनें। तेलुगु में जगह नीचे टाइप करें।",
            "బోర్డు లిపిని ఎంచుకోండి. తెలుగు పేరు కింద టైప్ చేయండి."))
        ScriptPicker(script, !processing) {
            if (script != it) {
                if (selected?.label == draft) draft = ""
                script = it
                discardFrame()
                duration = null
                failed = false
            }
        }
        Action(if (script == SignScript.LATIN)
            words("Scan an English sign", "अंग्रेज़ी बोर्ड स्कैन करें", "ఇంగ్లీష్ బోర్డు స్కాన్ చేయండి")
            else words("Scan a Hindi sign", "हिंदी बोर्ड स्कैन करें", "హిందీ బోర్డు స్కాన్ చేయండి"),
            enabled = !processing) {
            failed = false
            if (selected?.label == draft) draft = ""
            discardFrame()
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
                camera = true
            else request.launch(Manifest.permission.CAMERA)
        }
    }
    if (processing) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (failed) Note(words("Couldn’t read a sign. Type it below or continue without it.",
        "बोर्ड नहीं पढ़ सके। नीचे लिखें या आगे बढ़ें।", "చదవలేకపోయాం. కింద రాయండి లేదా కొనసాగండి."), SaakshiYellow)
    if (candidates.isNotEmpty()) {
        Note(words("On-device suggestions · Tap to edit", "फ़ोन के सुझाव · बदलने के लिए टैप करें", "ఫోన్ సూచనలు · మార్చడానికి నొక్కండి") + " · $duration ms", SaakshiSuccessGreen)
        candidates.forEach { line -> Action(line.label) { selected = line; draft = line.label } }
        frame?.let { SelectedLine(it, selected, language) }
        Note(words("Check every character. A destination sign does not locate you.",
            "हर अक्षर जाँचें। बोर्ड पर लिखा शहर आपकी जगह नहीं बताता।",
            "ప్రతి అక్షరం తనిఖీ చేయండి. బోర్డు మీ స్థానం చెప్పదు."))
    }
    OutlinedTextField(draft, { draft = it.take(Landmark.LIMIT) }, Modifier.fillMaxWidth(),
        label = { Text(words("Road, exit or landmark", "सड़क, निकास या निशानी", "రోడ్డు, ఎగ్జిట్ లేదా గుర్తు")) }, singleLine = true)
    val valid = SignClue.manual(draft)
    if (draft.isNotBlank() && valid == null) Note(words("Use a short place name without warnings, plates, links or phone numbers.",
        "छोटा स्थान नाम लिखें। लिंक या नंबर नहीं।", "చిన్న స్థలం పేరు రాయండి. లింక్‌లు, ఫోన్ నంబర్లు వద్దు."))
    Action(words("Confirm landmark", "निशानी की पुष्टि करें", "గుర్తు నిర్ధారించండి"), primary = true,
        enabled = valid != null && !processing) { onDone(valid) }
    if (current != null) Action(words("Remove landmark", "निशानी हटाएँ", "గుర్తు తొలగించండి")) { onDone(null) }
    Action(words("Cancel", "रद्द करें", "రద్దు చేయండి")) { onDone(current) }
}
