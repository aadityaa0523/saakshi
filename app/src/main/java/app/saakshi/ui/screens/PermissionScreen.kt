package app.saakshi.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
fun PermissionScreen(
    onContinue: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var snapshot by remember { mutableStateOf(PermissionHelper.inspect(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = PermissionHelper.inspect(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val singlePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        snapshot = PermissionHelper.inspect(context)
    }

    val multiPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        snapshot = PermissionHelper.inspect(context)
    }

    fun launchSafely(intent: Intent) {
        runCatching { context.startActivity(intent) }
    }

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
            text = "PERMISSIONS",
            style = MaterialTheme.typography.headlineLarge,
            color = SaakshiYellow,
        )
        Text(
            text = "Every permission is used locally for crash detection, alerts, or verification.",
            style = MaterialTheme.typography.bodyLarge,
            color = SaakshiMutedText,
        )

        PermissionCard(
            title = "Precise Location (While Riding)",
            reason = "Measures riding speed drop during impact and attaches GPS coordinates to your family SMS and hospital proof.",
            granted = snapshot.fineLocation,
            actionLabel = "Grant Location",
            onAction = {
                multiPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            },
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            PermissionCard(
                title = "Background Location (Recommended)",
                reason = "Android requires a separate settings step ('Allow all the time') so GPS keeps updating if your screen locks or the app is minimized.",
                granted = snapshot.backgroundLocation,
                actionLabel = "Open Location Settings",
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R || !snapshot.fineLocation) {
                        launchSafely(PermissionHelper.appDetailsSettingsIntent(context))
                    } else {
                        singlePermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    }
                },
            )
        }

        PermissionCard(
            title = "Emergency SMS",
            reason = "Sends one offline SMS with your location to your emergency contacts when rescue begins. Works without mobile data.",
            granted = snapshot.sendSms,
            actionLabel = "Grant SMS",
            onAction = { singlePermissionLauncher.launch(Manifest.permission.SEND_SMS) },
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            PermissionCard(
                title = "Notifications",
                reason = "Shows the 'Saakshi is watching your ride' notification and triggers the crash countdown alert.",
                granted = snapshot.postNotifications,
                actionLabel = "Grant Notifications",
                onAction = { singlePermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            PermissionCard(
                title = "Full-Screen Lock-Screen Alert",
                reason = "Android 14+ blocks lock-screen wakeups by default. Allow 'Full-screen notifications' so the countdown and beacon appear without your PIN.",
                granted = snapshot.fullScreenIntent,
                actionLabel = "Allow Full-Screen Intent",
                onAction = { launchSafely(PermissionHelper.fullScreenIntentSettingsIntent(context)) },
            )
        }

        PermissionCard(
            title = "Camera (Verifier & Scene Photo)",
            reason = "Used only when you open the offline Proof QR scanner or when a bystander chooses to take an optional crash-site photo. Off while riding.",
            granted = snapshot.camera,
            actionLabel = "Grant Camera",
            onAction = { singlePermissionLauncher.launch(Manifest.permission.CAMERA) },
        )

        PermissionCard(
            title = "Microphone (Milestone 7 Voice Rescue)",
            reason = "Listens only during active rescue to pause the siren when someone speaks and switch to Hindi or Telugu. Never active while riding.",
            granted = snapshot.recordAudio,
            actionLabel = "Grant Microphone",
            onAction = { singlePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
        )

        PermissionCard(
            title = "Battery Saver Exemption (Recommended)",
            reason = "Aggressive phone battery managers can kill background ride sensors. Exempt Saakshi so riding detection stays alive.",
            granted = snapshot.ignoringBatteryOptimizations,
            actionLabel = "Exempt Battery Optimization",
            onAction = { launchSafely(PermissionHelper.ignoreBatteryOptimizationIntent(context)) },
        )

        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SaakshiYellow,
                contentColor = SaakshiBlack,
            ),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(
                text = if (snapshot.coreRideReady) "CONTINUE TO HOME" else "CONTINUE (CAN FINISH LATER)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun PermissionCard(
    title: String,
    reason: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SaakshiSurface,
        border = BorderStroke(
            width = 1.5.dp,
            color = if (granted) SaakshiSuccessGreen else SaakshiBorder,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = SaakshiWhite,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (granted) "ALLOWED" else "NEEDED",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (granted) SaakshiSuccessGreen else SaakshiYellow,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Text(
                text = reason,
                style = MaterialTheme.typography.bodyMedium,
                color = SaakshiMutedText,
            )
            if (!granted) {
                OutlinedButton(
                    onClick = onAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    border = BorderStroke(1.5.dp, SaakshiRed),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = SaakshiWhite,
                    )
                }
            }
        }
    }
}
