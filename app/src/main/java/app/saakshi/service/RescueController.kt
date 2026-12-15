package app.saakshi.service

import app.saakshi.core.CrashDetectionEvent
import app.saakshi.core.CrashDetector
import app.saakshi.core.CrashSample
import app.saakshi.core.ProofChain
import app.saakshi.core.ProofEventType
import app.saakshi.core.ProofRecord
import app.saakshi.core.RescueState
import app.saakshi.core.RescueSubState
import app.saakshi.core.SeverityReport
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
    val countdownSecondsRemaining: Int = DEFAULT_COUNTDOWN_SECONDS,
    val lastTransitionMs: Long = 0L,
    val crashLat: Double? = null,
    val crashLon: Double? = null,
    val crashTimestampMs: Long = 0L,
    val currentLat: Double? = null,
    val currentLon: Double? = null,
    val currentSpeedMps: Double = 0.0,
    val currentAccelG: Double = 1.0,
    val severityReport: SeverityReport? = null,
    val proofHeadHash: String = ProofChain.GENESIS_HASH,
    val smsStatusText: String = "Not sent yet",
    val logEntries: List<ProofRecord> = emptyList(),
) {
    companion object {
        const val DEFAULT_COUNTDOWN_SECONDS = 30
    }
}

/**
 * Single source of truth for the Saakshi rescue state machine.
 */
class RescueController(
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val crashDetector: CrashDetector = CrashDetector(),
) {
    private val proofChain = ProofChain()
    private val _snapshot = MutableStateFlow(RescueSnapshot())
    val snapshot: StateFlow<RescueSnapshot> = _snapshot.asStateFlow()

    var onCountdownRequested: ((SeverityReport) -> Unit)? = null
    var onRescueStarted: (() -> Unit)? = null
    var onRescueStoppedOrCancelled: (() -> Unit)? = null

    @Synchronized
    fun updateThresholdG(thresholdG: Double) {
        crashDetector.updateThresholdG(thresholdG)
    }

    @Synchronized
    fun startRide() {
        val current = _snapshot.value.state
        if (current == RescueState.RIDING) return
        crashDetector.reset()
        transitionTo(RescueState.RIDING, RescueSubState.NONE, "ride_started")
    }

    @Synchronized
    fun stopRide() {
        val current = _snapshot.value.state
        if (current == RescueState.IDLE) return
        crashDetector.reset()
        transitionTo(RescueState.IDLE, RescueSubState.NONE, "ride_stopped")
        onRescueStoppedOrCancelled?.invoke()
    }

    @Synchronized
    fun updateLocation(lat: Double, lon: Double, speedMps: Double) {
        _snapshot.update {
            it.copy(
                currentLat = lat,
                currentLon = lon,
                currentSpeedMps = speedMps,
            )
        }
    }

    @Synchronized
    fun onCrashSample(sample: CrashSample, lat: Double? = null, lon: Double? = null) {
        val effectiveLat = lat ?: _snapshot.value.currentLat
        val effectiveLon = lon ?: _snapshot.value.currentLon
        _snapshot.update {
            it.copy(
                currentLat = effectiveLat,
                currentLon = effectiveLon,
                currentSpeedMps = sample.speedMps,
                currentAccelG = sample.accelMagnitudeG,
            )
        }

        val currentState = _snapshot.value.state
        if (currentState != RescueState.RIDING && currentState != RescueState.SUSPECTED) {
            return
        }

        when (val event = crashDetector.process(sample)) {
            CrashDetectionEvent.None -> Unit
            is CrashDetectionEvent.Suspected -> {
                _snapshot.update {
                    it.copy(
                        crashLat = effectiveLat,
                        crashLon = effectiveLon,
                        crashTimestampMs = event.impactTimestampMs,
                    )
                }
                proofChain.append(
                    type = ProofEventType.CRASH,
                    ts = event.impactTimestampMs,
                    lat = effectiveLat,
                    lon = effectiveLon,
                    payload = mapOf(
                        "peakG" to "%.2f".format(event.peakG),
                        "peakGyroRadS" to "%.2f".format(event.peakGyroRadS),
                    ),
                )
                transitionTo(
                    nextState = RescueState.SUSPECTED,
                    nextSubState = RescueSubState.NONE,
                    reason = "impact_and_speed_drop",
                    lat = effectiveLat,
                    lon = effectiveLon,
                )
            }
            is CrashDetectionEvent.StartCountdown -> {
                beginCountdown(event.report, effectiveLat, effectiveLon)
            }
            CrashDetectionEvent.CancelledToRiding -> {
                transitionTo(
                    nextState = RescueState.RIDING,
                    nextSubState = RescueSubState.NONE,
                    reason = "movement_resumed_before_countdown",
                    lat = effectiveLat,
                    lon = effectiveLon,
                )
            }
        }
    }

    @Synchronized
    fun beginCountdown(
        report: SeverityReport,
        lat: Double? = _snapshot.value.crashLat,
        lon: Double? = _snapshot.value.crashLon,
    ) {
        _snapshot.update {
            it.copy(
                severityReport = report,
                countdownSecondsRemaining = RescueSnapshot.DEFAULT_COUNTDOWN_SECONDS,
            )
        }
        transitionTo(
            nextState = RescueState.COUNTDOWN,
            nextSubState = RescueSubState.NONE,
            reason = "stillness_10s_confirmed",
            lat = lat,
            lon = lon,
        )
        onCountdownRequested?.invoke(report)
    }

    @Synchronized
    fun tickCountdown(): Int {
        val current = _snapshot.value
        if (current.state != RescueState.COUNTDOWN) return current.countdownSecondsRemaining
        val next = (current.countdownSecondsRemaining - 1).coerceAtLeast(0)
        _snapshot.update { it.copy(countdownSecondsRemaining = next) }
        if (next == 0) {
            onCountdownExpired()
        }
        return next
    }

    @Synchronized
    fun onCountdownExpired() {
        val current = _snapshot.value
        if (current.state != RescueState.COUNTDOWN) return
        val now = clockMs()
        proofChain.append(
            type = ProofEventType.COUNTDOWN_EXPIRED,
            ts = now,
            lat = current.crashLat ?: current.currentLat,
            lon = current.crashLon ?: current.currentLon,
            payload = mapOf("countdownSec" to RescueSnapshot.DEFAULT_COUNTDOWN_SECONDS.toString()),
        )
        transitionTo(
            nextState = RescueState.RESCUE,
            nextSubState = RescueSubState.BEACON,
            reason = "countdown_expired",
            lat = current.crashLat ?: current.currentLat,
            lon = current.crashLon ?: current.currentLon,
        )
        onRescueStarted?.invoke()
    }

    @Synchronized
    fun setRescueSubState(subState: RescueSubState, reason: String) {
        if (_snapshot.value.state != RescueState.RESCUE) return
        transitionTo(RescueState.RESCUE, subState, reason)
    }

    @Synchronized
    fun updateSmsStatus(statusText: String) {
        _snapshot.update { it.copy(smsStatusText = statusText) }
    }

    @Synchronized
    fun cancelRescue(reason: String = "false_alarm_rider_cancelled") {
        crashDetector.reset()
        transitionTo(RescueState.CANCELLED, RescueSubState.NONE, reason)
        transitionTo(RescueState.RIDING, RescueSubState.NONE, "false_alarm_returned_to_riding")
        onRescueStoppedOrCancelled?.invoke()
    }

    private fun transitionTo(
        nextState: RescueState,
        nextSubState: RescueSubState,
        reason: String,
        lat: Double? = _snapshot.value.currentLat,
        lon: Double? = _snapshot.value.currentLon,
    ) {
        val now = clockMs()
        val prev = _snapshot.value.state
        proofChain.append(
            type = ProofEventType.STATE_TRANSITION,
            ts = now,
            lat = lat,
            lon = lon,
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
                proofHeadHash = proofChain.headHash,
                logEntries = proofChain.records,
            )
        }
    }
}
