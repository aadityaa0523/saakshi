package app.saakshi.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.saakshi.ui.permissions.PermissionHelper
import app.saakshi.ui.theme.*

@Composable
fun PermissionScreen(onContinue: () -> Unit) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(PermissionHelper.inspect(context)) }
    var notice by remember { mutableStateOf("") }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        state = PermissionHelper.inspect(context)
        notice = if (it.values.any { granted -> !granted }) "If Android stops asking, use App settings below." else ""
    }
    LifecycleResumeEffect(Unit) {
        state = PermissionHelper.inspect(context)
        onPauseOrDispose {}
    }
    fun open(intent: Intent) {
        runCatching { context.startActivity(intent) }.onFailure { notice = "Open this phone’s Settings app to review access." }
    }
    fun details() = open(PermissionHelper.appDetailsSettingsIntent(context))
    PhonePage {
        Kicker("RIDE SETUP")
        Text("Phone access", style = MaterialTheme.typography.headlineLarge, color = SaakshiWhite)
        Panel {
            Kicker("REQUIRED FOR MONITORING")
            Note("Precise location provides speed during a ride. Notifications let you open or cancel an alert.")
            if (!state.locationEnabled) Action("Turn on device location") { open(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
            if (!state.fineLocation) Action("Allow precise location") {
                request.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
            }
            if (!state.postNotifications) Action("Enable notifications") {
                if (Build.VERSION.SDK_INT >= 33) request.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                else details()
            }
            if (state.coreRideReady) Note("Ready • Location and alerts enabled", SaakshiSuccessGreen)
        }
        Panel {
            Kicker("OPTIONAL")
            Note("SMS permission allows automatic alerts to saved contacts after the countdown. Carrier charges may apply. Delivery requires cellular service.")
            if (!state.sendSms) Action("Allow automatic SMS") { request.launch(arrayOf(Manifest.permission.SEND_SMS)) }
            else Note("Automatic SMS permitted", SaakshiSuccessGreen)
            Note("Without full-screen access, tap the crash notification. Android may limit alerts while locked.")
            if (!state.fullScreenIntent) Action("Review lock-screen access") { open(PermissionHelper.fullScreenIntentSettingsIntent(context)) }
            if (!state.ignoringBatteryOptimizations) Action("Review battery settings") {
                open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
            Note("Microphone enables offline voice search. Camera is optional for sign reading and QR verification. ML Kit processes images on the phone and may send usage and performance metrics to Google.")
            if (!state.recordAudio) Action("Allow microphone") { request.launch(arrayOf(Manifest.permission.RECORD_AUDIO)) }
            if (!state.camera) Action("Allow camera") { request.launch(arrayOf(Manifest.permission.CAMERA)) }
        }
        if (notice.isNotBlank()) Note(notice, SaakshiYellow)
        Action("App settings") { details() }
        Action("Back to ride", primary = true, onClick = onContinue)
    }
}
