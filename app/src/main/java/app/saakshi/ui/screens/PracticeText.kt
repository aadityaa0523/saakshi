package app.saakshi.ui.screens

import app.saakshi.core.AppLanguage
import app.saakshi.core.Practice
import app.saakshi.core.RoadDrill
import app.saakshi.core.words

/** Keep the outcome independent of the language chosen after the replay. */
internal enum class PracticeResult {
    TRACE_UNAVAILABLE, STOPPED, CANCELLED, COMPLETE, NO_ALERT;

    fun message(lang: AppLanguage, scenario: Practice) = with(lang) {
        when (this@PracticeResult) {
            TRACE_UNAVAILABLE -> words("Trace unavailable. Try again after reinstalling.",
                "अभ्यास का डेटा नहीं मिला। ऐप दोबारा इंस्टॉल करके फिर कोशिश करें।",
                "సాధనకు అవసరమైన డేటా లేదు. యాప్ మళ్లీ ఇన్‌స్టాల్ చేసి ప్రయత్నించండి.")
            STOPPED -> words("Drill stopped.", "अभ्यास रोक दिया गया।", "సాధన ఆగింది.")
            CANCELLED -> words("Cancelled • No contacts were alerted.",
                "रद्द किया गया • किसी को अलर्ट नहीं भेजा गया।", "రద్దయింది • ఎవరికీ హెచ్చరిక పంపలేదు.")
            COMPLETE -> words("Practice complete.", "अभ्यास पूरा हुआ।", "సాధన పూర్తయింది.")
            NO_ALERT -> words("No alert", "अलर्ट नहीं आया", "హెచ్చరిక రాలేదు") + " • " + scenario.description(lang)
        }
    }
}

internal fun Practice.title(lang: AppLanguage) = when (this) {
    Practice.IMPACT -> lang.words(label, "संभावित दुर्घटना", "ప్రమాద సూచన")
    Practice.POTHOLE -> lang.words(label, "सड़क पर गड्ढा", "రోడ్డుపై గుంత")
    Practice.DROP -> lang.words(label, "फ़ोन गिरा", "ఫోన్ పడింది")
    Practice.BRAKE -> lang.words(label, "अचानक ब्रेक", "ఒక్కసారిగా బ్రేక్")
    Practice.LOSS -> lang.words(label, "GPS सिग्नल गया", "GPS సిగ్నల్ పోయింది")
    Practice.MOVEMENT -> lang.words(label, "सवार फिर चला", "మళ్లీ కదిలిన రైడర్")
}

internal fun Practice.description(lang: AppLanguage) = when (this) {
    Practice.IMPACT -> lang.words(explanation, "चलते वाहन को टक्कर लगती है। वह अचानक रुकता है और 10 सेकंड स्थिर रहता है।",
        "ప్రయాణంలో ఢీకొన్న వాహనం వెంటనే ఆగి 10 సెకన్ల పాటు కదలదు.")
    Practice.POTHOLE -> lang.words(explanation, "तेज़ झटके के बाद भी सवार चलता रहता है।",
        "గట్టి కుదుపు తర్వాత కూడా రైడర్ ముందుకు వెళ్తారు.")
    Practice.DROP -> lang.words(explanation, "पैदल चलते समय फ़ोन ज़मीन पर गिरता है।",
        "నడుస్తున్నప్పుడు ఫోన్ నేలపై పడుతుంది.")
    Practice.BRAKE -> lang.words(explanation, "सवार बिना टक्कर के अचानक रुकता है।",
        "దేనినీ ఢీకొనకుండానే రైడర్ ఒక్కసారిగా ఆగిపోతారు.")
    Practice.LOSS -> lang.words(explanation, "गति का पता नहीं चलता। इससे वाहन रुकने की पुष्टि नहीं होती।",
        "వేగం తెలియడం లేదు. వాహనం ఆగిందని నిర్ధారించలేం.")
    Practice.MOVEMENT -> lang.words(explanation, "स्थिरता की जाँच पूरी होने से पहले सवार फिर चलने लगता है।",
        "వాహనం నిలిచిందో లేదో చూసేలోపే రైడర్ మళ్లీ కదులుతారు.")
}

/** Only translate the fictional examples, never a witness's input. */
internal fun AppLanguage.practicePlace(name: String) = when (name) {
    RoadDrill.TOWARD -> words(name, "बेंगलुरु", "బెంగళూరు")
    RoadDrill.OTHER_SIDE -> words(name, "हैदराबाद", "హైదరాబాద్")
    RoadDrill.LANDMARK -> words(name, "लेक गेट 7", "లేక్ గేట్ 7")
    "Exit 24" -> words(name, "निकास 24", "నిష్క్రమణ 24")
    "Pillar 61" -> words(name, "खंभा 61", "స్తంభం 61")
    else -> name
}
