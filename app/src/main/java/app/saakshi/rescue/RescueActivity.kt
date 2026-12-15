package app.saakshi.rescue

import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.saakshi.SaakshiApp
import app.saakshi.core.AppLanguage
import app.saakshi.core.RescueState
import app.saakshi.service.NotificationHelper
import app.saakshi.service.RescueSnapshot
import app.saakshi.ui.theme.SaakshiBlack
import app.saakshi.ui.theme.SaakshiRed
import app.saakshi.ui.theme.SaakshiSurface
import app.saakshi.ui.theme.SaakshiTheme
import app.saakshi.ui.theme.SaakshiWhite
import app.saakshi.ui.theme.SaakshiYellow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.Locale

/**
 * Lock-screen takeover Activity for COUNTDOWN and RESCUE.
 * Does not dismiss keyguard or expose any other part of the phone.
 */
class RescueActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    private var vibrator: Vibrator? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var preferredLang: AppLanguage = AppLanguage.ENGLISH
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
        preferredLang = runCatching {
            runBlocking { app.settingsRepository.settings.first().profile.preferredLanguage }
        }.getOrDefault(AppLanguage.ENGLISH)

        initVibrator()
        tts = runCatching { TextToSpeech(this, this) }.getOrNull()

        setContent {
            SaakshiTheme {
                val snapshot by app.rescueController.snapshot.collectAsStateWithLifecycle()
                val isRedPhase by app.beaconController.isRedPhase.collectAsStateWithLifecycle()
                val isSirenPaused by app.beaconController.isSirenPaused.collectAsStateWithLifecycle()

                // Keep user locked inside rescue screen during countdown/rescue.
                BackHandler(enabled = true) {}

                LaunchedEffect(snapshot.state, snapshot.countdownSecondsRemaining) {
                    when (snapshot.state) {
                        RescueState.COUNTDOWN -> {
                            startCountdownVibration()
                            val sec = snapshot.countdownSecondsRemaining
                            if (sec > 0 && sec % 5 == 0 && sec != lastSpokenSecond) {
                                lastSpokenSecond = sec
                                speakCountdownPrompt(sec)
                            }
                        }
                        RescueState.RESCUE -> {
                            stopVibration()
                            NotificationHelper.cancelCountdownNotification(this@RescueActivity)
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
                    RescueState.RESCUE -> RescueBeaconScreen(
                        snapshot = snapshot,
                        isRedPhase = isRedPhase,
                        isSirenPaused = isSirenPaused,
                        onTogglePauseSiren = { app.beaconController.toggleSirenPaused() },
                        onCancel = { app.rescueController.cancelRescue("rider_cancelled_in_rescue") },
                    )
                    else -> Unit
                }
            }
        }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        ttsReady = true
        val locale = when (preferredLang) {
            AppLanguage.ENGLISH -> Locale.ENGLISH
            AppLanguage.HINDI -> Locale.forLanguageTag("hi-IN")
            AppLanguage.TELUGU -> Locale.forLanguageTag("te-IN")
        }
        val engine = tts ?: return
        val availability = engine.isLanguageAvailable(locale)
        if (availability >= TextToSpeech.LANG_AVAILABLE) {
            engine.language = locale
        } else {
            engine.language = Locale.ENGLISH
        }
    }

    override fun onDestroy() {
        stopVibration()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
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

    private var vibrating = false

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

    private fun speakCountdownPrompt(secondsRemaining: Int) {
        if (!ttsReady) return
        val text = when (preferredLang) {
            AppLanguage.HINDI -> "दुर्घटना का संदेह है। क्या आप ठीक हैं? $secondsRemaining सेकंड में मदद शुरू होगी।"
            AppLanguage.TELUGU -> "ప్రమాదం జరిగినట్లు ఉంది. మీరు క్షేమంగా ఉన్నారా? $secondsRemaining సెకన్లలో సహాయం ప్రారంభమవుతుంది."
            AppLanguage.ENGLISH -> "Crash detected. Are you okay? Tap I am okay within $secondsRemaining seconds."
        }
        runCatching {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "countdown_$secondsRemaining")
        }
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
private fun RescueBeaconScreen(
    snapshot: RescueSnapshot,
    isRedPhase: Boolean,
    isSirenPaused: Boolean,
    onTogglePauseSiren: () -> Unit,
    onCancel: () -> Unit,
) {
    val strobeColor = if (isRedPhase) SaakshiRed else SaakshiWhite

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(strobeColor)
            .systemBarsPadding()
            .padding(16.dp),
    ) {
        // High-contrast (>= 7:1) dark control card over the 2 Hz strobe perimeter.
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            shape = RoundedCornerShape(20.dp),
            color = SaakshiBlack,
            border = BorderStroke(4.dp, SaakshiYellow),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "EMERGENCY RESCUE",
                    fontSize = 34.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Black,
                    color = SaakshiYellow,
                    textAlign = TextAlign.Center,
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = if (isSirenPaused) "SIREN PAUSED" else "BEACON & SIREN ACTIVE",
                        fontSize = 32.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SaakshiWhite,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Torch & screen strobing at 2 Hz.\nState: ${snapshot.subState.name}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SaakshiWhite,
                        textAlign = TextAlign.Center,
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Button(
                        onClick = onTogglePauseSiren,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SaakshiYellow,
                            contentColor = SaakshiBlack,
                        ),
                    ) {
                        Text(
                            text = if (isSirenPaused) "RESUME SIREN" else "PAUSE SIREN",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }

                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(2.dp, SaakshiWhite),
                    ) {
                        Text(
                            text = "I'M OKAY (STOP)",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = SaakshiWhite,
                        )
                    }
                }
            }
        }
    }
}
