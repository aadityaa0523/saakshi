package app.saakshi.ui.screens

import android.os.BatteryManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.saakshi.core.AppLanguage
import app.saakshi.core.SaakshiSettings
import app.saakshi.ui.theme.SaakshiBlack
import app.saakshi.ui.theme.SaakshiBorder
import app.saakshi.ui.theme.SaakshiMutedText
import app.saakshi.ui.theme.SaakshiRed
import app.saakshi.ui.theme.SaakshiSuccessGreen
import app.saakshi.ui.theme.SaakshiSurface
import app.saakshi.ui.theme.SaakshiWhite
import app.saakshi.ui.theme.SaakshiYellow
import app.saakshi.speech.ModelDownloader
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.rememberCoroutineScope

@Composable
fun SettingsScreen(
    settings: SaakshiSettings,
    heavyModelsLoaded: Boolean,
    rideStartBatteryPct: Int?,
    rideStartTimeMs: Long?,
    onThresholdChange: (Float) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onEditProfileAndContacts: () -> Unit,
    onDeleteAllData: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var sliderValue by remember(settings.impactThresholdG) {
        mutableFloatStateOf(settings.impactThresholdG)
    }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val currentBatteryPct = remember {
        runCatching {
            val bm = context.getSystemService(BatteryManager::class.java)
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        }.getOrNull()
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = SaakshiSurface,
            title = { Text("Delete all Saakshi data?", color = SaakshiWhite) },
            text = {
                Text(
                    "This removes your rider profile, emergency contacts, saved proof bundles, scene photos, and recorded traces from this device.",
                    color = SaakshiMutedText,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteAllData()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SaakshiRed,
                        contentColor = SaakshiWhite,
                    ),
                ) {
                    Text("DELETE ALL")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("CANCEL", color = SaakshiYellow)
                }
            },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SaakshiBlack)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            text = "SETTINGS",
            style = MaterialTheme.typography.headlineLarge,
            color = SaakshiYellow,
        )

        // Impact threshold
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = SaakshiSurface,
            border = BorderStroke(1.dp, SaakshiBorder),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = String.format(Locale.US, "Impact threshold: %.1f g", sliderValue),
                    style = MaterialTheme.typography.titleMedium,
                    color = SaakshiYellow,
                )
                Text(
                    text = "Default is 4.0 g. Lower values are more sensitive; higher values reduce false alarms.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SaakshiMutedText,
                )
                Slider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    onValueChangeFinished = { onThresholdChange(sliderValue) },
                    valueRange = 2.5f..8.0f,
                    steps = 10,
                    colors = SliderDefaults.colors(
                        thumbColor = SaakshiYellow,
                        activeTrackColor = SaakshiYellow,
                    ),
                )
            }
        }

        // Preferred language
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = SaakshiSurface,
            border = BorderStroke(1.dp, SaakshiBorder),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Preferred language",
                    style = MaterialTheme.typography.titleMedium,
                    color = SaakshiWhite,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = lang == settings.profile.preferredLanguage,
                            onClick = { onLanguageChange(lang) },
                            label = {
                                Text(
                                    text = lang.shortLabel,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SaakshiYellow,
                                selectedLabelColor = SaakshiBlack,
                                containerColor = SaakshiBlack,
                                labelColor = SaakshiWhite,
                            ),
                        )
                    }
                }
            }
        }

        // Riding battery & model isolation check
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = SaakshiSurface,
            border = BorderStroke(1.dp, SaakshiBorder),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "RIDING BATTERY & MODEL CHECK",
                    style = MaterialTheme.typography.titleMedium,
                    color = SaakshiYellow,
                )
                Text(
                    text = "Heavy AI/camera models loaded now: $heavyModelsLoaded",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (!heavyModelsLoaded) SaakshiSuccessGreen else SaakshiYellow,
                )
                val batterySummary = if (rideStartBatteryPct != null && currentBatteryPct != null && rideStartTimeMs != null) {
                    val mins = ((System.currentTimeMillis() - rideStartTimeMs) / 60_000L).coerceAtLeast(0L)
                    val delta = rideStartBatteryPct - currentBatteryPct
                    "Active ride: $mins min | Start: $rideStartBatteryPct% -> Now: $currentBatteryPct% (delta $delta%)"
                } else {
                    "Current battery: ${currentBatteryPct ?: "?"}% (start a ride to measure 1-hour drain)"
                }
                Text(
                    text = batterySummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SaakshiWhite,
                )
            }
        }

        SpeechModelCard()

        OutlinedButton(
            onClick = onEditProfileAndContacts,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            border = BorderStroke(2.dp, SaakshiYellow),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("EDIT PROFILE & CONTACTS", color = SaakshiYellow, fontWeight = FontWeight.Bold)
        }

        Button(
            onClick = { showDeleteDialog = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SaakshiRed,
                contentColor = SaakshiWhite,
            ),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("DELETE ALL DATA", fontWeight = FontWeight.Black)
        }

        OutlinedButton(
            onClick = onBack,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            border = BorderStroke(1.dp, SaakshiBorder),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("BACK", color = SaakshiWhite)
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}


/** One-time, hash-verified download of the offline speech models (VAD + Whisper-tiny). */
@Composable
private fun SpeechModelCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val modelsDir = remember { File(context.filesDir, "models") }
    var missingCount by remember { mutableStateOf(ModelDownloader.missing(modelsDir).size) }
    var doneBytes by remember { mutableLongStateOf(0L) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val totalMb = ModelDownloader.totalBytes / 1_000_000

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SaakshiSurface,
        border = BorderStroke(1.dp, SaakshiBorder),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("OFFLINE SPEECH AI", style = MaterialTheme.typography.titleMedium, color = SaakshiYellow)
            Text(
                text = if (missingCount == 0) {
                    "Installed. Voice detection, language ID and spoken questions work fully offline."
                } else {
                    "Download once (about $totalMb MB, Wi-Fi recommended). After that it works with no internet."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (missingCount == 0) SaakshiSuccessGreen else SaakshiWhite,
            )
            if (busy) {
                LinearProgressIndicator(
                    progress = { (doneBytes.toFloat() / ModelDownloader.totalBytes).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = SaakshiYellow,
                )
            }
            error?.let { Text(it, color = SaakshiRed, style = MaterialTheme.typography.bodyMedium) }
            if (missingCount > 0) {
                Button(
                    onClick = {
                        busy = true
                        error = null
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching { ModelDownloader.downloadAll(modelsDir) { doneBytes = it } }
                            }
                            busy = false
                            missingCount = ModelDownloader.missing(modelsDir).size
                            error = result.exceptionOrNull()?.let { "Download failed: ${it.message}. Try again." }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SaakshiYellow, contentColor = SaakshiBlack),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(if (busy) "DOWNLOADING..." else "DOWNLOAD SPEECH MODELS", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
