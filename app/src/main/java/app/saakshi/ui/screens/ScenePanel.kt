package app.saakshi.ui.screens

import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import app.saakshi.core.*
import app.saakshi.ui.theme.*

@Composable
fun SceneFields(lang: AppLanguage, scene: Scene, change: (Scene) -> Unit) = with(lang) {
    Kicker(words("WHO IS CALLING?", "कौन कॉल कर रहा है?", "ఎవరు కాల్ చేస్తున్నారు?"))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Caller.entries.forEach { value ->
            Action(value.label(lang), Modifier.weight(1f).semantics { selected = scene.caller == value },
                primary = scene.caller == value) { change(scene.copy(caller = value)) }
        }
    }
    Kicker(words("PEOPLE INVOLVED", "कितने लोग?", "ఎంత మంది?"))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        People.entries.forEach { value ->
            Action(value.display, Modifier.weight(1f).semantics {
                selected = scene.people == value
                if (value == People.UNKNOWN) contentDescription = Observation.UNKNOWN.label(lang)
            }, primary = scene.people == value) { change(scene.copy(people = value)) }
        }
    }
    Kicker(words("WHAT CAN YOU SEE?", "क्या दिख रहा है?", "ఏమి కనిపిస్తోంది?"))
    Note(words("Select only what you can see from safety. Leave uncertain items off.",
        "सुरक्षित जगह से जो दिखे वही चुनें। अनुमान न लगाएँ।",
        "సురక్షితంగా కనిపించేవి మాత్రమే ఎంచుకోండి. ఊహించవద్దు."))
    Risk.entries.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { risk ->
                val on = risk in scene.risks
                Action((if (on) "✓ " else "") + risk.label(lang),
                    Modifier.weight(1f).semantics { selected = on }, primary = on) {
                    change(scene.copy(risks = if (on) scene.risks - risk else scene.risks + risk))
                }
            }
        }
    }
}

@Composable
fun CallerScreen(lang: AppLanguage, onLanguage: (AppLanguage) -> Unit, relay: Relay, edit: () -> Unit, place: () -> Unit) = with(lang) {
    val context = LocalContext.current
    var telangana by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var opened by remember { mutableStateOf(false) }
    Languages(lang, onLanguage)
    Kicker(words("SHOW ANOTHER HELPER", "दूसरे सहायक को दिखाएँ", "మరొకరికి చూపించండి"))
    Panel {
        Text(relay.callerPrompt(lang), color = SaakshiYellow, style = MaterialTheme.typography.titleLarge)
        Text(relay.callBrief(lang).removePrefix(relay.callerPrompt(lang) + "\n"), color = SaakshiWhite,
            style = MaterialTheme.typography.headlineSmall)
    }
    Action(words("Add a landmark", "निशानी जोड़ें", "గుర్తు జోడించండి"), onClick = place)
    Action(words("Caller, people & hazards", "कॉलर, लोग और खतरे", "కాల్, వ్యక్తులు, ప్రమాదాలు"), onClick = edit)
    Panel {
        Kicker(words("CAN’T SPEAK?  /  TELANGANA", "बोल नहीं सकते?  /  तेलंगाना", "మాట్లాడలేరా?  /  తెలంగాణ"))
        Note(words("Telangana Police accepts an SMS to 112 with the emergency and location. A call is fastest. With no signal, show this screen to another helper.",
            "तेलंगाना में 112 पर घटना और जगह SMS कर सकते हैं। कॉल सबसे तेज़ है। सिग्नल न हो तो स्क्रीन दूसरे सहायक को दिखाएँ।",
            "తెలంగాణలో 112కి ఘటన, స్థలం SMS చేయవచ్చు. కాల్ వేగవంతం. సిగ్నల్ లేకపోతే ఈ తెర మరొకరికి చూపండి."))
        if (relay.practice) {
            Note(words("Practice preview only. Messages are disabled.", "केवल अभ्यास। SMS बंद है।", "సాధన మాత్రమే. SMS నిలిపివేశాం."), SaakshiYellow)
        } else if (!relay.canDraftSms()) {
            Note(words("Add a location or landmark before drafting a message.",
                "संदेश के लिए पहले जगह या निशानी जोड़ें।", "సందేశానికి ముందు స్థలం లేదా గుర్తు జోడించండి."))
        } else {
            Action(words("I am in Telangana", "मैं तेलंगाना में हूँ", "నేను తెలంగాణలో ఉన్నాను"),
                primary = telangana) { telangana = !telangana }
            if (telangana) {
                Note(words("Review the text and recipient. Send manually. Delivery and dispatch are unconfirmed.",
                    "पाठ और नंबर जाँचें। खुद भेजें। डिलीवरी और मदद की पुष्टि नहीं है।",
                    "వివరాలు, నంబరు చూసి మీరే పంపండి. చేరిందో, సహాయం వస్తుందో తెలియదు."))
                Action(words("Review SMS to 112", "112 का SMS जाँचें", "112 SMS పరిశీలించండి")) {
                    val draft = Intent(Intent.ACTION_SENDTO, "smsto:112".toUri()).putExtra("sms_body", relay.callBrief(lang))
                    opened = runCatching { context.startActivity(draft) }.isSuccess
                    failed = !opened
                }
                if (failed) Note(words("No SMS app. Ask another person to call 112.",
                    "SMS नहीं खुला। किसी और से 112 मिलवाएँ।", "SMS తెరవలేదు. మరొకరిని 112కి కాల్ చేయమని అడగండి."), SaakshiYellow)
                if (opened) Note(words("Composer opened. Sending is unconfirmed.", "SMS खुला। भेजने की पुष्टि नहीं है।", "SMS తెరిచాం. పంపినట్లు నిర్ధారణ లేదు."))
            }
        }
    }
    Panel {
        Kicker("PM-RAHAT  /  112")
        Note(words("Ask 112 for an ambulance and the nearest designated hospital. PM-RAHAT provides eligible motor accident treatment up to ₹1.5 lakh per victim for up to 7 days from the crash. The hospital checks eligibility. Do not delay care for paperwork.",
            "112 से एम्बुलेंस और निकटतम नामित अस्पताल पूछें। PM-RAHAT में पात्र मोटर दुर्घटना पीड़ित को दुर्घटना से अधिकतम 7 दिन में ₹1.5 लाख तक इलाज मिल सकता है। पात्रता अस्पताल जाँचता है। कागज़ात के लिए इलाज न रोकें।",
            "112ని అంబులెన్స్, సమీప నిర్దేశిత ఆసుపత్రి గురించి అడగండి. PM-RAHAT కింద అర్హులైన మోటారు ప్రమాద బాధితులకు ప్రమాదం నుంచి 7 రోజుల వరకు ఒక్కొక్కరికి ₹1.5 లక్షల వరకు చికిత్స లభించవచ్చు. ఆసుపత్రి అర్హతను పరిశీలిస్తుంది. పత్రాల కోసం చికిత్స ఆలస్యం చేయవద్దు."))
    }
}
