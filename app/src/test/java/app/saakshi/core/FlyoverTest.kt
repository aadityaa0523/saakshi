package app.saakshi.core

import app.saakshi.core.FlyoverReport.*
import org.junit.Assert.*
import org.junit.Test

class FlyoverTest {
    @Test fun allSixteenPairsIncludeAbandonmentAndUncertainty() {
        val choices = listOf(null, RoadLevel.ON, RoadLevel.BELOW, RoadLevel.UNSURE)
        val expected = run {
            listOf(
                listOf(UNCHECKED, UNKNOWN, UNKNOWN, UNKNOWN),
                listOf(UNKNOWN, ON, CONFLICT, UNKNOWN),
                listOf(UNKNOWN, CONFLICT, BELOW, UNKNOWN),
                listOf(UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN),
            )
        }
        for ((i, first) in choices.withIndex()) for ((j, second) in choices.withIndex())
            assertEquals(expected[i][j], FlyoverReport.compare(first, second))
    }

    @Test fun outcomeIsSharedButVotesArePrivateAndCannotSetContactOrLocation() {
        for (lang in AppLanguage.entries) for (gps in listOf(false, true)) {
            val base = Relay(42, if (gps) 17.44 else null, if (gps) 78.34 else null,
                practice = true, confirmedLandmark = "Lake Gate 7", toward = "Bengaluru")
            assertNull(base.flyover.line(lang))
            for (result in FlyoverReport.entries.drop(1)) {
                val card = base.copy(flyover = result)
                val message = requireNotNull(result.line(lang))
                for (text in listOf(card.summary(lang), card.callBrief(lang))) {
                    assertTrue(text.contains(message))
                    assertTrue(text.contains("Lake Gate 7"))
                    assertTrue(text.contains("Bengaluru"))
                    if (result != FlyoverReport.ON) assertFalse(text.contains(requireNotNull(FlyoverReport.ON.line(lang))))
                    if (result != FlyoverReport.BELOW) assertFalse(text.contains(requireNotNull(FlyoverReport.BELOW.line(lang))))
                }
                assertEquals(base.digiPin, card.digiPin)
                assertEquals(Observation.UNKNOWN, card.connected)
                assertEquals(result, CallExchange(CallPhase.REACHED).applyTo(card).flyover)
                assertFalse(card.canDraftSms())
            }
        }
    }
}
