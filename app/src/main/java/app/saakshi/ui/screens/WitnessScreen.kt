package app.saakshi.ui.screens

import android.Manifest
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.saakshi.core.*
import app.saakshi.handoff.DialerLauncher
import app.saakshi.sensing.LocationAdapter
import app.saakshi.service.RescueSnapshot
import app.saakshi.ui.permissions.PermissionHelper
import app.saakshi.ui.theme.SaakshiYellow
import kotlinx.coroutines.delay

/** An unregistered helper can call immediately. No ride, profile, alarm, evidence log or SMS. */
@Composable
fun WitnessScreen(initial: AppLanguage, onExit: () -> Unit) {
    val context = LocalContext.current
    var language by rememberSaveable { mutableStateOf(initial) }
    val started = rememberSaveable { System.currentTimeMillis() }
    var reading by remember { mutableStateOf(false) }
    var unavailable by remember { mutableStateOf(false) }
    var lat by rememberSaveable { mutableStateOf<Double?>(null) }
    var lon by rememberSaveable { mutableStateOf<Double?>(null) }
    var accuracyMeters by rememberSaveable { mutableStateOf<Float?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        reading = PermissionHelper.inspect(context).fineLocation
        unavailable = !reading
    }
    if (reading) {
        LifecycleResumeEffect(Unit) {
            val adapter = LocationAdapter(context.applicationContext) { fix ->
                if (reading && fix.hasPosition(SystemClock.elapsedRealtime())) {
                    lat = fix.lat
                    lon = fix.lon
                    accuracyMeters = fix.accuracyMeters
                    reading = false
                }
            }
            adapter.start()
            onPauseOrDispose { adapter.stop() }
        }
        LaunchedEffect(Unit) {
            delay(12_000)
            if (reading) { reading = false; unavailable = true }
        }
    }
    RelayScreen(
        snapshot = RescueSnapshot(crashTimestampMs = started, crashLat = lat, crashLon = lon),
        language = language, onLanguage = { language = it }, witness = true,
        witnessAccuracyMeters = accuracyMeters,
        onDial = { reading = false; DialerLauncher.open112Dialer(context) },
        onExit = onExit,
        controls = {
            with(language) {
                Note(words("No automatic alerts. Only pin your position if you are at the scene.",
                    "कोई स्वचालित अलर्ट नहीं। घटनास्थल पर ही अपना स्थान जोड़ें।",
                    "ఆటోమేటిక్ అలర్ట్‌లు లేవు. ఘటన స్థలంలో ఉంటేనే మీ స్థానాన్ని జోడించండి."))
                when {
                    reading -> Action(words("Finding GPS · Cancel", "GPS खोज रहे हैं · रद्द करें", "GPS కోసం వెతుకుతోంది · ఆపండి")) { reading = false }
                    lat != null -> Action(words("Remove my location", "मेरा स्थान हटाएँ", "నా స్థానాన్ని తీసివేయండి")) { lat = null; lon = null; accuracyMeters = null }
                    else -> Action(words("Add my location once", "मेरा स्थान एक बार जोड़ें", "ఒక్కసారి నా స్థానం జోడించండి")) {
                        unavailable = false
                        val access = PermissionHelper.inspect(context)
                        if (!access.locationEnabled) unavailable = true
                        else if (access.fineLocation) reading = true
                        else permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                    }
                }
                if (unavailable) Note(words("No precise fix. Describe a landmark instead.",
                    "सटीक स्थान नहीं मिला। कोई निशानी बताएँ।", "స్థానం దొరకలేదు. సమీప గుర్తు చెప్పండి."), SaakshiYellow)
            }
        },
    )
}
