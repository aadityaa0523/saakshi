package app.saakshi.core

enum class CallPhase { ASK, DECLINED, VOLUNTEERED, CONFIRM, REACHED, FAILED, UNREACHABLE }

enum class CallReply { ACCEPT, DECLINE, CLAIM_CONTACT, CONFIRM_CONTACT, NO_ANSWER, CORRECT, ASK_ANOTHER, LOST_TOUCH }

/**
 * Two people report a conversation on one handset. A dialler launch, a commitment,
 * and a report of contact are independent. Dispatch is never inferred.
 */
data class CallExchange(
    val phase: CallPhase = CallPhase.ASK,
    // Session-only. Never added to SMS, QR, private records or the rider profile.
    val unanswered: Int = 0,
    val left: Int = 0,
    private val lastInterruption: CallPhase? = null,
) : java.io.Serializable {
    fun respond(reply: CallReply): CallExchange {
        val next = when (phase) {
            CallPhase.ASK -> when (reply) {
                CallReply.ACCEPT -> CallPhase.VOLUNTEERED
                CallReply.DECLINE -> CallPhase.DECLINED
                else -> phase
            }
            CallPhase.VOLUNTEERED -> when (reply) {
                CallReply.CLAIM_CONTACT -> CallPhase.CONFIRM
                CallReply.NO_ANSWER -> CallPhase.FAILED
                CallReply.LOST_TOUCH -> CallPhase.UNREACHABLE
                else -> phase
            }
            CallPhase.CONFIRM -> when (reply) {
                CallReply.CONFIRM_CONTACT -> CallPhase.REACHED
                CallReply.LOST_TOUCH -> CallPhase.UNREACHABLE
                CallReply.CORRECT -> CallPhase.VOLUNTEERED
                else -> phase
            }
            CallPhase.REACHED -> if (reply == CallReply.CORRECT) CallPhase.VOLUNTEERED else phase
            CallPhase.DECLINED, CallPhase.FAILED, CallPhase.UNREACHABLE ->
                if (reply == CallReply.ASK_ANOTHER) CallPhase.ASK else phase
        }
        if (next == phase) return this
        return when (next) {
            CallPhase.UNREACHABLE -> copy(phase = next, left = left + 1, lastInterruption = next)
            CallPhase.FAILED -> copy(phase = next, unanswered = unanswered + 1, lastInterruption = next)
            else -> copy(phase = next)
        }
    }

    /** Only a fresh human report can change the card. Keep prior contact unless explicitly edited. */
    fun applyTo(relay: Relay): Relay {
        if (relay.connected == Observation.YES) return relay
        val effective = when (phase) {
            CallPhase.ASK, CallPhase.DECLINED -> lastInterruption ?: return relay
            else -> phase
        }
        val answer = when (effective) {
            // Someone leaving is not evidence that a call failed or that it connected.
            CallPhase.UNREACHABLE -> return relay.copy(connected = Observation.UNKNOWN,
                scene = relay.scene.copy(caller = Caller.UNKNOWN))
            CallPhase.ASK, CallPhase.DECLINED -> return relay
            CallPhase.VOLUNTEERED, CallPhase.CONFIRM -> Observation.UNKNOWN
            CallPhase.REACHED -> Observation.YES
            CallPhase.FAILED -> Observation.NO
        }
        return relay.copy(connected = answer, scene = relay.scene.copy(caller = Caller.OTHER))
    }

    /** Preserve who made an earlier unsuccessful attempt when someone only views the card. */
    fun closeCard(relay: Relay): Relay = when {
        phase == CallPhase.FAILED && lastInterruption == null -> relay
        else -> applyTo(relay)
    }

    companion object {
        fun resume(relay: Relay) = CallExchange(when {
            relay.connected == Observation.YES -> CallPhase.REACHED
            relay.connected == Observation.NO -> CallPhase.FAILED
            relay.scene.caller == Caller.OTHER -> CallPhase.VOLUNTEERED
            else -> CallPhase.ASK
        })
    }
}
