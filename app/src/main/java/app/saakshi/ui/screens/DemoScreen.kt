package app.saakshi.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.saakshi.demo.TraceRecorder
import app.saakshi.demo.TraceReplay
import app.saakshi.service.RescueController
import app.saakshi.service.RescueSnapshot
import app.saakshi.ui.theme.SaakshiBlack
import app.saakshi.ui.theme.SaakshiBorder
import app.saakshi.ui.theme.SaakshiMutedText
import app.saakshi.ui.theme.SaakshiRed
import app.saakshi.ui.theme.SaakshiSuccessGreen
import app.saakshi.ui.theme.SaakshiSurface
import app.saakshi.ui.theme.SaakshiWhite
import app.saakshi.ui.theme.SaakshiYellow
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun DemoScreen(
    rescueSnapshot: RescueSnapshot,
    rescueController: RescueController,
    heavyModelsLoaded: Boolean,
    onOpenVerifier: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isReplaying by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(TraceRecorder.isRecording) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SaakshiBlack)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "DEMO & TRACE TOOLS",
            style = MaterialTheme.typography.headlineLarge,
            color = SaakshiYellow,
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = SaakshiSurface,
            border = BorderStroke(1.5.dp, SaakshiYellow),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "STATE: ${rescueSnapshot.state.name} (${rescueSnapshot.subState.name})",
                    style = MaterialTheme.typography.titleLarge,
                    color = SaakshiYellow,
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "Speed: %.1f km/h | Accel: %.2f g | Heavy models: %s",
                        rescueSnapshot.currentSpeedMps * 3.6,
                        rescueSnapshot.currentAccelG,
                        heavyModelsLoaded,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = SaakshiWhite,
                )
                rescueSnapshot.severityReport?.let { sev ->
                    Text(
                        text = String.format(
                            Locale.US,
                            "Peak: %.1f g | Est. fall: %.2f m | Still: %.0f s\nFlags: %s",
                            sev.peakG,
                            sev.estimatedFallHeightMeters,
                            sev.noMovementSeconds,
                            sev.flags.joinToString().ifBlank { "NONE" },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SaakshiSuccessGreen,
                    )
                }
            }
        }

        Button(
            onClick = {
                if (isReplaying) return@Button
                isReplaying = true
                statusBanner = "Running full end-to-end story demo..."
                scope.launch {
                    runCatching {
                        TraceReplay.runFullStoryDemo(context, rescueController)
                    }.onFailure { err ->
                        statusBanner = "Demo error: ${err.message}"
                    }
                    isReplaying = false
                }
            },
            enabled = !isReplaying,
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SaakshiYellow,
                contentColor = SaakshiBlack,
            ),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(
                text = if (isReplaying) "RUNNING FULL STORY..." else "RUN FULL STORY DEMO",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
            )
        }

        OutlinedButton(
            onClick = {
                if (isReplaying) return@OutlinedButton
                isReplaying = true
                statusBanner = "Replaying ${TraceReplay.DEFAULT_TRACE_ASSET}..."
                scope.launch {
                    val count = runCatching {
                        TraceReplay.replayAsset(context, rescueController)
                    }.getOrDefault(0)
                    statusBanner = "Replayed $count samples -> State: ${rescueController.snapshot.value.state}"
                    isReplaying = false
                }
            },
            enabled = !isReplaying,
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp),
            border = BorderStroke(2.dp, SaakshiYellow),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(
                text = "REPLAY CRASH ONLY",
                style = MaterialTheme.typography.titleMedium,
                color = SaakshiYellow,
            )
        }

        OutlinedButton(
            onClick = {
                if (isRecording) {
                    val saved = TraceRecorder.stop()
                    isRecording = false
                    statusBanner = if (saved != null) "Saved trace: ${saved.absolutePath}" else "Stopped recording."
                } else {
                    val file = TraceRecorder.start(context)
                    isRecording = file != null
                    statusBanner = if (file != null) {
                        "Recording live sensor trace to ${file.name} (start ride to capture)."
                    } else {
                        "Could not start trace recorder."
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp),
            border = BorderStroke(2.dp, if (isRecording) SaakshiRed else SaakshiBorder),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(
                text = if (isRecording) "STOP RECORDING TRACE" else "RECORD TRACE (CSV)",
                style = MaterialTheme.typography.titleMedium,
                color = SaakshiWhite,
            )
        }

        if (statusBanner != null) {
            Text(
                text = statusBanner!!,
                style = MaterialTheme.typography.bodyMedium,
                color = SaakshiYellow,
            )
        }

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
                    text = "DEBUG & SPEECH TELEMETRY (${rescueSnapshot.debugLogs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = SaakshiYellow,
                )
                if (rescueSnapshot.debugLogs.isEmpty()) {
                    Text(
                        text = "No AI/debug telemetry yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SaakshiMutedText,
                    )
                } else {
                    rescueSnapshot.debugLogs.reversed().take(12).forEach { msg ->
                        Text(
                            text = "• $msg",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SaakshiWhite,
                        )
                    }
                }
            }
        }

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
                    text = "PROOF / TRANSITION LOG (${rescueSnapshot.logEntries.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = SaakshiYellow,
                )
                if (rescueSnapshot.logEntries.isEmpty()) {
                    Text(
                        text = "No events yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SaakshiMutedText,
                    )
                } else {
                    rescueSnapshot.logEntries.reversed().take(20).forEach { record ->
                        val summary = if (record.payload.containsKey("from")) {
                            "#${record.seq} ${record.payload["from"]} -> ${record.payload["to"]} (${record.payload["reason"]})"
                        } else {
                            "#${record.seq} ${record.type.name} ${record.payload}"
                        }
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SaakshiWhite,
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onOpenVerifier,
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp),
            border = BorderStroke(2.dp, SaakshiSuccessGreen),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(
                text = "OPEN PROOF VERIFIER (QR + TAMPER DEMO)",
                style = MaterialTheme.typography.titleMedium,
                color = SaakshiSuccessGreen,
            )
        }

        Button(
            onClick = onBack,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SaakshiSurface,
                contentColor = SaakshiWhite,
            ),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(
                text = "BACK TO HOME",
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }
}
