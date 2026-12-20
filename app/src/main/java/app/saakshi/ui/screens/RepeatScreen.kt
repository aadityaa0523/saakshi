package app.saakshi.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import app.saakshi.core.*
import app.saakshi.ui.theme.*

@Composable
fun RepeatScreen(language: AppLanguage, onExit: () -> Unit) = with(language) {
    BackHandler { onExit() }
    var order by rememberSaveable { mutableStateOf((0..2).shuffled().toIntArray()) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var score by rememberSaveable { mutableIntStateOf(0) }
    var picked by rememberSaveable { mutableStateOf<Readback?>(null) }
    val d = remember(index, order) { RepeatDrill.round(index, order[index]) }
    val sign = practicePlace(d.sign)
    val toward = practicePlace(d.toward)
    val heard = practicePlace(d.heardToward)
    val round = index + 1
    key(index) {
        PhonePage {
            Kicker(words("PRACTICE ONLY   /   $round OF 3", "केवल अभ्यास   ·   रिपोर्ट $round / 3", "సాధన మాత్రమే   ·   నివేదిక $round / 3"))
            LinearProgressIndicator(progress = { (index + if (picked == null) 0f else 1f) / 3f },
                modifier = Modifier.fillMaxWidth())
            Text(words("Did they hear it right?", "क्या उन्होंने सही सुना?", "వారు సరిగ్గా విన్నారా?"),
                Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium, color = SaakshiWhite)
            Note(words("Fictional scene · $sign. Compare both lines. No calls or messages.",
                "काल्पनिक दृश्य · $sign। कोड और दिशा मिलाएँ। कोई कॉल या संदेश नहीं।",
                "కల్పిత దృశ్యం · $sign. కోడ్, దిశ పోల్చండి. కాల్స్ లేదా సందేశాలు ఉండవు."))
            Panel {
                Kicker(words("WITNESS", "प्रत्यक्षदर्शी", "ప్రత్యక్ష సాక్షి"))
                ReadbackCode(d.code)
                Text(words("Toward $toward", "$toward की ओर", "$toward వైపు"),
                    color = SaakshiWhite, style = MaterialTheme.typography.titleMedium)
                HorizontalDivider(color = SaakshiBorder)
                Kicker(words("CALLER REPEATS", "कॉलर ने दोहराया", "కాల్ చేసినవారు చెప్పినది"), SaakshiWhite)
                ReadbackCode(d.heardCode, if (picked == null) null else d.code)
                Text(words("Toward $heard", "$heard की ओर", "$heard వైపు"), style = MaterialTheme.typography.titleMedium,
                    color = if (picked != null && d.toward != d.heardToward) SaakshiYellow else SaakshiWhite)
            }
            if (picked == null) {
                listOf(
                    Readback.DIFFERENT_DIRECTION to words("Wrong road direction", "सड़क की दिशा ग़लत है", "రోడ్డు దిశ తప్పు"),
                    Readback.DIFFERENT_CODE to words("Wrong location code", "स्थान का कोड ग़लत है", "స్థలం కోడ్ తప్పు"),
                    Readback.MATCH to words("Both match", "दोनों मेल खाते हैं", "రెండూ సరిపోలాయి")
                ).forEach { (choice, label) ->
                    Action(label) {
                        if (picked == null) {
                            picked = choice
                            if (choice == d.result) score++
                        }
                    }
                }
            } else {
                val correct = picked == d.result
                val verdict = if (correct) words("CORRECT", "सही जवाब", "సరైన సమాధానం")
                    else words("CHECK AGAIN", "फिर जाँचें", "మళ్లీ చూడండి")
                Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                    Kicker(words("$verdict   /   $score OF $round", "$verdict   /   $round में से $score", "$verdict   /   $round లో $score"),
                        if (correct) SaakshiSuccessGreen else SaakshiYellow)
                    Note(when (d.result) {
                        Readback.MATCH -> words("Both match. This confirms only what the listener repeated.",
                            "दोनों मेल खाते हैं। इससे सिर्फ़ दोहराई गई जानकारी की पुष्टि होती है।",
                            "రెండూ సరిపోలాయి. విన్నవారు తిరిగి చెప్పిన వివరాలు మాత్రమే నిర్ధారణ అయ్యాయి.")
                        Readback.DIFFERENT_CODE -> words("Character 6 changed from ${d.code[5]} to ${d.heardCode[5]}. Repeat the code.",
                            "छठी जगह पर ${d.code[5]} की जगह ${d.heardCode[5]} है। कोड दोहराएँ।",
                            "ఆరో స్థానంలో ${d.code[5]} బదులు ${d.heardCode[5]} ఉంది. కోడ్ మళ్లీ చెప్పండి.")
                        else -> words("Right code, opposite direction. Repeat toward $toward.",
                            "कोड सही है, दिशा उलटी है। फिर कहें, $toward की ओर।",
                            "కోడ్ సరైనదే, కానీ దిశ వ్యతిరేకం. $toward వైపు అని మళ్లీ చెప్పండి.")
                    })
                }
                Action(if (index == 2) words("Play again", "फिर खेलें", "మళ్లీ ఆడండి") + "   ·   $score / 3"
                    else words("Next report", "अगली रिपोर्ट", "తదుపరి నివేదిక"), primary = true) {
                    picked = null
                    if (index == 2) { score = 0; order = (0..2).shuffled().toIntArray(); index = 0 } else index++
                }
            }
            Action(words("Back to practice", "अभ्यास पर लौटें", "సాధనకు తిరిగి వెళ్లండి"), onClick = onExit)
        }
    }
}

@Composable
private fun ReadbackCode(code: String, expected: String? = null) {
    val displayed = buildAnnotatedString {
        code.forEachIndexed { i, symbol ->
            if (i == 5) append(' ')
            if (expected != null && expected[i] != symbol) {
                withStyle(SpanStyle(color = SaakshiBlack, background = SaakshiYellow)) { append(symbol) }
            } else append(symbol)
        }
    }
    Text(displayed, Modifier.clearAndSetSemantics { contentDescription = code.toList().joinToString(" ") },
        fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.headlineSmall, color = SaakshiWhite)
}
