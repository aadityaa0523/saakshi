package app.saakshi.core

import org.junit.Assert.*
import org.junit.Test

class SceneTest {
    private val en = AppLanguage.ENGLISH
    private val incident = Relay(123456L, RoadDrill.LAT, RoadDrill.LON,
        confirmedLandmark = "Lake Gate 7", toward = RoadDrill.TOWARD)

    @Test fun rehearsalAlwaysBlocksTheSmsComposer() {
        for (language in AppLanguage.entries) for (caller in Caller.entries) for (contact in Observation.entries) {
            val r = incident.copy(practice = true, connected = contact, scene = Scene(caller = caller))
            assertFalse(r.canDraftSms())
            assertTrue(r.callBrief(language).startsWith(r.callerPrompt(language)))
        }
    }

    @Test fun aDirectionAloneIsNotALocation() {
        val missing = incident.copy(lat = null, lon = null, confirmedLandmark = null)
        assertFalse(missing.canDraftSms())
        assertFalse(missing.copy(confirmedLandmark = "https://example.com").canDraftSms())
        assertTrue(missing.copy(confirmedLandmark = "Exit 24").canDraftSms())
        assertTrue(incident.copy(confirmedLandmark = null).canDraftSms())
        assertFalse(missing.callBrief(en).contains("DIGIPIN"))
    }

    @Test fun aVolunteerIsNotConfirmationOfAConnectedCall() {
        val r = incident.copy(scene = Scene(caller = Caller.OTHER))
        assertTrue("Check that" in r.callerPrompt(en))
        assertTrue("Retry" in r.copy(connected = Observation.NO).callerPrompt(en))
        assertTrue("unconfirmed" in r.copy(connected = Observation.YES).callerPrompt(en))
        assertFalse("dispatch" in r.callBrief(en).lowercase())
    }

    @Test fun separateWholeSceneAndOneRider() {
        val r = incident.copy(responds = Observation.NO, breathing = Observation.UNKNOWN,
            scene = Scene(People.SEVERAL, setOf(Risk.TRAPPED, Risk.FIRE), Caller.ME))
        val brief = r.callBrief(en)
        assertTrue(brief.startsWith("Lake Gate 7"))
        assertTrue("People involved 3+" in brief && "Rider responding? No" in brief)
        assertFalse("breathing" in brief)
        for (language in AppLanguage.entries) {
            assertTrue(Risk.FIRE.label(language) in r.summary(language))
            assertTrue(Risk.TRAPPED.label(language) in r.callBrief(language))
            assertFalse(Risk.FUEL.label(language) in r.callBrief(language))
        }
    }

    @Test fun helperLocationAndUnverifiedTextStayDistinct() {
        val brief = incident.copy(witness = true, confirmedLandmark = "shop 911234567890", toward = "https://example.org").callBrief(en)
        assertTrue(brief.startsWith("Helper GPS"))
        assertFalse(brief.contains("shop") || brief.contains("example"))
        assertFalse(brief.contains("People involved"))
    }
}
