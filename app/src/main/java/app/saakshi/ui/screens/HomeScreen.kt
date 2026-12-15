package app.saakshi.ui.screens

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.saakshi.core.RescueState
import app.saakshi.core.SaakshiSettings
import app.saakshi.service.RescueSnapshot
import app.saakshi.ui.permissions.PermissionHelper
import app.saakshi.ui.theme.SaakshiBlack
import app.saakshi.ui.theme.SaakshiBorder
import app.saakshi.ui.theme.SaakshiMutedText
import app.saakshi.ui.theme.SaakshiRed
import app.saakshi.ui.theme.SaakshiSuccessGreen
import app.saakshi.ui.theme.SaakshiSurface
import app.saakshi.ui.theme.SaakshiWhite
import app.saakshi.ui.theme.SaakshiYellow

@Composable
fun HomeScreen(
    settings: SaakshiSettings,
    rescueSnapshot: RescueSnapshot,
    onToggleRide: (Boolean) -> Unit,
    onOpenDemo: () -> Unit,
    onOpenVerifier: () -> Unit,
    onOpenPermissions: () -> Unit,
    onEditProfile: () -> Unit,
) {
    val context = LocalContext.current
    val perms = PermissionHelper.inspect(context)
    val isRiding = rescueSnapshot.state == RescueState.RIDING

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SaakshiBlack)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "SAAKSHI",
                style = MaterialTheme.typography.headlineLarge,
                color = SaakshiYellow,
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = SaakshiSurface,
                border = BorderStroke(1.dp, SaakshiBorder),
            ) {
                Text(
                    text = settings.profile.preferredLanguage.shortLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = SaakshiWhite,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }

        // Honest status line
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SaakshiSurface,
            border = BorderStroke(
                width = 2.dp,
                color = if (isRiding) SaakshiSuccessGreen else SaakshiBorder,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (isRiding) "STATUS: RIDING ACTIVE" else "STATUS: IDLE",
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (isRiding) SaakshiSuccessGreen else SaakshiYellow,
                )
                Text(
                    text = if (isRiding) {
                        "Watching accelerometer, gyroscope & GPS (1 Hz). Camera & AI models remain OFF."
                    } else {
                        "Ready to watch your ride. Heavy models and camera remain OFF while riding."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = SaakshiWhite,
                )
                if (!perms.coreRideReady) {
                    Text(
                        text = "Some core permissions (location, SMS, notifications, or lock-screen alert) are still needed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SaakshiYellow,
                    )
                }
            }
        }

        // Big Start / Stop Ride toggle
        Button(
            onClick = { onToggleRide(!isRiding) },
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isRiding) SaakshiRed else SaakshiYellow,
                contentColor = if (isRiding) SaakshiWhite else SaakshiBlack,
            ),
        ) {
            Text(
                text = if (isRiding) "STOP RIDE" else "START RIDE",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Black,
            )
        }

        // Demo & Proof Verifier entries
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onOpenDemo,
                modifier = Modifier
                    .weight(1f)
                    .height(68.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(2.dp, SaakshiYellow),
            ) {
                Text(
                    text = "DEMO",
                    style = MaterialTheme.typography.titleLarge,
                    color = SaakshiYellow,
                )
            }
            OutlinedButton(
                onClick = onOpenVerifier,
                modifier = Modifier
                    .weight(1f)
                    .height(68.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(2.dp, SaakshiSuccessGreen),
            ) {
                Text(
                    text = "VERIFY QR",
                    style = MaterialTheme.typography.titleLarge,
                    color = SaakshiSuccessGreen,
                )
            }
        }

        // Rider summary card (saved across restarts)
        Surface(
            shape = RoundedCornerShape(14.dp),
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
                    text = "RIDER PROFILE",
                    style = MaterialTheme.typography.titleMedium,
                    color = SaakshiYellow,
                )
                Text(
                    text = "Rider: ${settings.profile.name.ifBlank { "Not set" }}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = SaakshiWhite,
                )
                Text(
                    text = "Blood group: ${settings.profile.bloodGroup.label}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = SaakshiWhite,
                )
                if (settings.profile.allergies.isNotBlank()) {
                    Text(
                        text = "Allergies: ${settings.profile.allergies}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SaakshiWhite,
                    )
                }
                Text(
                    text = "Emergency contacts (${settings.profile.validContacts().size}): " +
                        settings.profile.validContacts().joinToString { "${it.name} (${it.normalizedPhone})" }
                            .ifBlank { "None" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SaakshiMutedText,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onEditProfile,
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp),
                border = BorderStroke(1.dp, SaakshiBorder),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("Edit Profile", color = SaakshiWhite)
            }
            OutlinedButton(
                onClick = onOpenPermissions,
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp),
                border = BorderStroke(1.dp, SaakshiBorder),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("Permissions", color = SaakshiWhite)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}
