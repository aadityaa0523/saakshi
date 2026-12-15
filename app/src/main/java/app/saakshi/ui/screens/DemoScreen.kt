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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.saakshi.service.RescueSnapshot
import app.saakshi.ui.theme.SaakshiBlack
import app.saakshi.ui.theme.SaakshiBorder
import app.saakshi.ui.theme.SaakshiMutedText
import app.saakshi.ui.theme.SaakshiSurface
import app.saakshi.ui.theme.SaakshiWhite
import app.saakshi.ui.theme.SaakshiYellow

/**
 * M0 Demo entry placeholder. M1 adds trace replay & recording; M6 adds proof log viewer; M9 adds full end-to-end demo.
 */
@Composable
fun DemoScreen(
    rescueSnapshot: RescueSnapshot,
    onBack: () -> Unit,
) {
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
            text = "DEMO & LOGS",
            style = MaterialTheme.typography.headlineLarge,
            color = SaakshiYellow,
        )
        Text(
            text = "Crash trace replay and sensor recording arrive in M1. Full end-to-end rescue replay arrives in M9.",
            style = MaterialTheme.typography.bodyLarge,
            color = SaakshiMutedText,
        )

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
                    text = "STATE TRANSITION LOG (${rescueSnapshot.logEntries.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = SaakshiYellow,
                )
                if (rescueSnapshot.logEntries.isEmpty()) {
                    Text(
                        text = "No transitions logged yet. Toggle Start Ride on Home to record transitions.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SaakshiMutedText,
                    )
                } else {
                    rescueSnapshot.logEntries.reversed().forEach { record ->
                        Text(
                            text = "#${record.seq} ${record.payload["from"]} -> ${record.payload["to"]} (${record.payload["reason"]})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SaakshiWhite,
                        )
                    }
                }
            }
        }

        Button(
            onClick = onBack,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SaakshiYellow,
                contentColor = SaakshiBlack,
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
