package app.saakshi.service

import app.saakshi.core.ProofChain
import app.saakshi.core.ProofEventType
import app.saakshi.core.ProofRecord
import app.saakshi.core.RescueState
import app.saakshi.core.RescueSubState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Immutable snapshot exposed by RescueController.
 */
data class RescueSnapshot(
    val state: RescueState = RescueState.IDLE,
    val subState: RescueSubState = RescueSubState.NONE,
    val lastTransitionMs: Long = 0L,
    val logEntries: List<ProofRecord> = emptyList(),
)

/**
 * Single source of truth for the Saakshi rescue state machine.
 * shortcut: M0 drives IDLE <-> RIDING transitions in memory; M1 wires RidingService and M6 persists ProofChain to disk.
 */
class RescueController(
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private val proofChain = ProofChain()
    private val _snapshot = MutableStateFlow(RescueSnapshot())
    val snapshot: StateFlow<RescueSnapshot> = _snapshot.asStateFlow()

    @Synchronized
    fun startRide() {
        val current = _snapshot.value.state
        if (current == RescueState.RIDING) return
        transitionTo(RescueState.RIDING, RescueSubState.NONE, "ride_started")
    }

    @Synchronized
    fun stopRide() {
        val current = _snapshot.value.state
        if (current == RescueState.IDLE) return
        transitionTo(RescueState.IDLE, RescueSubState.NONE, "ride_stopped")
    }

    @Synchronized
    fun cancelRescue(reason: String = "rider_cancelled") {
        transitionTo(RescueState.CANCELLED, RescueSubState.NONE, reason)
    }

    private fun transitionTo(
        nextState: RescueState,
        nextSubState: RescueSubState,
        reason: String,
    ) {
        val now = clockMs()
        val prev = _snapshot.value.state
        proofChain.append(
            type = ProofEventType.STATE_TRANSITION,
            ts = now,
            payload = mapOf(
                "from" to prev.name,
                "to" to nextState.name,
                "subState" to nextSubState.name,
                "reason" to reason,
            ),
        )
        _snapshot.update {
            it.copy(
                state = nextState,
                subState = nextSubState,
                lastTransitionMs = now,
                logEntries = proofChain.records,
            )
        }
    }
}
