package app.saakshi.core

import org.junit.Assert.*
import org.junit.Test

class FaceToFaceTest {
    @Test fun merelyViewingAnUnansweredCallDoesNotReassignIt() {
        val report = Relay(7, null, null, connected = Observation.NO, scene = Scene(caller = Caller.ME))
        assertSame(report, CallExchange.resume(report).closeCard(report))
        assertSame(report, CallExchange(CallPhase.ASK).closeCard(report))
        val freshFailure = go(CallPhase.ASK, CallReply.ACCEPT, CallReply.NO_ANSWER,
            CallReply.ASK_ANOTHER, CallReply.DECLINE).closeCard(report)
        assertEquals(Caller.OTHER, freshFailure.scene.caller)
        assertEquals(Observation.NO, freshFailure.connected)
    }

    @Test fun languageChangesKeepThePlaceNameAndPutTheDirectionInNaturalOrder() {
        val report = Relay(7, null, null, toward = "Bengaluru", practice = true)
        assertTrue(report.callBrief(AppLanguage.ENGLISH).contains("Toward Bengaluru"))
        assertTrue(report.callBrief(AppLanguage.HINDI).contains("Bengaluru की ओर"))
        assertTrue(report.callBrief(AppLanguage.TELUGU).contains("Bengaluru వైపు"))
        for (phase in CallPhase.entries) for (lang in AppLanguage.entries) {
            assertTrue(phase.witnessPrompt(lang).isNotBlank())
            assertTrue(phase.helperPrompt(lang).isNotBlank())
            assertTrue(phase.witnessHint(lang, true).isNotBlank())
            for (action in phase.replies()) {
                assertNotEquals(phase, CallExchange(phase).respond(action).phase)
                assertTrue(action.label(lang).isNotBlank())
            }
        }
    }
    @Test fun aMissingHelperIsNeitherAnUnansweredCallNorConfirmedContact() {
        val old = Relay(92, null, null, connected = Observation.NO, scene = Scene(People.TWO, setOf(Risk.FIRE), Caller.ME))
        val offered = go(CallPhase.ASK, CallReply.ACCEPT)
        for (candidate in listOf(offered, offered.respond(CallReply.CLAIM_CONTACT))) {
            val lost = candidate.respond(CallReply.LOST_TOUCH)
            assertEquals(CallPhase.UNREACHABLE, lost.phase)
            assertSame(lost, lost.respond(CallReply.CONFIRM_CONTACT))
            assertSame(lost, lost.respond(CallReply.NO_ANSWER))
            val blank = old.copy(connected = Observation.UNKNOWN, scene = old.scene.copy(caller = Caller.UNKNOWN))
            assertEquals(blank, lost.closeCard(old))
            val next = lost.respond(CallReply.ASK_ANOTHER)
            assertEquals(blank, next.closeCard(old))
            assertEquals(blank, next.respond(CallReply.DECLINE).closeCard(old))
            assertEquals(1, next.left)
            assertEquals(0, next.unanswered)
            val second = next.respond(CallReply.ACCEPT).respond(CallReply.CLAIM_CONTACT)
            assertEquals(Observation.UNKNOWN, second.closeCard(old).connected)
            assertEquals(Observation.YES, second.respond(CallReply.CONFIRM_CONTACT).closeCard(old).connected)
        }
    }

    @Test fun onlyTheLatestUnclosedAttemptControlsTheCardAndEarlierRepliesStayLocal() {
        val initial = Relay(3, null, null, practice = true)
        val step = go(CallPhase.ASK, CallReply.ACCEPT, CallReply.NO_ANSWER, CallReply.ASK_ANOTHER,
            CallReply.ACCEPT, CallReply.LOST_TOUCH, CallReply.ASK_ANOTHER)
        assertEquals(1, step.left)
        assertEquals(1, step.unanswered)
        assertEquals(initial, step.closeCard(initial))
        val next = step.respond(CallReply.ACCEPT).respond(CallReply.NO_ANSWER).respond(CallReply.ASK_ANOTHER)
        assertEquals(2, next.unanswered)
        assertEquals(Observation.NO, next.closeCard(initial).connected)
        assertEquals(Caller.OTHER, next.closeCard(initial).scene.caller)
        assertEquals(Observation.UNKNOWN, next.respond(CallReply.ACCEPT).closeCard(initial).connected)
        assertSame(next, next.respond(CallReply.LOST_TOUCH))
        assertFalse(next.closeCard(initial).summary(AppLanguage.ENGLISH).contains("Helper left"))
    }

    @Test fun walkEveryEightReplySequenceAndRejectStaleOrUnadvertisedActions() {
        val empty = Relay(1, null, null)
        var checked = 0
        fun walk(current: CallExchange, depth: Int) {
            for (action in CallReply.entries) {
                val next = current.respond(action)
                checked++
                if (action !in current.phase.replies()) {
                    assertSame(current, next)
                    continue
                }
                if (next.closeCard(empty).connected == Observation.YES) {
                    assertEquals(CallPhase.CONFIRM, current.phase)
                    assertEquals(CallReply.CONFIRM_CONTACT, action)
                }
                if (action == CallReply.LOST_TOUCH) {
                    assertEquals(Observation.UNKNOWN, next.closeCard(empty).connected)
                    assertEquals(Caller.UNKNOWN, next.closeCard(empty).scene.caller)
                }
                if (depth > 1) walk(next, depth - 1)
            }
        }
        walk(CallExchange(), 8)
        assertTrue(checked > 800)
    }

    private fun go(start: CallPhase, vararg replies: CallReply): CallExchange =
        replies.fold(CallExchange(start)) { exchange, reply -> exchange.respond(reply) }

    @Test fun followsAllValidTransitionsAndIgnoresInvalidReplies() {
        assertEquals(CallPhase.VOLUNTEERED, go(CallPhase.ASK, CallReply.ACCEPT).phase)
        assertEquals(CallPhase.DECLINED, go(CallPhase.ASK, CallReply.DECLINE).phase)
        assertEquals(CallPhase.CONFIRM, go(CallPhase.VOLUNTEERED, CallReply.CLAIM_CONTACT).phase)
        assertEquals(CallPhase.FAILED, go(CallPhase.VOLUNTEERED, CallReply.NO_ANSWER).phase)
        assertEquals(CallPhase.REACHED, go(CallPhase.CONFIRM, CallReply.CONFIRM_CONTACT).phase)
        assertEquals(CallPhase.VOLUNTEERED, go(CallPhase.CONFIRM, CallReply.CORRECT).phase)
        assertEquals(CallPhase.VOLUNTEERED, go(CallPhase.REACHED, CallReply.CORRECT).phase)
        assertEquals(CallPhase.ASK, go(CallPhase.DECLINED, CallReply.ASK_ANOTHER).phase)
        assertEquals(CallPhase.ASK, go(CallPhase.FAILED, CallReply.ASK_ANOTHER).phase)
        assertEquals(CallPhase.ASK, CallExchange().respond(CallReply.CLAIM_CONTACT).phase)
    }

    @Test fun appliesOnlyCallerAndConnectionAndPreservesYesAndScene() {
        val scene = Scene(People.TWO, setOf(Risk.TRAFFIC), Caller.ME)
        val base = Relay(42, 12.3, 45.6, connected = Observation.UNKNOWN, scene = scene)
        for (phase in listOf(CallPhase.VOLUNTEERED, CallPhase.CONFIRM)) {
            val changed = CallExchange(phase).applyTo(base)
            assertEquals(Caller.OTHER, changed.scene.caller)
            assertEquals(Observation.UNKNOWN, changed.connected)
            assertEquals(scene.copy(caller = Caller.OTHER), changed.scene)
            assertEquals(Caller.ME, base.scene.caller)
        }
        val reached = CallExchange(CallPhase.REACHED).applyTo(base)
        assertEquals(Observation.YES, reached.connected)
        assertEquals(scene.copy(caller = Caller.OTHER), reached.scene)
        assertEquals(Observation.YES, CallExchange(CallPhase.FAILED).applyTo(base.copy(connected = Observation.YES)).connected)
        assertEquals(Observation.YES, CallExchange(CallPhase.VOLUNTEERED).applyTo(base.copy(connected = Observation.YES)).connected)
        assertSame(base, CallExchange(CallPhase.ASK).applyTo(base))
        assertSame(base, CallExchange(CallPhase.DECLINED).applyTo(base))
    }

    @Test fun onlyExplicitlyConfirmedContactWritesYes() {
        val base = Relay(42, null, null, practice = true, confirmedLandmark = "Exit 24")
        for (phase in CallPhase.entries) {
            val state = CallExchange(phase)
            val card = state.applyTo(base)
            assertEquals(phase == CallPhase.REACHED, card.connected == Observation.YES)
            assertEquals(phase == CallPhase.FAILED, card.connected == Observation.NO)
            assertFalse(card.canDraftSms())
            for (lang in AppLanguage.entries) {
                val text = card.summary(lang)
                assertTrue(text.contains("Exit 24"))
                assertFalse(text.contains("DIGIPIN"))
                assertTrue(text.endsWith(card.connected.label(lang)))
            }
            for (reply in CallReply.entries) {
                val next = state.respond(reply)
                if (next.phase == CallPhase.REACHED && phase != CallPhase.REACHED) {
                    assertEquals(CallPhase.CONFIRM, phase)
                    assertEquals(CallReply.CONFIRM_CONTACT, reply)
                }
            }
        }
    }

    @Test fun aPreviousFailureSurvivesDeclineButANewCommitmentNeedsItsOwnAnswer() {
        val original = Relay(42, null, null, connected = Observation.NO)
        val declined = CallExchange.resume(original).respond(CallReply.ASK_ANOTHER).respond(CallReply.DECLINE)
        assertEquals(CallPhase.DECLINED, declined.phase)
        assertSame(original, declined.applyTo(original))
        val next = declined.respond(CallReply.ASK_ANOTHER).respond(CallReply.ACCEPT).applyTo(original)
        assertEquals(Observation.UNKNOWN, next.connected)
        assertEquals(CallPhase.VOLUNTEERED, CallExchange.resume(next).phase)
        assertEquals(CallPhase.REACHED, CallExchange.resume(original.copy(connected = Observation.YES)).phase)
    }
}
