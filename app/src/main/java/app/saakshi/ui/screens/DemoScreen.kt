package app.saakshi.ui.screens

import androidx.activity.compose.BackHandler
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import app.saakshi.core.*
import app.saakshi.service.RescueController
import app.saakshi.service.RescueSnapshot
import app.saakshi.ui.theme.*
import kotlinx.coroutines.delay
import java.util.Locale

/** A navigation-scoped rehearsal survives rotation but never acquires live service callbacks. */
class PracticeSession : ViewModel() {
    val controller = RescueController()
    var running by mutableStateOf(false)
        private set
    internal var result by mutableStateOf<PracticeResult?>(null)
    var speedUnavailable by mutableStateOf(false)
        private set
    var progress by mutableFloatStateOf(0f)
        private set
    private var playback: Job? = null

    internal fun reset(outcome: PracticeResult) {
        playback?.cancel()
        playback = null
        running = false
        when (controller.snapshot.value.state) {
            RescueState.COUNTDOWN -> controller.cancelRescue()
            RescueState.RESCUE -> controller.closeIncident()
            else -> Unit
        }
        controller.stopRide()
        controller.resetSession()
        progress = 0f
        speedUnavailable = false
        result = outcome
    }

    fun runDrill(selection: Practice, trace: List<CrashSample>) {
        if (running) return
        val samples = selection.samples(trace)
        if (samples.isEmpty()) { reset(PracticeResult.TRACE_UNAVAILABLE); return }
        result = null
        running = true
        controller.startRide()
        playback = viewModelScope.launch {
            val offset = System.currentTimeMillis() - samples.last().timestampMs
            for ((index, sample) in samples.withIndex()) {
                speedUnavailable = !sample.speedMps.isFinite()
                controller.onCrashSample(sample.copy(timestampMs = offset + sample.timestampMs), RoadDrill.LAT, RoadDrill.LON)
                progress = (index + 1f) / samples.size
                if (controller.snapshot.value.state == RescueState.COUNTDOWN) break
                delay(90)
            }
            if (controller.snapshot.value.state != RescueState.COUNTDOWN) {
                reset(PracticeResult.NO_ALERT)
                return@launch
            }
            while (controller.snapshot.value.state == RescueState.COUNTDOWN) {
                delay(1_000)
                controller.tickCountdown()
            }
        }
    }
}

@Composable
fun DemoScreen(
    onBack: () -> Unit,
    session: PracticeSession = viewModel(),
    initialLanguage: AppLanguage = AppLanguage.ENGLISH,
) = with(session) {
    val context = LocalContext.current
    val snapshot by controller.snapshot.collectAsState()
    val trace = remember {
        runCatching { context.assets.open("traces/crash_01.csv").bufferedReader().useLines {
            CrashTraceCsvParser.parseLines(it)
        } }.getOrDefault(emptyList())
    }
    var selection by rememberSaveable { mutableStateOf(Practice.IMPACT) }
    var language by rememberSaveable { mutableStateOf(initialLanguage) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var photoDrill by rememberSaveable { mutableStateOf(false) }
    var challenge by rememberSaveable { mutableStateOf(false) }
    var faceDrill by rememberSaveable { mutableStateOf<Long?>(null) }
    var flyoverDrill by rememberSaveable { mutableStateOf(false) }
    if (faceDrill != null && !running) {
        BackHandler { faceDrill = null }
        RelayScreen(
            snapshot = RescueSnapshot(crashTimestampMs = requireNotNull(faceDrill)),
            language = language, onLanguage = { language = it }, onDial = null,
            onExit = { faceDrill = null }, faceDrill = !flyoverDrill, flyoverDrill = flyoverDrill,
        )
        return@with
    }
    if (photoDrill) {
        PhotoDrill(language) { photoDrill = false }
        return@with
    }
    if (challenge) {
        RepeatScreen(language) { challenge = false }
        return@with
    }
    BackHandler(running || snapshot.state != RescueState.IDLE) { reset(PracticeResult.STOPPED) }
    when (snapshot.state) {
        RescueState.COUNTDOWN -> CountdownScreen(snapshot, language, true,
            onCancel = { reset(PracticeResult.CANCELLED) }, onHelp = { controller.onCountdownExpired(requestedEarly = true) })
        RescueState.RESCUE -> RelayScreen(snapshot, language, { language = it }, null, { reset(PracticeResult.COMPLETE) })
        else -> with(language) {
            key(running) {
                PhonePage {
                    SaakshiHeader {
                        Kicker(words("PRACTICE  /  OFFLINE", "अभ्यास  /  ऑफ़लाइन", "సాధన  /  ఆఫ్‌లైన్"))
                    }
                    if (!running) Languages(language) { language = it }
                    if (running) {
                        Note(words("Simulation only. No calls or messages.", "केवल अभ्यास। कोई कॉल या संदेश नहीं।", "సాధన మాత్రమే. కాల్స్ లేదా సందేశాలు లేవు."))
                        Panel {
                            Kicker(if (snapshot.state == RescueState.SUSPECTED)
                                words("CHECKING STILLNESS", "स्थिरता की जाँच", "కదలిక ఆగిందో చూస్తోంది")
                            else words("REPLAYING MOTION", "सफ़र का रीप्ले", "ప్రయాణాన్ని మళ్లీ చూపుతోంది"))
                            Text(selection.title(language), color = SaakshiWhite, style = MaterialTheme.typography.titleLarge)
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                            Note(if (speedUnavailable) words("GPS unavailable", "GPS उपलब्ध नहीं है", "GPS అందుబాటులో లేదు") else
                                String.format(Locale.US, "%.0f km/h    ·    %.1f g", snapshot.currentSpeedMps * 3.6, snapshot.currentAccelG))
                            Action(words("Stop drill", "अभ्यास रोकें", "సాధన ఆపండి")) { reset(PracticeResult.STOPPED) }
                        }
                    } else {
                        result?.let { outcome ->
                            Panel {
                                Text(outcome.message(language, selection), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                    color = if (outcome == PracticeResult.TRACE_UNAVAILABLE) SaakshiYellow else SaakshiSuccessGreen)
                            }
                        }
                        Surface(Modifier.fillMaxWidth(), color = SaakshiSurface,
                            border = BorderStroke(1.dp, SaakshiRule), shape = RoundedCornerShape(18.dp)) {
                            Column {
                                NightRide(words("Crash drill", "दुर्घटना का अभ्यास", "ప్రమాద సాధన"),
                                    words("No calls or messages", "कॉल या संदेश नहीं", "కాల్స్, సందేశాలు లేవు"))
                                Column(Modifier.padding(horizontal = 14.dp).padding(bottom = 14.dp)) {
                                    Surface(onClick = { choosing = !choosing }, color = SaakshiSurface,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp).semantics {
                                            stateDescription = if (choosing) words("Expanded", "खुला", "తెరిచి ఉంది")
                                                else words("Collapsed", "बंद", "మూసి ఉంది")
                                        }) {
                                        Row(verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            RoadGlyph(RoadIcon.PULSE)
                                            Column(Modifier.weight(1f)) {
                                                Text(words("Scenario", "स्थिति", "సందర్భం"), color = SaakshiMutedText,
                                                    fontSize = 12.sp, lineHeight = 16.sp)
                                                Text(selection.title(language), color = SaakshiWhite, fontSize = 17.sp,
                                                    lineHeight = 22.sp, fontWeight = FontWeight.Bold)
                                            }
                                            RoadGlyph(if (choosing) RoadIcon.UP else RoadIcon.DOWN, Modifier.size(19.dp), SaakshiWhite)
                                        }
                                    }
                                    if (choosing) {
                                        ScenarioChoices(selection, language) {
                                            selection = it
                                            result = null
                                            choosing = false
                                        }
                                        Spacer(Modifier.height(12.dp))
                                    }
                                    Button(onClick = { choosing = false; runDrill(selection, trace) },
                                        shape = RoundedCornerShape(11.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 55.dp)) {
                                        RoadGlyph(RoadIcon.PLAY, Modifier.size(19.dp), SaakshiBlack)
                                        Spacer(Modifier.width(9.dp))
                                        Text(words("Run this drill", "अभ्यास शुरू करें", "సాధన మొదలుపెట్టండి"),
                                            fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Kicker(words("PRACTICE TOOLS", "अभ्यास के साधन", "సాధన పరికరాలు"), SaakshiMutedText)
                            HorizontalDivider(Modifier.weight(1f), color = SaakshiRule)
                        }
                        RoadOption(RoadIcon.TALK, faceTitle(),
                            words("Two languages, one phone", "दो भाषाएँ, एक फ़ोन", "రెండు భాషలు, ఒక ఫోన్")) {
                            flyoverDrill = false
                            faceDrill = System.currentTimeMillis()
                        }
                        RoadOption(RoadIcon.ROUTE, flyoverTitle(),
                            words("Same pin, two roads", "एक पिन, दो सड़कें", "ఒకే పిన్, రెండు రోడ్లు")) {
                            flyoverDrill = true
                            faceDrill = System.currentTimeMillis()
                        }
                        RoadOption(RoadIcon.SIGN, words("Read a real sign", "असली बोर्ड पढ़ें", "నిజమైన బోర్డు చదవండి"),
                            words("8 photos · English and Hindi", "8 तस्वीरें · अंग्रेज़ी और हिंदी", "8 ఫోటోలు · ఇంగ్లీష్, హిందీ")) {
                            photoDrill = true
                        }
                        RoadOption(RoadIcon.ROUTE, words("Catch the mistake  ·  3 reports", "गलती पकड़ें  ·  3 रिपोर्ट", "తప్పు గుర్తించండి  ·  3 నివేదికలు")) {
                            challenge = true
                        }
                        Note(words("No real contacts, siren or saved records.", "कोई संपर्क, सायरन या सहेजा गया रिकॉर्ड नहीं।",
                            "పరిచయాలు, సైరన్ లేదా సేవ్ చేసిన రికార్డులు లేవు."))
                        Note(words("Uses the default 4 g threshold and accelerated playback. Synthetic results do not establish real-world accuracy.",
                            "इस तेज़ रीप्ले में डिफ़ॉल्ट सीमा 4 g है। अभ्यास के नतीजों से असली सफ़र की सटीकता साबित नहीं होती।",
                            "ఈ వేగవంతమైన రీప్లేలో డిఫాల్ట్ పరిమితి 4 g. ఈ సాధనతో అసలు ప్రయాణంలో కచ్చితత్వం నిర్ధారణ కాదు."))
                        Action(words("Back to ride", "सफ़र पर लौटें", "ప్రయాణానికి తిరిగి వెళ్లండి"), onClick = onBack)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScenarioChoices(selection: Practice, language: AppLanguage, onPick: (Practice) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth < 290.dp * LocalDensity.current.fontScale) 1 else 2
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Note(selection.description(language))
            Practice.entries.chunked(columns).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { item ->
                        val active = item == selection
                        Action(item.title(language), Modifier.weight(1f).fillMaxHeight().semantics { selected = active },
                            primary = active) {
                            onPick(item)
                        }
                    }
                }
            }
        }
    }
}
