package app.saakshi.core

/** Authored phrases for the two roles. Names, places and free text are never machine translated. */
fun CallPhase.helperPrompt(lang: AppLanguage) = with(lang) {
    when (this@helperPrompt) {
        CallPhase.ASK -> words("Can you call 112?", "क्या आप 112 मिला सकते हैं?", "మీరు 112కి కాల్ చేయగలరా?")
        CallPhase.VOLUNTEERED -> words("Did you speak to 112?", "क्या 112 से बात हुई?", "112తో మాట్లాడారా?")
        CallPhase.CONFIRM -> words("An operator answered?", "ऑपरेटर ने जवाब दिया?", "ఆపరేటర్ స్పందించారా?")
        CallPhase.REACHED -> words("Contact reported", "बात होने की सूचना", "మాట్లాడినట్లు సమాచారం")
        CallPhase.DECLINED -> words("Someone else is needed.", "किसी और की मदद चाहिए।", "మరొకరి సహాయం కావాలి.")
        CallPhase.UNREACHABLE -> words("A new helper is needed.", "किसी और की मदद चाहिए।", "మరొకరి సహాయం కావాలి.")
        CallPhase.FAILED -> words("No answer reported", "बात नहीं हुई", "స్పందన లేదని సమాచారం")
    }
}

fun CallPhase.witnessPrompt(lang: AppLanguage) = with(lang) {
    when (this@witnessPrompt) {
        CallPhase.ASK -> words("Show the other half.", "दूसरा हिस्सा दिखाएँ।", "మరో భాగం చూపండి.")
        CallPhase.DECLINED -> words("They can’t call.", "वे कॉल नहीं कर सकते।", "వారు కాల్ చేయలేరు.")
        CallPhase.UNREACHABLE -> words("Lost touch with helper.", "सहायक से संपर्क टूट गया।", "సహాయకుడితో సంబంధం తెగింది.")
        CallPhase.FAILED -> words("No answer.", "बात नहीं हुई।", "స్పందన లేదు.")
        CallPhase.VOLUNTEERED -> words("They offered to call.", "वे कॉल करने को तैयार हैं।", "వారు కాల్ చేస్తామన్నారు.")
        CallPhase.CONFIRM -> words("Checking their reply…", "जवाब की पुष्टि बाकी है।", "నిర్ధారణ కోసం వేచి ఉన్నాం.")
        CallPhase.REACHED -> words("112 contact reported.", "112 से बात होने की सूचना है।", "112తో మాట్లాడినట్లు సమాచారం.")
    }
}

fun CallReply.label(lang: AppLanguage) = with(lang) {
    when (this@label) {
        CallReply.ACCEPT -> words("I can call", "हाँ, मैं तैयार हूँ", "నేను కాల్ చేయగలను")
        CallReply.DECLINE -> words("I can’t", "नहीं, असमर्थ हूँ", "నేను కాల్ చేయలేను")
        CallReply.CLAIM_CONTACT -> words("I spoke to 112", "बात हुई", "మాట్లాడాను")
        CallReply.NO_ANSWER -> words("No answer", "जवाब नहीं मिला", "స్పందన లేదు")
        CallReply.CONFIRM_CONTACT -> words("Confirm contact", "बात की पुष्टि", "నిర్ధారించండి")
        CallReply.CORRECT -> words("Change reply", "जवाब बदलें", "సమాధానం మార్చు")
        CallReply.LOST_TOUCH -> words("Helper left", "सहायक चले गए", "సహాయకుడు వెళ్లిపోయారు")
        CallReply.ASK_ANOTHER -> words("Ask another helper", "किसी और से पूछें", "మరొకరిని అడగండి")
    }
}

fun CallPhase.witnessHint(lang: AppLanguage, practice: Boolean): String = with(lang) {
    when (this@witnessHint) {
        CallPhase.ASK -> words("Let the helper pick a language and tap a reply. Flip their side if you’re facing each other.",
            "दूसरा व्यक्ति अपनी भाषा और जवाब चुने। आमने-सामने हों तो उनका हिस्सा घुमाएँ।",
            "అవతలి వ్యక్తి భాష, సమాధానం ఎంచుకోవచ్చు. ఎదురెదురుగా ఉంటే వారి వైపు తిప్పండి.")
        CallPhase.REACHED -> words("A person reported speaking to 112. Dispatch is unconfirmed.",
            "बात की जानकारी मिली है। मदद भेजने की पुष्टि नहीं।", "మాట్లాడినట్లు చెప్పారు. సహాయం పంపినట్లు నిర్ధారణ లేదు.")
        CallPhase.UNREACHABLE -> words("We don’t know if they got through. Ask someone else.",
            "बात हुई या नहीं, पता नहीं। किसी और से पूछें।", "కాల్ కలిసిందో తెలియదు. మరొకరిని అడగండి.")
        CallPhase.FAILED, CallPhase.DECLINED ->
            if (practice) words("Try a different helper in this drill.", "अभ्यास में किसी और से पूछें।", "సాధనలో మరొకరిని అడగండి.")
            else words("Ask someone else or retry 112 from safety.", "किसी और से पूछें या सुरक्षित जगह से फिर 112 मिलाएँ।",
                "మరొకరిని అడగండి లేదా సురక్షితంగా మళ్లీ 112కి కాల్ చేయండి.")
        else -> words("Contact is unconfirmed. A promise or a ringing phone is not an answer.",
            "बात की पुष्टि नहीं हुई। वादा या घंटी काफ़ी नहीं है।", "మాట్లాడినట్లు నిర్ధారణ లేదు. ఒప్పుకోవడం లేదా రింగ్ కావడం సరిపోదు.")
    }
}

// Deliberately change the position of the affirmative answer on the confirmation step.
fun CallPhase.replies() = when (this) {
    CallPhase.ASK -> listOf(CallReply.ACCEPT, CallReply.DECLINE)
    CallPhase.VOLUNTEERED -> listOf(CallReply.CLAIM_CONTACT, CallReply.NO_ANSWER, CallReply.LOST_TOUCH)
    CallPhase.CONFIRM -> listOf(CallReply.CORRECT, CallReply.CONFIRM_CONTACT, CallReply.LOST_TOUCH)
    CallPhase.REACHED -> listOf(CallReply.CORRECT)
    CallPhase.DECLINED, CallPhase.FAILED, CallPhase.UNREACHABLE -> listOf(CallReply.ASK_ANOTHER)
}

val CallReply.forWitness: Boolean get() = this == CallReply.ASK_ANOTHER || this == CallReply.LOST_TOUCH

fun AppLanguage.diallerLabel() = words("Open 112 dialler", "112 डायलर खोलें", "112 డయలర్ తెరవండి")

fun AppLanguage.diallerReminder() = words(
    "Opening the dialler doesn’t place a call. Press Call and report what happened.",
    "डायलर खोलने से कॉल नहीं होती। कॉल दबाएँ और नतीजा बताएँ।",
    "డయలర్ తెరిస్తే కాల్ వెళ్లదు. కాల్ నొక్కి ఏమైందో చెప్పండి.")
