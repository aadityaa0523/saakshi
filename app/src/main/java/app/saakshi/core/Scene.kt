package app.saakshi.core

/** Counts refer to the whole scene. Individual clinical observations always concern the rider. */
enum class People(val display: String) { UNKNOWN("?"), ONE("1"), TWO("2"), SEVERAL("3+") }
enum class Risk {
    TRAFFIC, FIRE, FUEL, TRAPPED;
    fun label(lang: AppLanguage): String = when (this) {
        TRAFFIC -> lang.words("Moving traffic", "चलता ट्रैफ़िक", "కదిలే ట్రాఫిక్")
        FIRE -> lang.words("Smoke or fire", "धुआँ या आग", "పొగ లేదా మంటలు")
        FUEL -> lang.words("Fuel spill", "ईंधन रिसाव", "ఇంధన లీక్")
        TRAPPED -> lang.words("Person trapped", "कोई फँसा है", "వ్యక్తి చిక్కుకున్నారు")
    }
}

enum class Caller {
    UNKNOWN, ME, OTHER;
    fun label(lang: AppLanguage): String = when (this) {
        ME -> lang.words("Me", "मैं", "నేను")
        OTHER -> lang.words("Another helper", "दूसरा सहायक", "మరొక సహాయకుడు")
        UNKNOWN -> Observation.UNKNOWN.label(lang)
    }
}

data class Scene(val people: People = People.UNKNOWN, val risks: Set<Risk> = emptySet(),
                 val caller: Caller = Caller.UNKNOWN) {
    fun facts(lang: AppLanguage): String = with(lang) {
        listOfNotNull(
            if (people != People.UNKNOWN) words("People involved", "लोग", "వ్యక్తులు") + " " + people.display else null,
            risks.takeIf { it.isNotEmpty() }?.sortedBy { it.ordinal }?.joinToString(", ") { it.label(lang) }
        ).joinToString(" · ")
    }
}

fun Relay.callerPrompt(lang: AppLanguage): String = with(lang) {
    when {
        practice -> words("Practice only. Do not call or send.", "अभ्यास। कॉल या संदेश न करें।", "సాధన మాత్రమే. కాల్ లేదా సందేశం వద్దు.")
        connected == Observation.YES -> words("112 contact reported. Follow the operator. Dispatch is unconfirmed.",
            "112 से बात की सूचना है। निर्देश मानें। मदद भेजने की पुष्टि नहीं है।",
            "112తో మాట్లాడినట్టు సమాచారం. సూచనలు పాటించండి. సహాయం నిర్ధారణ కాలేదు.")
        connected == Observation.NO -> words("No connection reported. Retry 112 from safety or ask someone with a working phone.",
            "बात नहीं हुई। सुरक्षित जगह से फिर 112 मिलाएँ या किसी और का फ़ोन लें।",
            "కాల్ కలవలేదు. సురక్షిత ప్రదేశం నుంచి 112కి మళ్లీ ప్రయత్నించండి లేదా మరొకరిని అడగండి.")
        scene.caller == Caller.OTHER -> words("Check that the other helper reached 112. If unsure, call from safety.",
            "पूछें कि दूसरे सहायक की 112 से बात हुई या नहीं। शक हो तो सुरक्षित जगह से कॉल करें।",
            "మరొకరు 112తో మాట్లాడారో అడగండి. సందేహం ఉంటే సురక్షితంగా కాల్ చేయండి.")
        else -> words("Please call 112 from safety. Ask for an ambulance.",
            "सुरक्षित जगह से 112 मिलाएँ। एम्बुलेंस माँगें।",
            "సురక్షిత ప్రదేశం నుంచి 112కి కాల్ చేయండి. అంబులెన్స్ అడగండి.")
    }
}

/** Minimal caller draft. No profile fields, raw OCR, URL, record ID or guessed locations. */
fun Relay.callBrief(lang: AppLanguage): String = with(lang) {
    val place = confirmedLandmark?.let(Landmark::clean)
    val direction = toward?.let(Landmark::clean)
    val lines = mutableListOf<String>()
    if (practice) lines += callerPrompt(lang)
    place?.let { lines += it }
    flyover.line(lang)?.let(lines::add)
    direction?.let { lines += words("Toward $it", "$it की ओर", "$it వైపు") }
    location?.let {
        lines += (if (witness) words("Helper GPS", "सहायक का GPS", "సహాయకుడి GPS") else "GPS") + " " + it +
            if (witness) accuracyLabel(lang) else ""
    }
    if (location == null && place == null)
        lines += words("Describe the location.", "जगह बताएँ।", "ప్రదేశం చెప్పండి.")
    lines += words("Possible two-wheeler crash. Ambulance needed.",
        "संभावित दोपहिया दुर्घटना। एम्बुलेंस चाहिए।", "ద్విచక్ర వాహన ప్రమాదం జరిగి ఉండవచ్చు. అంబులెన్స్ కావాలి.")
    scene.facts(lang).takeIf { it.isNotEmpty() }?.let(lines::add)
    if (responds != Observation.UNKNOWN)
        lines += words("Rider responding?", "सवार जवाब दे रहे हैं?", "రైడర్ స్పందిస్తున్నారా?") + " " + responds.label(lang)
    if (breathing != Observation.UNKNOWN)
        lines += words("Rider breathing normally?", "सवार की साँस सामान्य है?", "రైడర్ శ్వాస సాధారణంగా ఉందా?") + " " + breathing.label(lang)
    digiPin?.let { lines += "DIGIPIN " + it }
    lines.joinToString("\n")
}

fun Relay.canDraftSms(): Boolean = !practice && (location != null || confirmedLandmark?.let(Landmark::clean) != null)
