package app.saakshi.rescue

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.saakshi.SaakshiApp
import app.saakshi.core.AppLanguage
import app.saakshi.core.ProofBundleCodec
import app.saakshi.core.ProofChain
import app.saakshi.core.RescueState
import app.saakshi.core.RescueSubState
import app.saakshi.core.RiderProfile
import app.saakshi.core.ScriptLine
import app.saakshi.core.ScriptLineKind
import app.saakshi.core.SummaryBuilder
import app.saakshi.handoff.DialerLauncher
import app.saakshi.handoff.TraumaQr
import app.saakshi.proof.ProofStore
import app.saakshi.proof.RahVeerForm
import app.saakshi.service.NotificationHelper
import app.saakshi.service.RescueSnapshot
import app.saakshi.ui.theme.SaakshiBlack
import app.saakshi.ui.theme.SaakshiBorder
import app.saakshi.ui.theme.SaakshiRed
import app.saakshi.ui.theme.SaakshiSuccessGreen
import app.saakshi.ui.theme.SaakshiSurface
import app.saakshi.ui.theme.SaakshiTheme
import app.saakshi.ui.theme.SaakshiWhite
import app.saakshi.ui.theme.SaakshiYellow
import java.io.File
import java.util.Locale

/**
 * Lock-screen takeover Activity for COUNTDOWN and RESCUE.
 * Does not dismiss keyguard or expose any other part of the phone.
 */
class RescueActivity : ComponentActivity() {

    private var vibrator: Vibrator? = null
    private var vibrating = false
    private var lastSpokenSecond = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply {
            screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        }
        enableEdgeToEdge()

        val app = application as SaakshiApp
        initVibrator()

        setContent {
            SaakshiTheme {
                val snapshot by app.rescueController.snapshot.collectAsStateWithLifecycle()
                val isRedPhase by app.beaconController.isRedPhase.collectAsStateWithLifecycle()
                val isSirenPaused by app.beaconController.isSirenPaused.collectAsStateWithLifecycle()
                val guideLang by app.guideLanguage.collectAsStateWithLifecycle()
                val fallbackNotice by app.audioGuide.voiceFallbackNotice.collectAsStateWithLifecycle()
                val cprRunning by app.cprAudioPlayer.isRunning.collectAsStateWithLifecycle()
                val cprBeat by app.cprAudioPlayer.beatCount.collectAsStateWithLifecycle()
                val cprCycle by app.cprAudioPlayer.cycleNumber.collectAsStateWithLifecycle()
                val cprBreaths by app.cprAudioPlayer.includeRescueBreaths.collectAsStateWithLifecycle()

                var currentLine by remember { mutableStateOf(app.scriptEngine.currentLine()) }
                var activeTab by remember { mutableStateOf("GUIDE") }

                BackHandler(enabled = true) {}

                LaunchedEffect(snapshot.state, snapshot.countdownSecondsRemaining) {
                    when (snapshot.state) {
                        RescueState.COUNTDOWN -> {
                            startCountdownVibration()
                            val sec = snapshot.countdownSecondsRemaining
                            if (sec > 0 && sec % 5 == 0 && sec != lastSpokenSecond) {
                                lastSpokenSecond = sec
                                speakCountdownPrompt(app, guideLang, sec)
                            }
                        }
                        RescueState.RESCUE -> {
                            stopVibration()
                            NotificationHelper.cancelCountdownNotification(this@RescueActivity)
                            currentLine = app.scriptEngine.currentLine()
                        }
                        else -> {
                            stopVibration()
                            NotificationHelper.cancelCountdownNotification(this@RescueActivity)
                            finish()
                        }
                    }
                }

                when (snapshot.state) {
                    RescueState.COUNTDOWN -> CountdownScreen(
                        snapshot = snapshot,
                        onCancel = {
                            stopVibration()
                            NotificationHelper.cancelCountdownNotification(this@RescueActivity)
                            app.rescueController.cancelRescue()
                        },
                    )
                    RescueState.RESCUE -> {
                        fun speakLine(line: ScriptLine, lang: AppLanguage = guideLang) {
                            currentLine = line
                            app.audioGuide.playScriptLine(line, lang)
                        }

                        RescueGuideScreen(
                            snapshot = snapshot,
                            profile = app.latestProfile,
                            activeTab = activeTab,
                            onSelectTab = { tab ->
                                activeTab = tab
                                if (tab == "HANDOFF") {
                                    app.rescueController.setRescueSubState(
                                        RescueSubState.HANDOFF,
                                        "opened_trauma_handoff",
                                    )
                                } else if (tab == "GUIDE" && !cprRunning) {
                                    app.rescueController.setRescueSubState(
                                        RescueSubState.GUIDE,
                                        "opened_bystander_guide",
                                    )
                                }
                            },
                            isRedPhase = isRedPhase,
                            isSirenPaused = isSirenPaused,
                            language = guideLang,
                            currentLine = currentLine,
                            disclaimer = app.scriptEngine.disclaimer,
                            voiceFallbackNotice = fallbackNotice,
                            cprRunning = cprRunning,
                            cprBeat = cprBeat,
                            cprCycle = cprCycle,
                            includeBreaths = cprBreaths,
                            onSelectLanguage = { lang ->
                                app.setGuideLanguage(lang)
                                if (!cprRunning && activeTab == "GUIDE") {
                                    app.audioGuide.playScriptLine(currentLine, lang)
                                }
                            },
                            onTogglePauseSiren = { app.beaconController.toggleSirenPaused() },
                            onRepeat = { speakLine(currentLine) },
                            onNext = {
                                val next = app.scriptEngine.next()
                                speakLine(next)
                            },
                            onYes = {
                                val next = app.scriptEngine.answerYes()
                                speakLine(next)
                            },
                            onNo = {
                                val next = app.scriptEngine.answerNo()
                                speakLine(next)
                                if (next.kind == ScriptLineKind.CPR) {
                                    app.rescueController.setRescueSubState(
                                        RescueSubState.CPR,
                                        "bystander_reported_not_breathing",
                                    )
                                    app.cprAudioPlayer.start { app.guideLanguage.value }
                                }
                            },
                            onStartCpr = {
                                activeTab = "GUIDE"
                                app.rescueController.setRescueSubState(RescueSubState.CPR, "manual_cpr_start")
                                app.cprAudioPlayer.start { app.guideLanguage.value }
                            },
                            onStopCpr = {
                                app.cprAudioPlayer.stop()
                                app.rescueController.setRescueSubState(RescueSubState.GUIDE, "cpr_paused_to_guide")
                            },
                            onToggleBreaths = { app.cprAudioPlayer.setIncludeRescueBreaths(it) },
                            onCall112 = { DialerLauncher.open112Dialer(this@RescueActivity) },
                            onPlaySummary = {
                                app.beaconController.pauseSirenTemporarily(18_000L)
                                val elapsedMins = if (snapshot.crashTimestampMs > 0L) {
                                    ((System.currentTimeMillis() - snapshot.crashTimestampMs) / 60_000L).coerceAtLeast(0L)
                                } else 0L
                                val summary = SummaryBuilder.buildSpokenSummary(
                                    language = guideLang,
                                    profile = app.latestProfile,
                                    lat = snapshot.crashLat ?: snapshot.currentLat,
                                    lon = snapshot.crashLon ?: snapshot.currentLon,
                                    placeLabel = null,
                                    minutesSinceCrash = elapsedMins,
                                    severity = snapshot.severityReport,
                                    aiSceneDescription = snapshot.aiSceneDescription,
                                )
                                app.audioGuide.speakRaw(
                                    text = summary,
                                    language = guideLang,
                                    maxMediaVolume = true,
                                    utteranceId = "trauma_summary",
                                )
                            },
                            onSmsFamily = { app.dispatchEmergencySmsOnce(forceManual = true) },
                            proofStore = app.proofStore,
                            exportProofBundle = { app.rescueController.exportProofBundle() },
                            onHelperJoined = { name, photoHash ->
                                app.rescueController.recordHelperJoined(name, photoHash)
                            },
                            onScenePhotoBytes = { jpegBytes ->
                                app.describeScenePhotoAsync(jpegBytes)
                            },
                            onStartTransport = { app.rescueController.startTransport() },
                            onSimulateArrival = { app.rescueController.simulateHospitalArrival() },
                            onCloseIncident = { app.rescueController.closeIncident() },
                            onCancel = { app.rescueController.cancelRescue("rider_cancelled_in_rescue") },
                        )
                    }
                    else -> Unit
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
            AppLanguage.ENGLISH -> "Crash detected. Are you okay? Tap I am okay within $secondsRemaining seconds."
        }
        app.audioGuide.speakRaw(text, lang, utteranceId = "countdown_$secondsRemaining")
    }
}

@Composable
private fun CountdownScreen(
    snapshot: RescueSnapshot,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SaakshiBlack)
            .systemBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = SaakshiSurface,
            border = BorderStroke(3.dp, SaakshiRed),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "CRASH DETECTED",
                style = MaterialTheme.typography.headlineMedium,
                color = SaakshiYellow,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(14.dp),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "ARE YOU OKAY?",
                fontSize = 42.sp,
                lineHeight = 48.sp,
                fontWeight = FontWeight.Black,
                color = SaakshiWhite,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "${snapshot.countdownSecondsRemaining}s",
                fontSize = 76.sp,
                lineHeight = 82.sp,
                fontWeight = FontWeight.Black,
                color = SaakshiYellow,
            )
            Text(
                text = "Beacon, siren, family SMS, and bystander guide start automatically when timer hits 0.",
                style = MaterialTheme.typography.bodyLarge,
                color = SaakshiWhite,
                textAlign = TextAlign.Center,
            )
        }

        Button(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp),
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SaakshiYellow,
                contentColor = SaakshiBlack,
            ),
        ) {
            Text(
                text = "I'M OKAY",
                fontSize = 36.sp,
                fontWeight = FontWeight.Black,
            )
        }
    }
}

@Composable
private fun RescueGuideScreen(
    snapshot: RescueSnapshot,
    profile: RiderProfile,
    activeTab: String,
    onSelectTab: (String) -> Unit,
    isRedPhase: Boolean,
    isSirenPaused: Boolean,
    language: AppLanguage,
    currentLine: ScriptLine,
    disclaimer: String,
    voiceFallbackNotice: String?,
    cprRunning: Boolean,
    cprBeat: Int,
    cprCycle: Int,
    includeBreaths: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onTogglePauseSiren: () -> Unit,
    onRepeat: () -> Unit,
    onNext: () -> Unit,
    onYes: () -> Unit,
    onNo: () -> Unit,
    onStartCpr: () -> Unit,
    onStopCpr: () -> Unit,
    onToggleBreaths: (Boolean) -> Unit,
    onCall112: () -> Unit,
    onPlaySummary: () -> Unit,
    onSmsFamily: () -> Unit,
    proofStore: ProofStore,
    exportProofBundle: () -> app.saakshi.core.ProofBundle,
    onHelperJoined: (String, String?) -> Unit,
    onScenePhotoBytes: (ByteArray) -> Unit,
    onStartTransport: () -> Unit,
    onSimulateArrival: () -> Unit,
    onCloseIncident: () -> Unit,
    onCancel: () -> Unit,
) {
    val strobeColor = if (isRedPhase) SaakshiRed else SaakshiWhite

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(strobeColor)
            .systemBarsPadding()
            .padding(10.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(20.dp),
            color = SaakshiBlack,
            border = BorderStroke(4.dp, SaakshiYellow),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Top language switch + siren pause button
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = lang == language,
                                    onClick = { onSelectLanguage(lang) },
                                    label = {
                                        Text(
                                            text = lang.shortLabel,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SaakshiYellow,
                                        selectedLabelColor = SaakshiBlack,
                                        containerColor = SaakshiSurface,
                                        labelColor = SaakshiWhite,
                                    ),
                                )
                            }
                        }

                        Button(
                            onClick = onTogglePauseSiren,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSirenPaused) SaakshiSuccessGreen else SaakshiYellow,
                                contentColor = SaakshiBlack,
                            ),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = if (isSirenPaused) "SIREN ON" else "PAUSE SIREN",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }

                    Text(
                        text = disclaimer,
                        fontSize = 16.sp,
                        color = SaakshiYellow,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("GUIDE" to "FIRST AID", "HANDOFF" to "112 & QR", "PROOF" to "PROOF").forEach { (tabId, label) ->
                            val selected = activeTab == tabId
                            Button(
                                onClick = { onSelectTab(tabId) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) SaakshiYellow else SaakshiSurface,
                                    contentColor = if (selected) SaakshiBlack else SaakshiWhite,
                                ),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(label, fontSize = 18.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }

                if (activeTab == "HANDOFF") {
                    TraumaHandoffPanel(
                        snapshot = snapshot,
                        profile = profile,
                        language = language,
                        onCall112 = onCall112,
                        onPlaySummary = onPlaySummary,
                        onSmsFamily = onSmsFamily,
                    )
                } else if (activeTab == "PROOF") {
                    ProofOfRescuePanel(
                        snapshot = snapshot,
                        profile = profile,
                        proofStore = proofStore,
                        exportProofBundle = exportProofBundle,
                        onHelperJoined = onHelperJoined,
                        onScenePhotoBytes = onScenePhotoBytes,
                        onStartTransport = onStartTransport,
                        onSimulateArrival = onSimulateArrival,
                        onCloseIncident = onCloseIncident,
                    )
                } else if (cprRunning || snapshot.subState == RescueSubState.CPR) {
                    CprPacerPanel(
                        beatCount = cprBeat,
                        cycleNumber = cprCycle,
                        includeBreaths = includeBreaths,
                        onToggleBreaths = onToggleBreaths,
                        onBackToGuide = onStopCpr,
                    )
                } else {
                    // 36sp single instruction card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = currentLine.textFor(language),
                            fontSize = 36.sp,
                            lineHeight = 44.sp,
                            fontWeight = FontWeight.Bold,
                            color = SaakshiWhite,
                        )

                        if (voiceFallbackNotice != null) {
                            Text(
                                text = voiceFallbackNotice,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SaakshiYellow,
                            )
                        }

                        if (currentLine.kind == ScriptLineKind.QUESTION) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Button(
                                    onClick = onYes,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(84.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SaakshiSuccessGreen,
                                        contentColor = SaakshiBlack,
                                    ),
                                ) {
                                    Text("YES", fontSize = 32.sp, fontWeight = FontWeight.Black)
                                }
                                Button(
                                    onClick = onNo,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(84.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SaakshiYellow,
                                        contentColor = SaakshiBlack,
                                    ),
                                ) {
                                    Text("NO", fontSize = 32.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        } else {
                            Button(
                                onClick = onNext,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(84.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SaakshiYellow,
                                    contentColor = SaakshiBlack,
                                ),
                            ) {
                                Text("NEXT", fontSize = 32.sp, fontWeight = FontWeight.Black)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedButton(
                                onClick = onRepeat,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(60.dp),
                                border = BorderStroke(2.dp, SaakshiWhite),
                            ) {
                                Text("REPEAT", fontSize = 20.sp, color = SaakshiWhite)
                            }
                            OutlinedButton(
                                onClick = onStartCpr,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(60.dp),
                                border = BorderStroke(2.dp, SaakshiYellow),
                            ) {
                                Text("CPR PACER", fontSize = 20.sp, color = SaakshiYellow)
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(2.dp, SaakshiWhite),
                ) {
                    Text(
                        text = "I'M OKAY (STOP RESCUE)",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = SaakshiWhite,
                    )
                }
            }
        }
    }
}

@Composable
private fun CprPacerPanel(
    beatCount: Int,
    cycleNumber: Int,
    includeBreaths: Boolean,
    onToggleBreaths: (Boolean) -> Unit,
    onBackToGuide: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "110 BPM • HANDS-ONLY CPR",
            fontSize = 28.sp,
            fontWeight = FontWeight.Black,
            color = SaakshiYellow,
            textAlign = TextAlign.Center,
        )
        Text(
            text = if (beatCount > 0) "$beatCount / 30" else "READY",
            fontSize = 72.sp,
            lineHeight = 76.sp,
            fontWeight = FontWeight.Black,
            color = SaakshiWhite,
        )
        Text(
            text = "Cycle $cycleNumber • Push hard & fast in center of chest.",
            style = MaterialTheme.typography.bodyLarge,
            color = SaakshiWhite,
            textAlign = TextAlign.Center,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Include 2 rescue breaths at 30",
                style = MaterialTheme.typography.bodyMedium,
                color = SaakshiWhite,
            )
            Switch(checked = includeBreaths, onCheckedChange = onToggleBreaths)
        }
        Button(
            onClick = onBackToGuide,
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SaakshiYellow,
                contentColor = SaakshiBlack,
            ),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text("BACK TO GUIDE", fontSize = 26.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun TraumaHandoffPanel(
    snapshot: RescueSnapshot,
    profile: RiderProfile,
    language: AppLanguage,
    onCall112: () -> Unit,
    onPlaySummary: () -> Unit,
    onSmsFamily: () -> Unit,
) {
    val context = LocalContext.current
    val isLocked = remember { DialerLauncher.isDeviceLocked(context) }
    val lat = snapshot.crashLat ?: snapshot.currentLat
    val lon = snapshot.crashLon ?: snapshot.currentLon
    val elapsedMins = if (snapshot.crashTimestampMs > 0L) {
        ((System.currentTimeMillis() - snapshot.crashTimestampMs) / 60_000L).coerceAtLeast(0L)
    } else 0L

        val summaryText = remember(snapshot, profile, language) {
        SummaryBuilder.buildSpokenSummary(
            language = language,
            profile = profile,
            lat = lat,
            lon = lon,
            placeLabel = null,
            minutesSinceCrash = elapsedMins,
            severity = snapshot.severityReport,
            aiSceneDescription = snapshot.aiSceneDescription,
        )
    }

    val qrPayload = remember(snapshot.proofHeadHash, profile, lat, lon) {
        SummaryBuilder.buildTraumaQrJson(
            profile = profile,
            crashTimestampMs = snapshot.crashTimestampMs,
            lat = lat,
            lon = lon,
            severity = snapshot.severityReport,
            proofHeadHash = snapshot.proofHeadHash,
        )
    }
    val qrBitmap = remember(qrPayload) { TraumaQr.encodeBitmap(qrPayload, 440) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Button(
            onClick = onCall112,
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SaakshiRed,
                contentColor = SaakshiWhite,
            ),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text("CALL 112 (PRE-DIALLED)", fontSize = 26.sp, fontWeight = FontWeight.Black)
        }

        if (isLocked) {
            Text(
                text = "Phone is locked: if dialer asks for PIN, tap Emergency on lock screen and dial 112.",
                style = MaterialTheme.typography.bodyMedium,
                color = SaakshiYellow,
            )
        }

        Button(
            onClick = onPlaySummary,
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SaakshiYellow,
                contentColor = SaakshiBlack,
            ),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text("PLAY SUMMARY (MAX SPEAKER)", fontSize = 22.sp, fontWeight = FontWeight.Black)
        }

        Text(
            text = summaryText,
            style = MaterialTheme.typography.bodyMedium,
            color = SaakshiWhite,
        )

        OutlinedButton(
            onClick = onSmsFamily,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            border = BorderStroke(2.dp, SaakshiYellow),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("SMS FAMILY", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = SaakshiYellow)
        }
        Text(
            text = snapshot.smsStatusText,
            style = MaterialTheme.typography.bodyMedium,
            color = SaakshiSuccessGreen,
            textAlign = TextAlign.Center,
        )

        Text(
            text = "Show this at the hospital desk (PM-RAHAT cashless treatment)",
            style = MaterialTheme.typography.titleMedium,
            color = SaakshiYellow,
            textAlign = TextAlign.Center,
        )

        if (qrBitmap != null) {
            Surface(
                color = SaakshiWhite,
                shape = RoundedCornerShape(12.dp),
            ) {
                Image(
                    bitmap = qrBitmap.asImageBitmap(),
                    contentDescription = "Trauma QR code for hospital desk",
                    modifier = Modifier
                        .padding(12.dp)
                        .size(220.dp),
                )
            }
        }
    }
}

@Composable
private fun ProofOfRescuePanel(
    snapshot: RescueSnapshot,
    profile: RiderProfile,
    proofStore: ProofStore,
    exportProofBundle: () -> app.saakshi.core.ProofBundle,
    onHelperJoined: (String, String?) -> Unit,
    onScenePhotoBytes: (ByteArray) -> Unit,
    onStartTransport: () -> Unit,
    onSimulateArrival: () -> Unit,
    onCloseIncident: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var helperNameInput by remember { mutableStateOf(snapshot.helperName) }
    var showPhotoCapture by remember { mutableStateOf(false) }
    var photoStatus by remember { mutableStateOf<String?>(null) }
    var pdfStatus by remember { mutableStateOf<String?>(null) }
    val hasCamera = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.CAMERA,
    ) == PackageManager.PERMISSION_GRANTED

    val bundle = remember(snapshot.logEntries.size, snapshot.proofHeadHash) { exportProofBundle() }
    val compressedQr = remember(bundle) { ProofBundleCodec.compressForQr(bundle) }
    val qrString = if (compressedQr.length <= ProofBundleCodec.SINGLE_QR_MAX_CHARS) {
        compressedQr
    } else {
        "HEAD:${snapshot.proofHeadHash}"
    }
    val proofQrBitmap = remember(qrString) { TraumaQr.encodeBitmap(qrString, 420) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "PROOF OF RESCUE (${bundle.records.size} SIGNED)",
            fontSize = 24.sp,
            fontWeight = FontWeight.Black,
            color = SaakshiYellow,
            textAlign = TextAlign.Center,
        )

        OutlinedTextField(
            value = helperNameInput,
            onValueChange = { helperNameInput = it },
            label = { Text("Helper name (for Rah-Veer record)", color = SaakshiYellow) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = SaakshiWhite),
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = SaakshiYellow,
                unfocusedBorderColor = SaakshiBorder,
                focusedContainerColor = SaakshiSurface,
                unfocusedContainerColor = SaakshiSurface,
            ),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = { onHelperJoined(helperNameInput, snapshot.helperPhotoHash) },
                modifier = Modifier
                    .weight(1f)
                    .height(62.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SaakshiYellow,
                    contentColor = SaakshiBlack,
                ),
            ) {
                Text("I'M HELPING", fontSize = 20.sp, fontWeight = FontWeight.Black)
            }

            if (hasCamera) {
                OutlinedButton(
                    onClick = { showPhotoCapture = !showPhotoCapture },
                    modifier = Modifier
                        .weight(1f)
                        .height(62.dp),
                    border = BorderStroke(2.dp, SaakshiYellow),
                ) {
                    Text(
                        text = if (showPhotoCapture) "HIDE CAM" else "SCENE PHOTO",
                        fontSize = 18.sp,
                        color = SaakshiYellow,
                    )
                }
            }
        }

        if (showPhotoCapture && hasCamera) {
            var captureHandle by remember { mutableStateOf<ImageCapture?>(null) }
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val providerFuture = ProcessCameraProvider.getInstance(ctx)
                    providerFuture.addListener(
                        {
                            runCatching {
                                val provider = providerFuture.get()
                                val preview = Preview.Builder().build().apply {
                                    surfaceProvider = previewView.surfaceProvider
                                }
                                val imgCapture = ImageCapture.Builder().build()
                                captureHandle = imgCapture
                                provider.unbindAll()
                                provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    imgCapture,
                                )
                            }
                        },
                        ContextCompat.getMainExecutor(ctx),
                    )
                    previewView
                },
            )
            Button(
                onClick = {
                    val imgCapture = captureHandle ?: return@Button
                    val dir = File(context.filesDir, "photos").apply { mkdirs() }
                    val file = File(dir, "scene_${System.currentTimeMillis()}.jpg")
                    val opts = ImageCapture.OutputFileOptions.Builder(file).build()
                    imgCapture.takePicture(
                        opts,
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                val bytes = file.readBytes()
                                val sha = ProofChain.sha256Hex(bytes)
                                onHelperJoined(helperNameInput, sha)
                                onScenePhotoBytes(bytes)
                                photoStatus = "Photo stored locally; SHA-256 ${sha.take(12)}.. added to chain."
                                showPhotoCapture = false
                            }

                            override fun onError(exception: ImageCaptureException) {
                                photoStatus = "Photo capture skipped (${exception.message})."
                            }
                        },
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SaakshiSuccessGreen,
                    contentColor = SaakshiBlack,
                ),
            ) {
                Text("SNAP & HASH SCENE PHOTO", fontSize = 18.sp, fontWeight = FontWeight.Black)
            }
        }

        if (photoStatus != null) {
            Text(photoStatus!!, style = MaterialTheme.typography.bodyMedium, color = SaakshiSuccessGreen)
        } else if (snapshot.helperPhotoHash != null) {
            Text(
                "Scene photo SHA-256: ${snapshot.helperPhotoHash.take(16)}..",
                style = MaterialTheme.typography.bodyMedium,
                color = SaakshiSuccessGreen,
            )
        }

        snapshot.nearestHospital?.let { nearest ->
            Text(
                text = String.format(
                    Locale.US,
                    "Nearest hospital: %s (%.0f m)",
                    nearest.hospital.name,
                    nearest.distanceMeters,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = SaakshiWhite,
                textAlign = TextAlign.Center,
            )
        }

        snapshot.hospitalArrival?.let { arrival ->
            Surface(
                color = SaakshiSurface,
                border = BorderStroke(2.dp, SaakshiSuccessGreen),
                shape = RoundedCornerShape(12.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                ) {
                    Text(
                        text = "ARRIVED: ${arrival.hospital.name} (${arrival.minutesSinceCrash} min)",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = SaakshiSuccessGreen,
                    )
                    if (arrival.withinGoldenHour) {
                        Text(
                            text = "Arrived within the golden hour",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            color = SaakshiYellow,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onStartTransport,
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SaakshiYellow,
                    contentColor = SaakshiBlack,
                ),
            ) {
                Text("TRANSPORT", fontSize = 18.sp, fontWeight = FontWeight.Black)
            }
            OutlinedButton(
                onClick = onSimulateArrival,
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp),
                border = BorderStroke(2.dp, SaakshiSuccessGreen),
            ) {
                Text("DEMO ARRIVE", fontSize = 17.sp, color = SaakshiSuccessGreen)
            }
        }

        if (proofQrBitmap != null) {
            Text(
                text = if (compressedQr.length <= ProofBundleCodec.SINGLE_QR_MAX_CHARS) {
                    "Proof QR (full signed chain + key)"
                } else {
                    "Chain too large for one QR — showing head hash QR (share JSON file below)"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = SaakshiYellow,
                textAlign = TextAlign.Center,
            )
            Surface(color = SaakshiWhite, shape = RoundedCornerShape(12.dp)) {
                Image(
                    bitmap = proofQrBitmap.asImageBitmap(),
                    contentDescription = "Signed Proof of Rescue QR",
                    modifier = Modifier
                        .padding(10.dp)
                        .size(210.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = {
                    val pdf = RahVeerForm.generatePdf(
                        context = context,
                        profile = profile,
                        bundle = bundle,
                        severity = snapshot.severityReport,
                        hospitalArrival = snapshot.hospitalArrival,
                        helperName = helperNameInput.ifBlank { snapshot.helperName },
                    )
                    if (pdf != null) {
                        pdfStatus = "Saved PDF: ${pdf.name}"
                        RahVeerForm.sharePdf(context, pdf)
                    } else {
                        pdfStatus = "Failed to generate PDF."
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SaakshiYellow,
                    contentColor = SaakshiBlack,
                ),
            ) {
                Text("RAH-VEER PDF", fontSize = 18.sp, fontWeight = FontWeight.Black)
            }

            OutlinedButton(
                onClick = { proofStore.shareBundleFile(bundle) },
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp),
                border = BorderStroke(2.dp, SaakshiYellow),
            ) {
                Text("SHARE PROOF", fontSize = 18.sp, color = SaakshiYellow)
            }
        }

        if (pdfStatus != null) {
            Text(pdfStatus!!, style = MaterialTheme.typography.bodyMedium, color = SaakshiSuccessGreen)
        }

        Button(
            onClick = onCloseIncident,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SaakshiSurface,
                contentColor = SaakshiWhite,
            ),
        ) {
            Text("CLOSE INCIDENT", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}
