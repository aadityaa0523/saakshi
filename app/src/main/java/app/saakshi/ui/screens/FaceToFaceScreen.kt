package app.saakshi.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saakshi.core.*
import app.saakshi.ui.theme.*

private val Paper = SaakshiYellow
private val Ink = SaakshiBlack

internal fun AppLanguage.faceTitle() = words("Face to face", "आमने-सामने", "ముఖాముఖి")

/** One shared phone. Each side owns its language. Only an explicit report changes call status. */
@Composable
internal fun FaceToFaceScreen(
    relay: Relay,
    language: AppLanguage,
    onLanguage: (AppLanguage) -> Unit,
    onDial: (() -> Boolean)?,
    exchange: CallExchange,
    onChange: (CallExchange) -> Unit,
    onWithdraw: () -> Unit,
    onClose: (Relay) -> Unit,
) {
    val id = relay.incidentMs
    val haptic = LocalHapticFeedback.current
    val phase = exchange.phase
    var helper by rememberSaveable(id) { mutableStateOf(
        if (language == AppLanguage.HINDI) AppLanguage.ENGLISH else AppLanguage.HINDI
    ) }
    var flipped by rememberSaveable(id) { mutableStateOf(false) }
    var failedDial by rememberSaveable(id) { mutableStateOf(false) }
    var diallerOpened by rememberSaveable(id) { mutableStateOf(false) }
    var withdrawing by rememberSaveable(id, phase) { mutableStateOf(false) }
    if (withdrawing && phase == CallPhase.REACHED && relay.connected == Observation.YES) {
        AlertDialog(onDismissRequest = { withdrawing = false },
            title = { Text(helper.words("Withdraw the contact report?", "बात होने की सूचना हटाएँ?", "కలిసినట్లు ఇచ్చిన సమాచారం తీసివేయాలా?")) },
            text = { Text(helper.words("Caller and 112 contact will both be marked unsure. This cannot cancel a call.",
                "कॉलर और 112 से बात दोनों अज्ञात हो जाएँगे। इससे कॉल रद्द नहीं होती।",
                "కాల్ చేసినవారు, 112తో మాట్లాడిన విషయం తెలియదని మారుతాయి. కాల్ రద్దు కాదు.")) },
            confirmButton = { TextButton(onClick = { withdrawing = false; onWithdraw() }) {
                Text(helper.words("Mark unsure", "अज्ञात रखें", "తెలియదని మార్చండి"))
            } },
            dismissButton = { TextButton(onClick = { withdrawing = false }) {
                Text(helper.words("Keep report", "रिपोर्ट रखें", "సమాచారం ఉంచండి"))
            } })
    }

    fun respond(reply: CallReply) {
        if (phase == CallPhase.REACHED && reply == CallReply.CORRECT && relay.connected == Observation.YES) {
            withdrawing = true
            return
        }
        val next = exchange.respond(reply)
        if (next == exchange) return
        diallerOpened = false
        onChange(next)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun close() {
        onClose(exchange.closeCard(relay))
    }

    BackHandler { close() }
    val upper: @Composable (Modifier) -> Unit = { modifier ->
        Half(modifier.rotate(if (flipped) 180f else 0f), true, helper, { helper = it }, relay.practice, phase) { compact ->
            HelperReply(helper, relay, phase, compact, ::respond)
        }
    }
    val lower: @Composable (Modifier) -> Unit = { modifier ->
        Half(modifier, false, language, onLanguage, relay.practice, phase) { compact ->
            WitnessReply(language, phase, exchange.closeCard(relay), compact, ::respond)
            RecentReplies(exchange, language)
        }
    }
    Column(Modifier.fillMaxSize().background(SaakshiBlack).safeDrawingPadding().padding(10.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            if (maxWidth > maxHeight) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    lower(Modifier.weight(1f).fillMaxHeight())
                    upper(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    upper(Modifier.weight(1.08f).fillMaxWidth())
                    lower(Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
        if (diallerOpened) Note(language.diallerReminder(), SaakshiYellow)
        if (failedDial) Note(language.words("Dialler unavailable. Ask for another phone.",
            "डायलर नहीं खुला। दूसरा फ़ोन माँगें।", "డయలర్ తెరవలేదు. మరో ఫోన్ అడగండి."), SaakshiYellow)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = ::close, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Text(language.words("Back to card", "कार्ड पर जाएँ", "కార్డుకు"), textAlign = TextAlign.Center)
            }
            Button(onClick = { flipped = !flipped }, modifier = Modifier.weight(1.18f).heightIn(min = 48.dp)
                .semantics { selected = flipped }, shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(6.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SaakshiSurfaceElevated, contentColor = SaakshiWhite)) {
                Text("↻  " + language.words("Flip helper", "ऊपर घुमाएँ", "తిప్పండి"), textAlign = TextAlign.Center)
            }
            if (!relay.practice && onDial != null) {
                Button(onClick = { diallerOpened = onDial(); failedDial = !diallerOpened }, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(4.dp)) {
                    Text(language.diallerLabel(), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** Scroll each side independently at high font scales. Keep the practice warning outside the scroll. */
@Composable
private fun Half(
    modifier: Modifier, isHelper: Boolean, lang: AppLanguage, choose: (AppLanguage) -> Unit,
    practice: Boolean, phase: CallPhase, content: @Composable (Boolean) -> Unit,
) = with(lang) {
    val ink = if (isHelper) Ink else SaakshiWhite
    val accent = if (isHelper) Ink else SaakshiYellow
    val role = if (isHelper) words("HELPER", "सहायक", "సహాయకుడు")
        else words("WITNESS", "गवाह", "సాక్షి")
    Surface(modifier.semantics { isTraversalGroup = true }, shape = RoundedCornerShape(18.dp),
        color = if (isHelper) Paper else SaakshiSurface, contentColor = ink) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < 300.dp || maxWidth < 325.dp
            val side = if (compact) 12.dp else 16.dp
            val inset = if (compact) 8.dp else 12.dp
            Column(Modifier.fillMaxSize().padding(horizontal = side, vertical = inset)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    RacingMark(accent)
                    Text(role, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, lineHeight = 16.sp)
                    if (practice) Text(words("DRILL • DO NOT CALL", "अभ्यास • कॉल न करें", "సాధన • కాల్ చేయవద్దు"),
                        Modifier.weight(1f), textAlign = TextAlign.End, color = ink, fontSize = 12.sp,
                        fontWeight = FontWeight.Bold, lineHeight = 16.sp)
                }
                key(phase, lang) {
                    val scroll = rememberScrollState()
                    Column(Modifier.fillMaxWidth().weight(1f).scrollCue(scroll, ink).verticalScroll(scroll),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppLanguage.entries.forEach { choice ->
                                val active = choice == lang
                                Surface(onClick = { choose(choice) }, shape = RoundedCornerShape(9.dp),
                                    color = if (active) accent else ink.copy(alpha = .08f),
                                    contentColor = if (active) SaakshiBlack else ink,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                                        selected = active
                                        contentDescription = role + ", " + choice.displayName
                                    }) {
                                    Box(Modifier.padding(3.dp), contentAlignment = Alignment.Center) {
                                        Text(choice.displayName.substringBefore(" ("), fontWeight = FontWeight.SemiBold,
                                            color = if (active && isHelper) Paper else if (active) SaakshiBlack else ink,
                                            fontSize = 15.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                        content(compact)
                    }
                }
            }
        }
    }
}

// Paint inside the side padding. Each participant can see which way their own panel scrolls.
private fun Modifier.scrollCue(state: ScrollState, ink: Color) = drawWithContent {
    drawContent()
    val range = state.maxValue
    if (range <= 0 || range == Int.MAX_VALUE || size.height < 24.dp.toPx()) return@drawWithContent
    val track = size.height - 10.dp.toPx()
    val thumb = (track * size.height / (size.height + range)).coerceIn(12.dp.toPx(), track)
    val x = size.width + 5.dp.toPx()
    val y = 5.dp.toPx() + (track - thumb) * state.value / range
    drawLine(ink.copy(alpha = .14f), Offset(x, 5.dp.toPx()), Offset(x, 5.dp.toPx() + track), 2.dp.toPx(), StrokeCap.Round)
    drawLine(ink.copy(alpha = .7f), Offset(x, y), Offset(x, y + thumb), 2.dp.toPx(), StrokeCap.Round)
}

@Composable
private fun Headline(text: String, compact: Boolean) {
    Text(text, Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
        fontWeight = FontWeight.Bold, fontSize = if (compact) 20.sp else 24.sp,
        lineHeight = if (compact) 24.sp else 28.sp, letterSpacing = (-0.35).sp)
}

@Composable
private fun Replies(yes: String, no: String, onYes: () -> Unit, onNo: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(yes to onYes, no to onNo).forEachIndexed { index, (label, click) ->
            Button(onClick = click, modifier = Modifier.weight(1f).heightIn(min = 54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (index == 0) Ink else Color.White,
                    contentColor = if (index == 0) Color.White else Ink),
                shape = RoundedCornerShape(11.dp), contentPadding = PaddingValues(8.dp)) {
                Text(label, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 21.sp)
            }
        }
    }
}

@Composable
private fun HelperReply(lang: AppLanguage, relay: Relay, phase: CallPhase, compact: Boolean, send: (CallReply) -> Unit) = with(lang) {
    Headline(phase.helperPrompt(lang), compact)
    val note = when (phase) {
        CallPhase.ASK -> if (relay.practice)
            words("Pretend there’s a crash. Tap a reply.", "दुर्घटना का अभ्यास है। जवाब चुनें।", "ప్రమాద సాధన. సమాధానం ఎంచుకోండి.")
        else words("Possible crash. Use your phone from safety.", "संभावित दुर्घटना। सुरक्षित जगह से अपना फ़ोन इस्तेमाल करें।",
            "ప్రమాదం జరిగి ఉండవచ్చు. సురక్షితంగా మీ ఫోన్ వాడండి.")
        CallPhase.VOLUNTEERED -> if (relay.practice)
            words("Simulate an outcome below.", "अभ्यास के लिए जवाब चुनें।", "సాధన కోసం ఫలితం ఎంచుకోండి.")
        else words("Call from safety. Press Call in the dialler.", "सुरक्षित जगह से डायलर में कॉल दबाएँ।", "సురక్షితంగా డయలర్‌లో కాల్ నొక్కండి.")
        CallPhase.CONFIRM -> words("Only confirm a conversation. Ringing doesn’t count.", "बात हुई हो तभी पुष्टि करें। घंटी बजना काफ़ी नहीं है।",
            "మాట్లాడితేనే నిర్ధారించండి. రింగ్ అయితే సరిపోదు.")
        CallPhase.REACHED -> words("Dispatch unconfirmed.", "मदद भेजने की पुष्टि नहीं।", "సహాయం పంపినట్లు నిర్ధారణ లేదు.")
        else -> null
    }
    if (note != null) Text(note)
    val replies = phase.replies().filterNot { it.forWitness }
    if (replies.size == 2) {
        val (first, second) = replies
        Replies(first.label(lang), second.label(lang), { send(first) }, { send(second) })
    } else if (phase == CallPhase.REACHED) {
        TextButton(onClick = { send(CallReply.CORRECT) }) { Text(CallReply.CORRECT.label(lang), color = Ink) }
    }
    if (phase == CallPhase.ASK || phase == CallPhase.VOLUNTEERED || phase == CallPhase.REACHED) {
        HorizontalDivider(color = Ink.copy(alpha = .2f))
        Text(relay.callBrief(lang).removePrefix(relay.callerPrompt(lang) + "\n"),
            fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun WitnessReply(lang: AppLanguage, phase: CallPhase, report: Relay, compact: Boolean, send: (CallReply) -> Unit) = with(lang) {
    val practice = report.practice
    Headline(phase.witnessPrompt(lang), compact)
    // Keep recovery above the explanatory paragraph on a short phone.
    phase.replies().filter { it.forWitness }.forEach { reply ->
        Action(reply.label(lang), primary = reply == CallReply.ASK_ANOTHER) { send(reply) }
    }
    Note(phase.witnessHint(lang, practice), SaakshiWhite)
    if (!practice && phase != CallPhase.REACHED)
        Note(words("If unsure, call 112 from safety now.", "संदेह हो तो सुरक्षित जगह से अभी 112 मिलाएँ।", "సందేహం ఉంటే సురక్షితంగా ఇప్పుడే 112కి కాల్ చేయండి."), SaakshiYellow)
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatusCell(words("Caller", "कॉलर", "కాల్ చేసేవారు"), report.scene.caller.label(lang),
            known = report.scene.caller != Caller.UNKNOWN)
        StatusCell(words("Spoke to 112?", "112 से बात हुई?", "112తో మాట్లాడారా?"),
            report.connected.label(lang), known = report.connected == Observation.YES)
    }
}

@Composable
private fun RowScope.StatusCell(label: String, value: String, known: Boolean) {
    Column(Modifier.weight(1f).background(SaakshiBlack, RoundedCornerShape(14.dp))
        .padding(12.dp).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = SaakshiMutedText, fontSize = 14.sp, lineHeight = 18.sp)
        Text(value, color = if (known) SaakshiSuccessGreen else SaakshiWhite,
            fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 21.sp)
    }
}

/** Keep earlier setbacks visible when a new helper takes over. No guessed attempts or identities. */
@Composable
internal fun RecentReplies(exchange: CallExchange, lang: AppLanguage) = with(lang) {
    if (exchange.unanswered == 0 && exchange.left == 0) return@with
    Row(Modifier.fillMaxWidth().background(SaakshiSurfaceElevated, RoundedCornerShape(16.dp))
        .padding(horizontal = 12.dp, vertical = 8.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(24.dp)) {
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
            drawCircle(SaakshiYellow, radius = size.minDimension * .43f, style = stroke)
            drawLine(SaakshiYellow, center, Offset(center.x, size.height * .23f), 2.dp.toPx())
            drawLine(SaakshiYellow, center, Offset(size.width * .7f, size.height * .62f), 2.dp.toPx())
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Text(words("Earlier replies", "पहले के जवाब", "మునుపటి జవాబులు"), color = SaakshiWhite,
                fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Note(listOfNotNull(
                exchange.unanswered.takeIf { it > 0 }?.let { CallReply.NO_ANSWER.label(lang) + " × " + it },
                exchange.left.takeIf { it > 0 }?.let { CallReply.LOST_TOUCH.label(lang) + " × " + it },
            ).joinToString("   ·   "), SaakshiYellow)
        }
    }
}
