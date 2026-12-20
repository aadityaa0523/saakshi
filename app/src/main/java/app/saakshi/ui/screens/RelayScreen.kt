package app.saakshi.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.saakshi.core.*
import app.saakshi.service.RescueSnapshot
import app.saakshi.ui.theme.*

@Composable
fun CountdownScreen(
    snapshot: RescueSnapshot, language: AppLanguage, practice: Boolean,
    onCancel: () -> Unit, onHelp: () -> Unit,
) = with(language) {
    PhonePage {
        Kicker(if (practice) words("PRACTICE  /  NO ALERTS", "अभ्यास  /  कोई अलर्ट नहीं", "సాధన  /  హెచ్చరికలు వెళ్లవు")
            else words("POSSIBLE CRASH", "संभावित दुर्घटना", "ప్రమాద సూచన"))
        Text(words("Are you okay?", "क्या आप ठीक हैं?", "మీరు క్షేమంగా ఉన్నారా?"),
            style = MaterialTheme.typography.headlineLarge, color = SaakshiWhite)
        Text("${snapshot.countdownSecondsRemaining} s", Modifier.semantics {
            if (snapshot.countdownSecondsRemaining % 10 == 0) liveRegion = LiveRegionMode.Polite
        }, style = MaterialTheme.typography.displayLarge,
            color = SaakshiYellow)
        LinearProgressIndicator(progress = { snapshot.countdownSecondsRemaining / 30f },
            modifier = Modifier.fillMaxWidth().height(8.dp))
        Action(words("I’m okay · Cancel", "मैं ठीक हूँ · रद्द करें", "నేను బాగున్నాను · ఆపండి"), primary = true, onClick = onCancel)
        Action(if (practice) words("Skip to practice handoff", "अभ्यास कार्ड खोलें", "సాధన కార్డు తెరవండి")
            else words("Get help now", "अभी मदद लें", "ఇప్పుడే సహాయం కావాలి"), onClick = onHelp)
        Note(if (practice) words("Simulation only. No calls, siren or messages.",
            "केवल अभ्यास है। कॉल, सायरन और संदेश बंद हैं।",
            "ఇది సాధన మాత్రమే. కాల్, సైరన్, సందేశాలు ఉండవు.") else words(
            "When time runs out the siren and guide start. Saved contacts may receive an SMS. Call 112 yourself.",
            "समय पूरा होते ही सायरन और गाइड शुरू होंगे। संपर्कों को SMS जा सकता है। 112 पर खुद कॉल करें।",
            "సమయం ముగిశాక సైరన్, గైడ్ మొదలవుతాయి. పరిచయాలకు SMS వెళ్లవచ్చు. 112కి మీరే కాల్ చేయండి."))
    }
}

@Composable
private fun Question(label: String, language: AppLanguage, value: Observation, onChange: (Observation) -> Unit) {
    Text(label, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = SaakshiWhite)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(Observation.YES, Observation.NO, Observation.UNKNOWN).forEach { answer ->
            Action(answer.label(language), Modifier.weight(1f).semantics {
                contentDescription = label + " " + answer.label(language)
                selected = value == answer
            }, primary = value == answer) { onChange(answer) }
        }
    }
}

private enum class Page { CARD, SIGN, ROAD, REPORT, QR, GUIDE, RECORD, CALLER, FACE, FLYOVER }

/** Practice has no dialler callback. Witness mode never receives a rider profile or service. */
@Composable
fun RelayScreen(
    snapshot: RescueSnapshot, language: AppLanguage, onLanguage: (AppLanguage) -> Unit,
    onDial: (() -> Boolean)?, onExit: () -> Unit, witness: Boolean = false,
    controls: @Composable () -> Unit = {}, guide: @Composable () -> Unit = {},
    records: @Composable () -> Unit = {}, faceDrill: Boolean = false,
    witnessAccuracyMeters: Float? = null,
    flyoverDrill: Boolean = false,
) = with(language) {
    val practice = onDial == null
    val id = snapshot.crashTimestampMs
    var responds by rememberSaveable(id) { mutableStateOf(Observation.UNKNOWN) }
    var breathing by rememberSaveable(id) { mutableStateOf(Observation.UNKNOWN) }
    var connected by rememberSaveable(id) { mutableStateOf(Observation.UNKNOWN) }
    var caller by rememberSaveable(id) { mutableStateOf(Caller.UNKNOWN) }
    var people by rememberSaveable(id) { mutableStateOf(People.UNKNOWN) }
    var risks by rememberSaveable(id) { mutableIntStateOf(0) }
    val scene = Scene(people, Risk.entries.filter { risks and (1 shl it.ordinal) != 0 }.toSet(), caller)
    // Only the isolated shortcut may seed a fictional landmark. Never populate a live report.
    val example = practice && (faceDrill || flyoverDrill)
    var landmark by rememberSaveable(id) { mutableStateOf(if (example) RoadDrill.LANDMARK else null) }
    var toward by rememberSaveable(id) { mutableStateOf(if (example) RoadDrill.TOWARD else null) }
    var page by rememberSaveable(id) { mutableStateOf(when {
        practice && flyoverDrill -> Page.FLYOVER
        example -> Page.FACE
        else -> Page.CARD
    }) }
    var flyover by rememberSaveable(id) { mutableStateOf(FlyoverReport.UNCHECKED) }
    var exchange by rememberSaveable(id) { mutableStateOf<CallExchange?>(null) }
    var openedDialler by rememberSaveable(id) { mutableStateOf(false) }
    var dialNotice by rememberSaveable(id) { mutableStateOf(false) }
    var simulateLoss by rememberSaveable(id) { mutableStateOf(false) }
    val omitPosition = practice && simulateLoss
    val relay = Relay(id, snapshot.crashLat.takeUnless { omitPosition }, snapshot.crashLon.takeUnless { omitPosition }, responds, breathing, connected,
        practice, landmark, witness, toward, scene,
        witnessAccuracyMeters = witnessAccuracyMeters.takeIf { witness && !omitPosition && snapshot.crashLat != null && snapshot.crashLon != null },
        flyover = flyover)
    val message = relay.summary(language)
    val card = words("Back to 112 card", "112 कार्ड पर वापस जाएँ", "112 కార్డుకు తిరిగి వెళ్లండి")
    if (page == Page.FACE) {
        val shown = exchange ?: CallExchange.resume(relay)
        FaceToFaceScreen(relay, language, onLanguage, onDial, shown, onChange = { next ->
            // Ignore a stale reply from the other half after the witness has moved on.
            if ((exchange ?: CallExchange.resume(relay)) == shown) exchange = next
        }, onWithdraw = {
            if (shown.phase == CallPhase.REACHED && connected == Observation.YES && (exchange ?: CallExchange.resume(relay)) == shown) {
                connected = Observation.UNKNOWN
                caller = Caller.UNKNOWN
                exchange = null
                openedDialler = false
            }
        }) { reported ->
            openedDialler = false
            caller = reported.scene.caller
            connected = reported.connected
            page = Page.CARD
        }
        return@with
    }
    BackHandler(page != Page.CARD) { page = Page.CARD }
    key(page) {
        PhonePage {
            Kicker(if (practice) words("PRACTICE  /  NO REAL CALLS", "अभ्यास  /  कॉल नहीं होगी", "సాధన  /  కాల్ వెళ్లదు")
                else words("ROADSIDE HELP", "सड़क पर सहायता", "రోడ్డు సహాయం"))
            if (page == Page.CARD) {
                Languages(language, onLanguage)
                Text(words("Stay clear of traffic.", "ट्रैफ़िक से दूर रहें।", "ట్రాఫిక్‌కు దూరంగా ఉండండి."),
                    style = MaterialTheme.typography.headlineMedium, color = SaakshiWhite)
                Note(if (practice) words("Rehearse the call. Try reading a sample sign, then share a practice QR.",
                    "बातचीत का अभ्यास करें। नमूना बोर्ड पढ़ें और अभ्यास का QR दिखाएँ।",
                    "కాల్ సాధన చేయండి. నమూనా బోర్డు చదివి, సాధన QR చూపించండి.")
                    else words("Call 112 from safety. Press Call in the dialler. Follow the operator.",
                        "सुरक्षित जगह से 112 मिलाएँ। डायलर में कॉल दबाएँ। ऑपरेटर की बात मानें।",
                        "సురక్షిత ప్రదేశం నుంచి 112కి కాల్ చేయండి. డయలర్‌లో కాల్ నొక్కండి. ఆపరేటర్ సూచనలు పాటించండి."))
            }
            if (onDial != null) {
                Action(diallerLabel(), primary = true) {
                    openedDialler = onDial()
                    dialNotice = !openedDialler
                }
                if (openedDialler) Note(diallerReminder(), SaakshiYellow)
                if (dialNotice) Note(words("Dial 112 on another phone.", "दूसरे फ़ोन से 112 मिलाएँ।", "మరో ఫోన్‌లో 112కి కాల్ చేయండి."), SaakshiYellow)
            }
            if (page != Page.CARD) Action(card) { page = Page.CARD }
            when (page) {
                Page.CARD -> {
                    RoadOption(RoadIcon.TALK, faceTitle() + words("  ·  Tap to reply", "  ·  छूकर जवाब दें", "  ·  తాకి స్పందించండి")) { page = Page.FACE }
                    exchange?.let { RecentReplies(it, language) }
                    RoadOption(RoadIcon.WITNESS, words("Show a caller  ·  Can’t speak?", "कॉलर को दिखाएँ  ·  बोल नहीं सकते?", "కాల్ చేసేవారికి చూపండి  ·  మాట్లాడలేరా?")) { page = Page.CALLER }
                    if (!practice && (scene.caller != Caller.UNKNOWN || connected != Observation.UNKNOWN))
                        Note(relay.callerPrompt(language), SaakshiYellow)
                    if (!practice) controls()
                    RoadOption(RoadIcon.ROUTE, flyoverTitle(), flyover.line(language)
                        ?: words("Two people check the crash level", "दो लोग दुर्घटना का स्तर जाँचें", "ప్రమాదం ఏ స్థాయిలో జరిగిందో ఇద్దరూ చూసుకోండి")) {
                        page = Page.FLYOVER
                    }
                    Panel {
                        Kicker(if (practice) words("PRACTISE READING ALOUD", "बोलकर अभ्यास करें", "పైకి చదివి సాధన చేయండి")
                            else words("READ THIS TO 112", "112 को यह बताएँ", "112కి ఇది చెప్పండి"))
                        Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            color = SaakshiWhite, style = MaterialTheme.typography.bodyLarge)
                        if (relay.digiPin == null) Note(words(
                            "No location code. Confirm a landmark and the traffic direction, then check what the caller heard.",
                            "स्थान का कोड नहीं है। निशानी और दिशा की पुष्टि करें और जाँचें कि कॉलर ने क्या सुना।",
                            "స్థలం కోడ్ లేదు. గుర్తు, ట్రాఫిక్ దిశ నిర్ధారించి, కాల్ చేసినవారు ఏమి విన్నారో చూడండి."),
                            SaakshiYellow)
                        else Note(words("GPS can be off. India Post’s DIGIPIN identifies a grid cell. Check which side of the road. Dispatch unconfirmed.",
                            "GPS गलत हो सकता है। DIGIPIN केवल स्थान का कोड है। सड़क की दिशा जाँचें। मदद की पुष्टि नहीं हुई है।",
                            "GPS తప్పవచ్చు. DIGIPIN స్థలానికి కోడ్ మాత్రమే. రహదారి దిశ చూడండి. సహాయం నిర్ధారణ కాలేదు."))
                        RoadOption(RoadIcon.ROUTE, words("Check road direction", "सड़क की दिशा जाँचें", "రోడ్డు దిశ చూడండి")) { page = Page.ROAD }
                        Action(if (practice && landmark == null) words("Try offline sign reader",
                            "ऑफ़लाइन बोर्ड पढ़ें", "ఆఫ్‌లైన్‌లో బోర్డు చదవండి") else
                            words("Road sign or landmark", "बोर्ड या निशानी", "బోర్డు లేదా గుర్తు"), primary = practice && landmark == null) { page = Page.SIGN }
                        Action(words("Caller, people & hazards", "कॉलर, लोग और खतरे", "కాల్, వ్యక్తులు, ప్రమాదాలు")) { page = Page.REPORT }
                        Action(words("Show handoff QR", "जानकारी का QR दिखाएँ", "వివరాల QR చూపండి"), primary = landmark != null) { page = Page.QR }
                        if (practice && snapshot.crashLat != null && snapshot.crashLon != null) {
                            Action(if (simulateLoss) words("Restore practice GPS", "अभ्यास में GPS बहाल करें", "సాధనలో GPS తిరిగి పొందండి")
                                else words("Practise without GPS", "GPS के बिना अभ्यास करें", "GPS లేకుండా సాధన చేయండి")) {
                                simulateLoss = !simulateLoss
                            }
                        }
                    }
                    Action(words("Open bystander guide", "सहायता गाइड खोलें", "సహాయ గైడ్ తెరవండి")) { page = Page.GUIDE }
                    if (!practice && !witness) {
                        Action(words("Private record", "निजी रिकॉर्ड", "వ్యక్తిగత రికార్డు")) { page = Page.RECORD }
                    }
                    Action(when {
                        practice -> words("Finish practice", "अभ्यास पूरा करें", "సాధన ముగించండి")
                        witness -> words("Close handoff", "जानकारी बंद करें", "వివరాలు మూసివేయండి")
                        else -> words("End alert", "अलर्ट बंद करें", "అలర్ట్ ముగించండి")
                    }, onClick = onExit)
                }
                Page.CALLER -> CallerScreen(language, onLanguage, relay, { page = Page.REPORT }, { page = Page.SIGN })
                Page.FACE -> Unit // Rendered outside the scrolling column so each person can scroll independently.
                Page.SIGN -> LandmarkEditor(language, practice, landmark) { landmark = it; page = Page.CARD }
                Page.ROAD -> RoadCheck(language, relay) { toward = it; page = Page.CARD }
                Page.FLYOVER -> FlyoverCheck(language, practice, flyover,
                    report = { flyover = it }, done = { page = Page.CARD })
                Page.QR -> HandoffQr(language, message, practice)
                Page.REPORT -> Panel {
                    Kicker(words("WHAT YOU KNOW", "आपने क्या देखा", "మీకు తెలిసినవి"))
                    SceneFields(language, scene) { next ->
                        if (next.caller != caller) {
                            if (connected != Observation.YES) connected = Observation.UNKNOWN
                            exchange = null
                        }
                        caller = next.caller
                        people = next.people
                        risks = next.risks.fold(0) { mask, risk -> mask or (1 shl risk.ordinal) }
                    }
                    var verifyContact by rememberSaveable(id, caller) { mutableStateOf(false) }
                    fun recordContact(answer: Observation) {
                        connected = answer
                        verifyContact = false
                        exchange = null
                        openedDialler = false
                    }
                    Question(words("Spoke to 112?", "112 से बात हुई?", "112తో మాట్లాడారా?"), language, connected) {
                        if (it == Observation.YES && connected != Observation.YES) verifyContact = true
                        else if (it != connected) recordContact(it)
                        else verifyContact = false
                    }
                    if (verifyContact) {
                        Note(words("Only confirm if someone spoke to a 112 operator. Ringing doesn’t count.",
                            "112 के ऑपरेटर से बात हुई हो तभी पुष्टि करें। घंटी बजना काफ़ी नहीं है।",
                            "112 ఆపరేటర్‌తో మాట్లాడితేనే నిర్ధారించండి. రింగ్ అయితే సరిపోదు."), SaakshiYellow)
                        Action(CallReply.CONFIRM_CONTACT.label(language)) { recordContact(Observation.YES) }
                        Action(CallReply.CORRECT.label(language)) { verifyContact = false }
                    }
                    Question(words("Rider responding?", "जवाब दे रहे हैं?", "స్పందిస్తున్నారా?"), language, responds) { responds = it }
                    Question(words("Breathing normally?", "साँस सामान्य है?", "శ్వాస సాధారణంగా ఉందా?"), language, breathing) { breathing = it }
                    Note(words("Tell 112 immediately about gasping, no response or uncertainty.",
                        "हाँफने, जवाब न देने या संदेह की बात 112 को तुरंत बताएँ।",
                        "గాలి కోసం తపించినా, స్పందించకపోయినా, సందేహం ఉన్నా వెంటనే 112కి చెప్పండి."))
                    Action(card, primary = true) { page = Page.CARD }
                }
                Page.GUIDE -> if (practice || witness) {
                    HelperQuestions(language, onLanguage) { page = Page.REPORT }
                } else guide()
                Page.RECORD -> if (!practice && !witness) records()
            }
        }
    }
}

/** A drill and a walk-up witness have no service, microphone, or rider profile. */
@Composable
private fun HelperQuestions(language: AppLanguage, onLanguage: (AppLanguage) -> Unit, report: () -> Unit) = with(language) {
    val assets = androidx.compose.ui.platform.LocalContext.current.assets
    val script = remember(assets) {
        runCatching {
            assets.open("script/v1.json").bufferedReader().use { ScriptEngine.fromJson(it.readText()) }
        }.getOrNull()
    }
    var chosen by rememberSaveable { mutableStateOf("approach_safely") }
    Languages(language, onLanguage)
    Kicker(words("BYSTANDER GUIDE", "सहायता गाइड", "సహాయ గైడ్"))
    Panel {
        Text(script?.lineById(chosen)?.textFor(language) ?: words(
            "Guide unavailable. Follow the 112 operator.",
            "गाइड उपलब्ध नहीं है। 112 के निर्देश मानें।",
            "గైడ్ అందుబాటులో లేదు. 112 సూచనలు పాటించండి."),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = SaakshiWhite, style = MaterialTheme.typography.titleLarge)
        Note(words("Fixed script · Prototype pending medical review",
            "तय पाठ · चिकित्सकीय समीक्षा बाकी है", "స్థిర పాఠం · వైద్య సమీక్ష పెండింగ్‌లో ఉంది"))
    }
    val topics = listOf(
        "approach_safely" to words("Where do I start?", "शुरू कैसे करूँ?", "ఎలా ప్రారంభించాలి?"),
        "breathing_unsure" to words("Unsure about breathing", "साँस का पता नहीं", "శ్వాస గురించి తెలియదు"),
        "intent_remove_helmet" to words("Remove the helmet?", "हेलमेट उतारूँ?", "హెల్మెట్ తీయాలా?"),
        "dont_move_neck" to words("Move the rider?", "घायल को हटाऊँ?", "రైడర్‌ను కదిలించాలా?"),
        "intent_give_water" to words("Give water?", "पानी दूँ?", "నీరు ఇవ్వాలా?"),
        "good_samaritan_law" to words("What about my privacy?", "मेरी गोपनीयता?", "నా గోప్యత గురించి?")
    )
    topics.forEach { (id, title) ->
        Action(title, enabled = id != chosen && script?.lineById(id) != null) { chosen = id }
    }
    Action(words("Update observations", "जानकारी बदलें", "వివరాలు మార్చండి"), primary = true, onClick = report)
}
