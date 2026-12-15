package app.saakshi.core

enum class RescueVoiceIntent(val scriptLineId: String?) {
    I_AM_OKAY(null),
    GIVE_WATER("intent_give_water"),
    IS_ALIVE("intent_is_alive"),
    REMOVE_HELMET("intent_remove_helmet"),
    CALL_AMBULANCE("intent_call_ambulance"),
    WHICH_HOSPITAL("intent_which_hospital"),
    UNKNOWN(null),
}

/**
 * Pure Kotlin multilingual intent mapper for transcribed speech (en, hi, te).
 * Maps recognized speech to fixed script line IDs or rider cancellation.
 */
object SpeechIntentClassifier {

    fun classify(transcript: String): RescueVoiceIntent {
        val text = transcript.trim().lowercase()
        if (text.isBlank()) return RescueVoiceIntent.UNKNOWN

        // Rider cancellation (English, Hindi, Telugu + common transliterations)
        if (containsAny(
                text,
                "i am okay", "i'm okay", "im okay", "i am fine", "stop alarm", "cancel rescue",
                "मैं ठीक", "ठीक हूँ", "ठीक हूं", "main theek", "theek hoon",
                "నేను బాగున్నాను", "బాగున్నాను", "nenu bagunnanu", "bagunnanu",
            )
        ) {
            return RescueVoiceIntent.I_AM_OKAY
        }

        // Give water / food
        if (containsAny(
                text,
                "water", "drink", "thirsty", "food",
                "पानी", "जल", "पीने", "paani", "pani",
                "నీరు", "నీళ్ళు", "మంచినీళ్ళు", "neellu", "neeru",
            )
        ) {
            return RescueVoiceIntent.GIVE_WATER
        }

        // Helmet removal
        if (containsAny(
                text,
                "helmet", "remove helmet", "take off helmet",
                "हेलमेट", "हटा", "उतार",
                "హెల్మెట్", "తీయాలా", "తీసేయాలా",
            )
        ) {
            return RescueVoiceIntent.REMOVE_HELMET
        }

        // Ambulance / 112
        if (containsAny(
                text,
                "ambulance", "112", "108", "call", "emergency",
                "एम्बुलेंस", "कॉल", "मदद",
                "అంబులెన్స్", "కాల్", "ఫోన్",
            )
        ) {
            return RescueVoiceIntent.CALL_AMBULANCE
        }

        // Hospital
        if (containsAny(
                text,
                "hospital", "clinic", "where to take", "nearest",
                "अस्पताल", "हॉस्पिटल", "कहाँ ले",
                "ఆసుపత్రి", "హాస్పిటల్", "ఎక్కడికి",
            )
        ) {
            return RescueVoiceIntent.WHICH_HOSPITAL
        }

        // Alive / breathing check
        if (containsAny(
                text,
                "alive", "breathing", "breathe", "pulse", "conscious", "wake up",
                "जिंदा", "ज़िंदा", "सांस", "साँस", "बेहोश",
                "బతికే", "శ్వాస", "స్పృహ",
            )
        ) {
            return RescueVoiceIntent.IS_ALIVE
        }

        return RescueVoiceIntent.UNKNOWN
    }

    private fun containsAny(text: String, vararg needles: String): Boolean =
        needles.any { text.contains(it) }
}
