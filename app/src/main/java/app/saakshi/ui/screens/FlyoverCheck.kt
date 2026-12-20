package app.saakshi.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.saakshi.core.*
import app.saakshi.ui.theme.*

internal fun AppLanguage.flyoverTitle() =
    words("Flyover check", "फ्लाईओवर जाँच", "ఫ్లైఓవర్ తనిఖీ")

private fun RoadLevel.label(language: AppLanguage) = when (this) {
    RoadLevel.ON -> language.words("On the flyover", "फ्लाईओवर पर", "ఫ్లైఓవర్ పైన")
    RoadLevel.BELOW -> language.words("Below the flyover", "फ्लाईओवर के नीचे", "ఫ్లైఓవర్ కింద")
    RoadLevel.UNSURE -> language.words("I can’t tell", "मुझे पता नहीं", "నాకు తెలియదు")
}

/** No coordinates or sensors can select an answer. The second reader never sees the first choice. */
@Composable
internal fun FlyoverCheck(
    language: AppLanguage, practice: Boolean, saved: FlyoverReport,
    report: (FlyoverReport) -> Unit, done: () -> Unit,
) {
    var first by rememberSaveable { mutableStateOf<RoadLevel?>(null) }
    var passed by rememberSaveable { mutableStateOf(false) }
    var second by rememberSaveable { mutableStateOf<RoadLevel?>(null) }
    var reader by rememberSaveable { mutableStateOf(language) }
    val result = FlyoverReport.compare(first, second)
    val reviewing = second != null || (first == null && saved != FlyoverReport.UNCHECKED)
    val passing = first != null && !passed
    val lang = if (reviewing) language else reader
    with(lang) {
        key(reviewing, passing, passed) {
            Panel {
                Kicker(when {
                    reviewing -> flyoverTitle()
                    passing -> words("SWITCH READERS", "दूसरे को फ़ोन दें", "ఫోన్ మరొకరికి ఇవ్వండి")
                    passed -> words("2 / 2   SECOND READER", "2 / 2   दूसरा व्यक्ति", "2 / 2   రెండో వ్యక్తి")
                    else -> words("1 / 2   FIRST READER", "1 / 2   पहला व्यक्ति", "1 / 2   మొదటి వ్యక్తి")
                })
                if (reviewing) {
                    val outcome = if (second == null) saved else result
                    val match = outcome == FlyoverReport.ON || outcome == FlyoverReport.BELOW
                    Text(requireNotNull(outcome.line(lang)), Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
                        color = if (match) SaakshiSuccessGreen else SaakshiYellow, style = MaterialTheme.typography.headlineSmall)
                    if (second != null) {
                        Text("1   " + requireNotNull(first).label(lang) + "\n2   " + requireNotNull(second).label(lang),
                            color = SaakshiWhite, fontWeight = FontWeight.SemiBold)
                    }
                    Note(if (match) words("The phone cannot verify who answered or which road the rider is on.",
                        "फ़ोन सड़क या जवाब देने वालों की पुष्टि नहीं कर सकता।", "ఫోన్ రోడ్డును లేదా ఎవరు జవాబిచ్చారో నిర్ధారించలేదు.")
                    else words("Keep the level unknown. Describe only what you can see from safety.",
                        "स्तर अज्ञात रखें। सुरक्षित जगह से जो दिखे वही बताएँ।", "స్థాయి తెలియదని చెప్పండి. సురక్షితమైన చోటు నుంచి కనిపించేదే వివరించండి."))
                    Action(words("View updated card", "बदला हुआ कार्ड देखें", "మారిన కార్డు చూడండి"), primary = true, onClick = done)
                    Action(words("Clear and check again", "हटाकर फिर जाँचें", "తొలగించి మళ్లీ చూడండి")) {
                        first = null
                        second = null
                        passed = false
                        reader = language
                        report(FlyoverReport.UNCHECKED)
                    }
                } else if (passing) {
                    Text(words("Pass the phone", "दूसरे को फ़ोन दें", "మరొకరికి ఫోన్ ఇవ్వండి"),
                        color = SaakshiWhite, style = MaterialTheme.typography.headlineSmall)
                    Note(words("Your choice is hidden. Ask the other person to answer independently.",
                        "आपका जवाब छिपा है। दूसरे व्यक्ति को खुद जवाब देने दें।", "మీ జవాబు దాచాం. రెండో వ్యక్తిని స్వయంగా ఎంచుకోనివ్వండి."))
                    Languages(reader) { reader = it }
                    Action(words("I’m the second reader", "मैं दूसरा व्यक्ति हूँ", "నేను రెండో వ్యక్తిని"), primary = true) { passed = true }
                } else {
                    Languages(reader) { reader = it }
                    Text(words("Where is the rider?", "सवार कहाँ हैं?", "వాహనదారు ఎక్కడ ఉన్నారు?"),
                        Modifier.semantics { heading() }, color = SaakshiWhite, style = MaterialTheme.typography.headlineSmall)
                    Note(if (practice) words("Imagine two roads at the same map pin. Choose where you think the rider is.",
                        "एक ही पिन पर दो सड़कें सोचें। सवार कहाँ हैं, चुनें।", "ఒకే పిన్ వద్ద రెండు రోడ్లు ఊహించండి. వాహనదారు ఎక్కడున్నారో ఎంచుకోండి.")
                    else words("Choose the rider’s road, not where you stand. Never delay a call for this.",
                        "सवार की सड़क चुनें, अपनी नहीं। इसके लिए कॉल न रोकें।", "వాహనదారి రోడ్డును ఎంచుకోండి. దీనికోసం కాల్ ఆలస్యం చేయవద్దు."))
                    RoadLevel.entries.forEach { option ->
                        Surface(onClick = {
                            if (first == null && !passed) {
                                first = option
                                report(FlyoverReport.UNKNOWN)
                            } else if (passed && second == null) {
                                second = option
                                report(FlyoverReport.compare(first, option))
                            }
                        }, shape = MaterialTheme.shapes.medium, color = SaakshiSurfaceElevated,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 57.dp)) {
                            Row(Modifier.padding(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                if (option != RoadLevel.UNSURE) RoadDiagram(option)
                                Text(option.label(lang), color = SaakshiWhite, fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoadDiagram(choice: RoadLevel) {
    Canvas(Modifier.size(46.dp, 32.dp)) {
        val w = size.width
        val h = size.height
        fun line(x: Float, y: Float, end: Float, bottom: Float) =
            drawLine(SaakshiMutedText, Offset(w*x, h*y), Offset(w*end, h*bottom), 2.dp.toPx(), StrokeCap.Round)
        line(.18f, .36f, .18f, .92f)
        line(.82f, .36f, .82f, .92f)
        for (y in listOf(.36f, .92f)) line(.04f, y, .96f, y)
        drawCircle(SaakshiYellow, 4.dp.toPx(), Offset(w/2, h * if (choice == RoadLevel.ON) .16f else .72f))
    }
}
