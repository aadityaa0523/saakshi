package app.saakshi.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.saakshi.core.*
import app.saakshi.service.RescueSnapshot
import app.saakshi.ui.permissions.PermissionHelper
import app.saakshi.ui.theme.*

@Composable
fun HomeScreen(
    settings: SaakshiSettings, rescueSnapshot: RescueSnapshot, onToggleRide: (Boolean) -> Unit,
    onOpenDemo: () -> Unit, onOpenVerifier: () -> Unit, onOpenSettings: () -> Unit,
    onOpenPermissions: () -> Unit, onProfile: () -> Unit, onRescue: () -> Unit, onWitness: () -> Unit,
    onLanguage: (AppLanguage) -> Unit,
) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(PermissionHelper.inspect(context)) }
    LifecycleResumeEffect(Unit) {
        access = PermissionHelper.inspect(context)
        onPauseOrDispose {}
    }
    val setup = settings.profile.isOnboardingComplete()
    val riding = rescueSnapshot.state != RescueState.IDLE
    val alert = rescueSnapshot.state == RescueState.COUNTDOWN || rescueSnapshot.state == RescueState.RESCUE
    val checking = rescueSnapshot.state == RescueState.SUSPECTED
    val lang = settings.profile.preferredLanguage
    var confirmStop by remember { mutableStateOf(false) }
    if (confirmStop && riding && !alert) {
        AlertDialog(onDismissRequest = { confirmStop = false },
            title = { Text(lang.words("End this ride?", "यह सफ़र खत्म करें?", "ఈ ప్రయాణం ముగించాలా?")) },
            text = { Text(lang.words("Saakshi will stop checking for possible crashes.", "Saakshi संभावित दुर्घटनाओं की जाँच बंद कर देगा।", "Saakshi ప్రమాదాల కోసం చూడటం ఆపుతుంది.")) },
            dismissButton = { TextButton({ confirmStop = false }) { Text(lang.words("Keep riding", "सफ़र जारी रखें", "ప్రయాణం కొనసాగించండి")) } },
            confirmButton = { TextButton({ confirmStop = false; onToggleRide(false) }) { Text(lang.words("End ride", "सफ़र खत्म करें", "ప్రయాణం ముగించండి")) } })
    }
    PhonePage {
        SaakshiHeader {
            TextButton(onClick = onOpenSettings, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(lang.words("Settings", "सेटिंग", "సెట్టింగ్‌లు"), fontSize = 15.sp)
            }
        }
        Languages(lang, onLanguage)
        if (!riding) {
            Surface(onClick = onWitness, shape = RoundedCornerShape(14.dp), color = SaakshiYellow,
                contentColor = SaakshiBlack, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RoadGlyph(RoadIcon.WITNESS, Modifier.size(29.dp), SaakshiBlack)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(lang.words("I witnessed a crash", "मैंने दुर्घटना देखी", "ప్రమాదం చూశాను"),
                            fontSize = 19.sp, fontWeight = FontWeight.Black, lineHeight = 23.sp)
                        Text(lang.words("Open the 112 call guide", "112 कॉल गाइड खोलें", "112 కాల్ గైడ్ తెరవండి"),
                            fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 19.sp)
                    }
                    RoadGlyph(RoadIcon.NEXT, Modifier.size(19.dp), SaakshiBlack)
                }
            }
            RoadOption(RoadIcon.PLAY,
                lang.words("Try a crash drill", "दुर्घटना का अभ्यास करें", "ప్రమాద సాధన చేయండి"),
                lang.words("Practice only · No calls or messages", "अभ्यास · कोई कॉल या संदेश नहीं", "సాధన · కాల్స్, సందేశాలు లేవు"), onOpenDemo)
        }
        Surface(color = SaakshiSurface, shape = RoundedCornerShape(18.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, SaakshiRule)) {
            Column {
                if (!riding) NightRide(lang.words("Ride safety", "सफ़र की सुरक्षा", "ప్రయాణ భద్రత"),
                    lang.words("Crash detection", "टक्कर की पहचान", "ప్రమాద గుర్తింపు"))
                Column(Modifier.fillMaxWidth().padding(20.dp, 14.dp, 20.dp, 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (riding) Kicker(when {
                        alert -> lang.words("ALERT IN PROGRESS", "अलर्ट जारी है", "హెచ్చరిక కొనసాగుతోంది")
                        checking -> lang.words("CHECKING FOR MOVEMENT", "हलचल जाँची जा रही है", "కదలిక కోసం చూస్తోంది")
                        riding -> lang.words("ON A RIDE", "सफ़र जारी", "ప్రయాణంలో")
                        else -> lang.words("TWO-WHEELER SAFETY", "दोपहिया सुरक्षा", "ద్విచక్ర వాహన భద్రత")
                    })
                    Text(when {
                        alert -> lang.words("Help needed", "मदद चाहिए", "సహాయం అవసరం")
                        checking -> lang.words("Possible impact", "टक्कर हो सकती है", "ఢీకొని ఉండవచ్చు")
                        riding && !rescueSnapshot.speedAvailable -> lang.words("Waiting for signals", "सिग्नल का इंतज़ार", "సిగ్నల్ కోసం వేచి ఉంది")
                        riding -> lang.words("Monitoring ride", "सफ़र की निगरानी", "ప్రయాణాన్ని పర్యవేక్షిస్తోంది")
                        !setup -> lang.words("Before you ride", "सफ़र से पहले", "ప్రయాణానికి ముందు")
                        !access.coreRideReady -> lang.words("Check ride access", "सफ़र की अनुमतियाँ जाँचें", "ప్రయాణ అనుమతులు చూడండి")
                        else -> lang.words("Ready to ride?", "सफ़र शुरू करें?", "ప్రయాణం మొదలుపెట్టాలా?")
                    }, style = if (riding) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.titleLarge, color = SaakshiWhite)
                    Note(when {
                        alert -> lang.words("Return to the alert to check in or help the rider.", "अलर्ट पर लौटकर हाल बताएँ या सवार की मदद करें।", "హెచ్చరికకు తిరిగి వెళ్లి పరిస్థితి చెప్పండి లేదా రైడర్‌కు సహాయం చేయండి.")
                        checking -> lang.words("Waiting for sustained stillness before starting a countdown.", "काउंटडाउन शुरू करने से पहले लगातार स्थिरता का इंतज़ार है।", "కౌంట్‌డౌన్‌కు ముందు కొంతసేపు కదలిక లేకుండా ఉండే వరకు వేచి ఉంది.")
                        riding && !rescueSnapshot.speedAvailable -> lang.words("Detection paused. Waiting for recent motion, precise GPS and reliable speed. Some phones cannot report speed accuracy.", "पहचान रुकी है। हाल की हलचल, सटीक GPS और भरोसेमंद गति का इंतज़ार है। कुछ फ़ोन गति की सटीकता नहीं बताते।", "గుర్తింపు ఆగింది. ఇటీవలి కదలిక, ఖచ్చితమైన GPS, నమ్మదగిన వేగం కోసం వేచి ఉంది. కొన్ని ఫోన్లు వేగ ఖచ్చితత్వాన్ని చూపవు.")
                        riding -> lang.words("GPS and movement checks are active. Keep the phone secured.", "GPS और हलचल की जाँच चालू है। फ़ोन सुरक्षित रखें।", "GPS, కదలిక తనిఖీలు పని చేస్తున్నాయి. ఫోన్‌ను భద్రంగా ఉంచండి.")
                        !setup -> lang.words("After a possible crash, your phone can alert your contacts and guide someone nearby.", "संभावित दुर्घटना के बाद फ़ोन आपके संपर्कों को खबर दे सकता है और पास के व्यक्ति को रास्ता दिखा सकता है।", "ప్రమాదం జరిగి ఉండవచ్చని గుర్తిస్తే, మీ ఫోన్ పరిచయాలకు తెలియజేసి దగ్గరలోని వ్యక్తికి మార్గనిర్దేశం చేస్తుంది.")
                        !access.coreRideReady -> lang.words("Turn on precise location and notifications before starting.", "शुरू करने से पहले सटीक स्थान और सूचनाएँ चालू करें।", "ప్రారంభించే ముందు ఖచ్చితమైన స్థానం, నోటిఫికేషన్‌లను ఆన్ చేయండి.")
                        else -> lang.words("Monitoring starts when you tap below. Stop safely before using your phone.", "नीचे टैप करने पर निगरानी शुरू होगी। फ़ोन इस्तेमाल करने से पहले सुरक्षित जगह रुकें।", "కింద నొక్కితే పర్యవేక్షణ మొదలవుతుంది. ఫోన్ వాడే ముందు సురక్షితంగా ఆపండి.")
                    })
                    Action(when {
                        alert -> lang.words("Return to rescue", "मदद पर लौटें", "సహాయానికి తిరిగి వెళ్లండి")
                        riding -> lang.words("End ride", "सफ़र खत्म करें", "ప్రయాణం ముగించండి")
                        !setup -> lang.words("Set up my ride", "सफ़र सेट करें", "ప్రయాణాన్ని సెటప్ చేయండి")
                        !access.coreRideReady -> lang.words("Review access", "अनुमतियाँ देखें", "అనుమతులు చూడండి")
                        else -> lang.words("Start ride", "सफ़र शुरू करें", "ప్రయాణం ప్రారంభించండి")
                    }, primary = setup || riding) {
                        when {
                            alert -> onRescue()
                            riding -> confirmStop = true
                            !setup -> onProfile()
                            !PermissionHelper.inspect(context).coreRideReady -> onOpenPermissions()
                            else -> onToggleRide(true)
                        }
                    }
                }
            }
        }
        rescueSnapshot.rideError?.let { Note(it, SaakshiYellow) }
        Kicker(lang.words("RIDE CHECK", "सफ़र की जाँच", "ప్రయాణ తనిఖీ"), SaakshiMutedText)
        val allowed = lang.words("Allowed", "अनुमति है", "అనుమతి ఉంది")
        Column {
            val count = settings.profile.validContacts().size
            CheckRow(lang.words("Rider & contacts", "सवार और संपर्क", "రైడర్, పరిచయాలు"),
                if (setup) lang.words("$count saved", "$count सहेजे", "$count సేవ్ అయ్యాయి")
                else lang.words("Set up", "सेट करें", "సెటప్"), onProfile)
            CheckRow(lang.words("Location & alerts", "स्थान और अलर्ट", "స్థానం, హెచ్చరికలు"),
                if (access.coreRideReady) lang.words("Enabled", "चालू", "ఆన్")
                else lang.words("Review", "जाँचें", "చూడండి"), onOpenPermissions)
            CheckRow(lang.words("Family SMS", "परिवार को SMS", "కుటుంబానికి SMS"),
                if (access.sendSms && setup) allowed else lang.words("Off", "बंद", "ఆఫ్"), onOpenPermissions)
            CheckRow(lang.words("Lock screen", "लॉक स्क्रीन", "లాక్ స్క్రీన్"),
                if (access.fullScreenIntent) allowed else lang.words("Tap notification", "सूचना दबाएँ", "నోటిఫికేషన్ నొక్కండి"), onOpenPermissions)
            CheckRow(lang.words("Rescue records", "घटना रिकॉर्ड", "ఘటన రికార్డులు"),
                lang.words("Verify QR", "QR जाँचें", "QR తనిఖీ"), onOpenVerifier)
        }
        Note(lang.words("Research prototype • May miss crashes or trigger false alerts. In India, call 112 for emergencies.",
            "प्रायोगिक ऐप • दुर्घटना छूट सकती है या गलत अलर्ट आ सकता है। भारत में आपातकाल में 112 मिलाएँ।",
            "ప్రయోగాత్మక యాప్ • ప్రమాదాన్ని గుర్తించకపోవచ్చు లేదా తప్పుడు హెచ్చరిక రావచ్చు. భారతదేశంలో అత్యవసరమైతే 112కి కాల్ చేయండి."))
    }
}

@Composable
private fun CheckRow(label: String, value: String, open: () -> Unit) {
    Surface(onClick = open, color = Color.Transparent) {
        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(label, Modifier.weight(1.2f), fontWeight = FontWeight.Medium, color = SaakshiWhite)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { Note(value, SaakshiYellow) }
            Text("›", color = SaakshiMutedText, fontSize = 22.sp)
        }
    }
    HorizontalDivider(color = SaakshiSurfaceElevated)
}
