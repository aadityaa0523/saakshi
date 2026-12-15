package app.saakshi.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechIntentClassifierTest {

    @Test
    fun `classifies water questions across english hindi and telugu`() {
        assertEquals(RescueVoiceIntent.GIVE_WATER, SpeechIntentClassifier.classify("Should I give water?"))
        assertEquals(RescueVoiceIntent.GIVE_WATER, SpeechIntentClassifier.classify("क्या मैं पानी दे सकता हूं"))
        assertEquals(RescueVoiceIntent.GIVE_WATER, SpeechIntentClassifier.classify("నేను నీళ్ళు ఇవ్వాలా"))
    }

    @Test
    fun `classifies rider cancellation and other rescue intents`() {
        assertEquals(RescueVoiceIntent.I_AM_OKAY, SpeechIntentClassifier.classify("I'm okay stop alarm"))
        assertEquals(RescueVoiceIntent.REMOVE_HELMET, SpeechIntentClassifier.classify("Should I remove the helmet?"))
        assertEquals(RescueVoiceIntent.CALL_AMBULANCE, SpeechIntentClassifier.classify("Call an ambulance 112"))
        assertEquals(RescueVoiceIntent.WHICH_HOSPITAL, SpeechIntentClassifier.classify("Which hospital should we go to?"))
        assertEquals(RescueVoiceIntent.IS_ALIVE, SpeechIntentClassifier.classify("Is he breathing or alive?"))
        assertEquals(RescueVoiceIntent.UNKNOWN, SpeechIntentClassifier.classify("random background noise"))
    }
}
