package app.saakshi.rescue

import android.os.*
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.saakshi.SaakshiApp
import app.saakshi.core.*
import app.saakshi.handoff.DialerLauncher
import app.saakshi.handoff.TraumaQr
import app.saakshi.proof.RahVeerForm
import app.saakshi.service.RescueSnapshot
import app.saakshi.ui.screens.*
import app.saakshi.ui.theme.*

/** Displays a minimal public handoff without dismissing the device keyguard. */
class RescueActivity : ComponentActivity() {
    private var vibrator: Vibrator? = null
    private var vibrating = false
    private var lastSpokenSecond = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        initVibrator()
        val app = application as SaakshiApp
        val controller = app.rescueController
        setContent {
            SaakshiTheme {
                val snap by controller.snapshot.collectAsStateWithLifecycle()
                val lang by app.guideLanguage.collectAsStateWithLifecycle()
                var confirm by remember { mutableStateOf(false) }
                var unlocked by remember { mutableStateOf(false) }
                val paused by app.beaconController.isSirenPaused.collectAsStateWithLifecycle()
                LifecycleResumeEffect(Unit) {
                    unlocked = !DialerLauncher.isDeviceLocked(this@RescueActivity)
                    onPauseOrDispose {
                        unlocked = false
                        app.stopSpeechAi()
                    }
                }
                BackHandler { if (snap.state == RescueState.RESCUE) confirm = true }
                LaunchedEffect(snap.state, snap.countdownSecondsRemaining) {
                    if (snap.state == RescueState.COUNTDOWN) {
                        startCountdownVibration()
                        val seconds = snap.countdownSecondsRemaining
                        if (seconds > 0 && seconds % 5 == 0 && seconds != lastSpokenSecond) {
                            lastSpokenSecond = seconds
                            speakCountdownPrompt(app, lang, seconds)
                        }
                    } else stopVibration()
                }
                when (snap.state) {
                    RescueState.COUNTDOWN -> CountdownScreen(snap, lang, false,
                        onCancel = { controller.cancelRescue() },
                        onHelp = { controller.onCountdownExpired(requestedEarly = true) })
                    RescueState.RESCUE -> RelayScreen(
                        snapshot = snap, language = lang, onLanguage = app::setGuideLanguage,
                        onDial = {
                            app.beaconController.silence()
                            app.stopSpeechAi()
                            app.cprAudioPlayer.stop()
                            app.audioGuide.stopActivePlayback()
                            DialerLauncher.open112Dialer(this@RescueActivity)
                        },
                        controls = {
                            Action(if (paused) lang.words("Resume siren", "सायरन चलाएँ", "సైరన్ ప్రారంభించండి")
                                else lang.words("Silence siren", "सायरन रोकें", "సైరన్ ఆపండి")) {
                                app.beaconController.toggleSirenPaused()
                            }
                            Note(snap.smsStatusText)
                        },
                        guide = { BystanderGuide(app, lang) },
                        records = {
                            if (unlocked) {
                                var expanded by remember { mutableStateOf(false) }
                                Action(if (expanded) "Hide private record" else "View rider & rescue record") {
                                    expanded = !expanded && !DialerLauncher.isDeviceLocked(this@RescueActivity)
                                }
                                if (expanded) PrivateRecord(app, snap)
                            } else Note("Unlock to view private rider details or export a record.")
                        },
                        onExit = { confirm = true },
                    )
                    else -> LaunchedEffect(Unit) { finish() }
                }
                if (confirm && snap.state == RescueState.RESCUE) {
                    AlertDialog(
                        onDismissRequest = { confirm = false },
                        title = { Text(lang.words("End the alert?", "अलर्ट बंद करें?", "అలర్ట్ ముగించాలా?")) },
                        text = { Text(lang.words("This stops the siren and ride. Messages already queued cannot be recalled.",
                            "सायरन और यात्रा रुकेंगे। भेजे गए संदेश वापस नहीं लिए जा सकते।",
                            "సైరన్, ప్రయాణం ఆగుతాయి. పంపిన సందేశాలను వెనక్కి తీసుకోలేరు.")) },
                        confirmButton = { TextButton({ controller.closeIncident() }) {
                            Text(lang.words("End ride", "यात्रा समाप्त करें", "ముగించండి"))
                        } },
                        dismissButton = { TextButton({ confirm = false }) {
                            Text(lang.words("Keep helping", "मदद जारी रखें", "కొనసాగించండి"))
                        } },
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        stopVibration()
        super.onDestroy()
    }

    private fun initVibrator() {
        vibrator = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Vibrator::class.java)
            }
        }.getOrNull()
    }

    private fun startCountdownVibration() {
        if (vibrating) return
        vibrating = true
        runCatching {
            val pattern = longArrayOf(0L, 600L, 400L)
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
    }

    private fun stopVibration() {
        if (!vibrating) return
        vibrating = false
        runCatching { vibrator?.cancel() }
    }

    private fun speakCountdownPrompt(app: SaakshiApp, lang: AppLanguage, secondsRemaining: Int) {
        val text = when (lang) {
            AppLanguage.HINDI -> "दुर्घटना का संदेह है। क्या आप ठीक हैं? $secondsRemaining सेकंड में मदद शुरू होगी।"
            AppLanguage.TELUGU -> "ప్రమాదం జరిగినట్లు ఉంది. మీరు క్షేమంగా ఉన్నారా? $secondsRemaining సెకన్లలో సహాయం ప్రారంభమవుతుంది."
            AppLanguage.ENGLISH -> "Possible crash. Are you okay? Tap I am okay within $secondsRemaining seconds."
        }
        app.audioGuide.speakRaw(text, lang, utteranceId = "countdown_$secondsRemaining")
    }
}

@Composable
private fun BystanderGuide(app: SaakshiApp, lang: AppLanguage) {
    DisposableEffect(app) {
        onDispose {
            app.stopSpeechAi()
            app.audioGuide.stopActivePlayback()
            app.cprAudioPlayer.stop()
        }
    }
    val script = app.scriptEngine
    var line by remember { mutableStateOf(script.currentLine()) }
    val status by app.voiceStatus.collectAsStateWithLifecycle()
    val suggested by app.voiceLine.collectAsStateWithLifecycle()
    val active by app.listening.collectAsStateWithLifecycle()
    val fallback by app.audioGuide.voiceFallbackNotice.collectAsStateWithLifecycle()
    val pacing by app.cprAudioPlayer.isRunning.collectAsStateWithLifecycle()
    fun play(step: ScriptLine) {
        app.beaconController.silence()
        app.stopSpeechAi()
        line = step
        app.audioGuide.playScriptLine(step, lang)
    }
    Panel {
        Kicker(lang.words("GUIDE • PROTOTYPE", "गाइड • प्रोटोटाइप", "గైడ్ • నమూనా"))
        Note(lang.words("Awaiting medical review. Follow 112 first.", "चिकित्सकीय समीक्षा बाकी है। 112 की सलाह पहले मानें।", "వైద్య సమీక్ష ఇంకా లేదు. ముందుగా 112 సూచనలు పాటించండి."))
        Text(line.textFor(lang), color = SaakshiWhite, style = MaterialTheme.typography.titleLarge)
        if (pacing) {
            val beat by app.cprAudioPlayer.beatCount.collectAsStateWithLifecycle()
            Action("110 BPM · $beat · " + lang.words("Stop", "रोकें", "ఆపండి"), primary = true) { app.cprAudioPlayer.stop() }
        } else {
            if (line.kind == ScriptLineKind.QUESTION) {
                Action(Observation.YES.label(lang)) { play(script.answerYes()) }
                Action(Observation.NO.label(lang)) { play(script.answerNo()) }
                Action(Observation.UNKNOWN.label(lang)) { script.jumpTo("breathing_unsure")?.let { play(it) } }
            } else {
                if (line.kind == ScriptLineKind.CPR) {
                    Action(lang.words("CPR rhythm · Start beat", "CPR की ताल शुरू करें", "CPR బీట్ ప్రారంభించండి")) {
                        app.stopSpeechAi()
                        app.beaconController.silence()
                        app.audioGuide.stopActivePlayback()
                        app.cprAudioPlayer.start { app.guideLanguage.value }
                    }
                }
                Action(lang.words("Next step", "अगला कदम", "తదుపరి దశ")) { play(script.next()) }
            }
            Action(lang.words("Read aloud", "सुनें", "చదివి వినిపించండి")) { play(line) }
            fallback?.let { Note(it) }
            Action(if (active) lang.words("Stop listening", "सुनना बंद करें", "వినడం ఆపండి")
                else lang.words("Ask offline · Microphone", "ऑफ़लाइन पूछें · माइक", "ఆఫ్‌లైన్‌లో అడగండి · మైక్")) {
                if (active) app.stopSpeechAi() else app.askGuide()
            }
            if (status.isNotBlank()) Note(status)
            suggested?.let { script.lineById(it) }?.let { response ->
                Text(response.textFor(lang), color = SaakshiSuccessGreen)
                Action(lang.words("Hear response", "उत्तर सुनें", "సమాధానం వినండి")) {
                    script.jumpTo(response.id)?.let { play(it) }
                }
            }
        }
    }
}

@Composable
private fun PrivateRecord(app: SaakshiApp, snap: RescueSnapshot) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val profile = app.latestProfile
    val controller = app.rescueController
    val bundle = remember(snap.proofHeadHash) { controller.exportProofBundle() }
    var helper by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var showProof by remember { mutableStateOf(false) }
    Panel {
        Kicker("SELF-REPORTED • VERIFY WITH RIDER")
        Text(profile.name, color = SaakshiWhite, style = MaterialTheme.typography.titleLarge)
        Note("Blood group · ${profile.bloodGroup.label}\nAllergies · ${profile.allergies.ifBlank { "Unknown" }}")
        Note("Personal record only. Sharing can disclose sensitive information. Police and hospital verification are separate.")
        if (snap.helperName.isBlank()) {
            OutlinedTextField(helper, { helper = it.take(40) }, Modifier.fillMaxWidth(),
                label = { Text("Helper name (optional)") }, singleLine = true)
            Action("Record that I’m helping") { controller.recordHelperJoined(helper) }
        } else Note("Helper recorded · ${snap.helperName}")
        when {
            snap.hospitalArrival != null -> Note("Phone near ${snap.hospitalArrival.hospital.name}. Admission unconfirmed.")
            snap.subState == RescueSubState.TRANSPORT -> Note("Tracking phone proximity during transport.")
            else -> Action("Record start of transport") { controller.startTransport() }
        }
        snap.nearestHospital?.let {
            Note("Nearby listing · ${it.hospital.name} (${it.distanceMeters.toInt()} m). Hyderabad map only. Capabilities unverified. © OpenStreetMap contributors.")
        }
        Note("${bundle.records.size} events · " + if (bundle.records.any { it.signature.isBlank() }) "Incomplete signatures" else "Device-signed record")
        Action("Show verification QR") { showProof = !showProof }
        if (showProof) {
            key(bundle) {
                var complete by remember { mutableStateOf(false) }
                val qr by produceState<android.graphics.Bitmap?>(null) {
                    value = withContext(Dispatchers.Default) {
                        ProofBundleCodec.compressForQr(bundle).takeIf { it.length <= ProofBundleCodec.SINGLE_QR_MAX_CHARS }
                            ?.let { TraumaQr.encodeBitmap(it, 800) }
                    }
                    complete = true
                }
                val image = qr
                when {
                    !complete -> Note("Checking QR…")
                    image == null -> Note("Cannot verify this QR. Share the record file instead.")
                    else -> Image(image.asImageBitmap(), "Verification QR", Modifier.fillMaxWidth().aspectRatio(1f))
                }
            }
        }
        Action("Share incident record") {
            if (!DialerLauncher.isDeviceLocked(context) && !app.proofStore.shareBundleFile(bundle)) error = "Cannot share this record."
        }
        Action("Share supporting PDF") {
            if (!DialerLauncher.isDeviceLocked(context)) {
                val pdf = RahVeerForm.generatePdf(context, profile, bundle, snap.severityReport, snap.hospitalArrival, snap.helperName)
                if (pdf == null || !RahVeerForm.sharePdf(context, pdf)) error = "Cannot share this PDF."
            }
        }
        if (error.isNotBlank()) Note(error)
    }
}
