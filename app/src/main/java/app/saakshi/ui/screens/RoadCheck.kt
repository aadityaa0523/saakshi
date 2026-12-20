package app.saakshi.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import app.saakshi.core.*
import app.saakshi.ui.theme.*

/** Helps the two people compare what they heard. It never confirms emergency dispatch. */
@Composable
fun RoadCheck(lang: AppLanguage, relay: Relay, finish: (String?) -> Unit) = with(lang) {
    var destination by rememberSaveable(relay.incidentMs) { mutableStateOf(relay.toward.orEmpty()) }
    val clean = Landmark.clean(destination)
    val pin = relay.digiPin
    val reference = pin ?: relay.confirmedLandmark?.let(Landmark::clean)
    var hideAnswers by rememberSaveable(relay.incidentMs, reference, clean) { mutableStateOf(false) }
    val blind = hideAnswers && reference != null && clean != null
    Kicker(words("ROAD DIRECTION", "सड़क की दिशा", "రోడ్డు దిశ"))
    Text(words("Which way is traffic moving?", "ट्रैफ़िक किस ओर जा रहा है?", "వాహనాలు ఏ వైపు వెళ్తున్నాయి?"),
        Modifier.semantics { heading() }, color = SaakshiWhite, style = MaterialTheme.typography.headlineMedium)
    if (relay.practice && !blind) {
        val city = practicePlace(RoadDrill.TOWARD)
        Note(words("Practice only. Do not call. On NH 44, traffic heads toward $city. Test the other direction first.",
            "अभ्यास • कॉल न करें। NH 44 पर वाहन $city की ओर जा रहे हैं। पहले उलटी दिशा आज़माएँ।",
            "సాధన మాత్రమే. కాల్ చేయవద్దు. NH 44పై వాహనాలు $city వైపు వెళ్తున్నాయి. ముందు ఎదురుదిశను పరీక్షించండి."))
        Action(words("Use $city", "$city चुनें", "$city ఎంచుకోండి")) { destination = city }
    } else if (!blind) {
        Note(words("Call first. Stay off the road. Give a destination only if you know it. GPS alone cannot tell which side.",
            "पहले कॉल करें। सड़क से दूर रहें। दिशा पता हो तभी बताएँ। GPS से सड़क का सही भाग तय नहीं होता।",
            "ముందు కాల్ చేయండి. రోడ్డుకు దూరంగా ఉండండి. తెలిస్తేనే దిశ చెప్పండి. GPS రోడ్డు వైపు నిర్ధారించదు."))
    }
    if (!blind) OutlinedTextField(destination, { destination = it.take(Landmark.LIMIT) }, Modifier.fillMaxWidth(),
        label = { Text(words("Traffic toward", "यातायात की दिशा", "ట్రాఫిక్ దిశ")) }, singleLine = true)
    if (!blind && destination.isNotBlank() && clean == null)
        Note(words("Enter a short place name.", "छोटा स्थान नाम लिखें।", "చిన్న స్థలం పేరు రాయండి."), SaakshiYellow)
    if (!blind && reference != null && clean != null) {
        Action(words("Hide answers for caller", "कॉलर के लिए जवाब छिपाएँ", "కాల్ చేసే వారి కోసం జవాబులు దాచండి")) {
            hideAnswers = true
        }
    }
    if (reference == null) {
        Note(words("No DIGIPIN. Confirm a landmark on the 112 card first to check a read-back. You can still save the direction.",
            "DIGIPIN नहीं है। दोहराई गई जानकारी जाँचने के लिए पहले 112 कार्ड पर निशानी की पुष्टि करें। आप अभी भी दिशा सहेज सकते हैं।",
            "DIGIPIN లేదు. తిరిగి చెప్పిన వివరాలను పోల్చడానికి ముందుగా 112 కార్డులో గుర్తును నిర్ధారించండి. దిశను ఇప్పుడే సేవ్ చేయవచ్చు."))
    } else if (clean != null) {
        key(relay.incidentMs, pin != null, reference, clean) {
            ReadbackPanel(lang, reference, clean, usingPin = pin != null, practice = relay.practice,
                blind = blind, cancelBlind = { hideAnswers = false })
        }
    }
    if (!blind) Action(words("Use this direction", "यह दिशा जोड़ें", "ఈ దిశ వాడండి"), primary = true, enabled = clean != null) {
        finish(clean)
    }
    if (!blind) Action(words("Leave direction unknown", "दिशा अज्ञात रखें", "దిశ తెలియదు")) { finish(null) }
}

@Composable
private fun ReadbackPanel(
    lang: AppLanguage, reference: String, toward: String, usingPin: Boolean, practice: Boolean,
    blind: Boolean, cancelBlind: () -> Unit,
) = with(lang) {
    var heardPlace by rememberSaveable(blind) { mutableStateOf("") }
    var heardToward by rememberSaveable(blind) { mutableStateOf("") }
    var compared by rememberSaveable(blind) { mutableStateOf(false) }
    Panel {
        if (blind) {
            Kicker(words("CALLER  /  ANSWERS HIDDEN", "कॉलर  /  जवाब छिपे हैं", "కాల్ చేసేవారు  /  జవాబులు దాచాం"))
            Note(words("Enter what you heard before comparing. A match only checks the two entries.",
                "जो सुना है वह लिखें। मिलान केवल लिखी जानकारी का है।",
                "మీరు విన్నది నమోదు చేయండి. రాసిన వివరాలు మాత్రమే పోలుస్తాం."))
        } else if (usingPin) {
            Column(Modifier.clearAndSetSemantics { contentDescription = "DIGIPIN " + reference.toList().joinToString(" ") }) {
                Kicker("DIGIPIN  ·  $reference")
            }
            Note(words("Optional read-back. Ask the other helper to repeat the code and direction.",
                "वैकल्पिक जाँच। दूसरे सहायक से कोड और दिशा दोहराने को कहें।",
                "ఇచ్చిన కోడ్, దిశను మరొక సహాయకుడితో తిరిగి చెప్పించండి."))
        } else {
            Kicker(words("CONFIRMED LANDMARK", "पुष्टि की गई निशानी", "నిర్ధారించిన గుర్తు"))
            Text(reference, color = SaakshiWhite, style = MaterialTheme.typography.titleLarge)
            Note(words("Optional read-back. Ask the other helper to repeat the landmark and direction.",
                "वैकल्पिक जाँच। दूसरे सहायक से निशानी और दिशा दोहराने को कहें।",
                "ఈ తనిఖీ ఐచ్ఛికం. మరొక సహాయకుడిని గుర్తు, దిశ మళ్లీ చెప్పమని అడగండి."))
        }
        if (practice && !blind) {
            Action(words("Try incorrect read-back", "ग़लत दिशा आज़माएँ", "తప్పు దిశతో ప్రయత్నించండి")) {
                val other = practicePlace(RoadDrill.OTHER_SIDE)
                heardPlace = reference
                heardToward = if (toward.equals(other, ignoreCase = true)) practicePlace(RoadDrill.TOWARD) else other
            }
            if (!usingPin) {
                Action(words("Try wrong landmark", "ग़लत निशानी आज़माएँ", "తప్పు గుర్తుతో ప్రయత్నించండి")) {
                    val other = practicePlace("Pillar 61")
                    heardPlace = if (reference.equals(other, ignoreCase = true)) practicePlace(RoadDrill.LANDMARK) else other
                    heardToward = toward
                }
            }
            Action(words("Try corrected read-back", "सही जानकारी आज़माएँ", "సరైన వివరాలతో ప్రయత్నించండి")) {
                heardPlace = reference
                heardToward = toward
            }
        }
        val label = if (blind && usingPin) words("Repeat location code", "स्थान का कोड दोहराएँ", "స్థలం కోడ్ మళ్లీ రాయండి")
            else if (blind) words("Repeat landmark", "निशानी दोहराएँ", "గుర్తు మళ్లీ రాయండి")
            else if (usingPin) words("Code heard", "सुना हुआ कोड", "విన్న కోడ్")
            else words("Landmark heard", "सुनी हुई निशानी", "విన్న గుర్తు")
        OutlinedTextField(heardPlace, { heardPlace = it.take(if (usingPin) 14 else Landmark.LIMIT); compared = false }, Modifier.fillMaxWidth(),
            keyboardOptions = if (usingPin) KeyboardOptions(capitalization = KeyboardCapitalization.Characters,
                keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false, imeAction = ImeAction.Next)
            else KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
            label = { Text(label) }, singleLine = true)
        OutlinedTextField(heardToward, { heardToward = it.take(Landmark.LIMIT); compared = false }, Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
            label = { Text(if (blind) words("Repeat direction", "दिशा दोहराएँ", "దిశ మళ్లీ రాయండి")
                else words("Direction heard", "सुनी हुई दिशा", "విన్న దిశ")) }, singleLine = true)
        if (blind) {
            Action(words("Compare answers", "जवाबों की तुलना करें", "జవాబులను పోల్చండి"),
                primary = true, enabled = heardPlace.isNotBlank() && heardToward.isNotBlank()) { compared = true }
            Action(words("Cancel blind check", "बिना देखे जाँच रद्द करें", "తనిఖీ రద్దు చేయండి")) { cancelBlind() }
            if (!compared) return@Panel
        }
        val directionMismatch = words("The directions differ. Recheck the side of the road.",
            "दिशा अलग है। सड़क का भाग फिर जाँचें।", "దిశలు వేరు. రోడ్డు వైపు మళ్లీ చూడండి.") to SaakshiYellow
        val match = words("Both entries match. Help is still unconfirmed.",
            "दोनों मेल खाते हैं। मदद की पुष्टि नहीं हुई है।", "రెండూ సరిపోలాయి. సహాయం నిర్ధారణ కాలేదు.") to SaakshiSuccessGreen
        val feedback = if (usingPin) {
            when (compareReadback(reference, toward, heardPlace, heardToward)) {
                Readback.INCOMPLETE -> null
                Readback.INVALID_CODE, Readback.DIFFERENT_CODE -> words("Recheck the location code.",
                    "स्थान का कोड फिर जाँचें।", "స్థలం కోడ్ మళ్లీ చూడండి.") to SaakshiYellow
                Readback.DIFFERENT_DIRECTION -> directionMismatch
                Readback.MATCH -> match
            }
        } else {
            when (compareLandmarkReadback(reference, toward, heardPlace, heardToward)) {
                LandmarkReadback.INCOMPLETE -> words("Enter the landmark and direction you heard.",
                    "सुनी हुई निशानी और दिशा लिखें।", "మీరు విన్న గుర్తు, దిశ నమోదు చేయండి.") to SaakshiMutedText
                LandmarkReadback.DIFFERENT_LANDMARK -> words("The landmarks differ. Recheck the sign or landmark.",
                    "निशानियाँ अलग हैं। बोर्ड या निशानी फिर जाँचें।", "గుర్తులు వేరు. బోర్డు లేదా గుర్తును మళ్లీ చూడండి.") to SaakshiYellow
                LandmarkReadback.DIFFERENT_DIRECTION -> directionMismatch
                LandmarkReadback.MATCH -> match
            }
        }
        feedback?.let { (message, color) ->
            Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = color)
        }
    }
}
