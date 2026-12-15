package app.saakshi.service

import app.saakshi.core.CrashDetectionEvent
import app.saakshi.core.CrashDetector
import app.saakshi.core.CrashSample
import app.saakshi.core.HospitalArrival
import app.saakshi.core.HospitalEntry
import app.saakshi.core.HospitalProximity
import app.saakshi.core.HospitalTracker
import app.saakshi.core.ProofBundle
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
import java.util.Locale

data class KeyMaterialSnapshot(
    val publicKeyDerBase64: String,
    val certChainBase64: List<String>,
    val attested: Boolean,
)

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
    val helperName: String = "",
    val helperPhotoHash: String? = null,
    val nearestHospital: HospitalProximity? = null,
    val hospitalArrival: HospitalArrival? = null,
    val aiSceneDescription: String? = null,
    val debugLogs: List<String> = emptyList(),
    val logEntries: List<ProofRecord> = emptyList(),
) {
    companion object {
        const val DEFAULT_COUNTDOWN_SECONDS = 30
    }
}

/**
 * Single source of truth for the Saakshi rescue state machine and signed ProofChain.
 */
class RescueController(
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val crashDetector: CrashDetector = CrashDetector(),
    private val hospitalTracker: HospitalTracker = HospitalTracker(emptyList()),
    private val recordSigner: ((ByteArray) -> String)? = null,
    private val keyMaterialProvider: (() -> KeyMaterialSnapshot?)? = null,
) {
    private val proofChain = ProofChain()
    private val _snapshot = MutableStateFlow(RescueSnapshot())
    val snapshot: StateFlow<RescueSnapshot> = _snapshot.asStateFlow()

    var onCountdownRequested: ((SeverityReport) -> Unit)? = null
    var onRescueStarted: (() -> Unit)? = null
    var onRescueStoppedOrCancelled: (() -> Unit)? = null
    var onProofUpdated: ((ProofBundle) -> Unit)? = null

    @Synchronized
    fun updateThresholdG(thresholdG: Double) {
        crashDetector.updateThresholdG(thresholdG)
    }

    @Synchronized
    fun startRide() {
        val current = _snapshot.value.state
        if (current == RescueState.RIDING) return
        crashDetector.reset()
        hospitalTracker.reset()
        transitionTo(RescueState.RIDING, RescueSubState.NONE, "ride_started")
    }

    @Synchronized
    fun stopRide() {
        val current = _snapshot.value.state
        if (current == RescueState.IDLE) return
        crashDetector.reset()
        hospitalTracker.reset()
        transitionTo(RescueState.IDLE, RescueSubState.NONE, "ride_stopped")
        onRescueStoppedOrCancelled?.invoke()
    }

    @Synchronized
    fun updateLocation(lat: Double, lon: Double, speedMps: Double) {
        val snap = _snapshot.value
        val nearest = hospitalTracker.nearestHospital(lat, lon)
        var arrival = snap.hospitalArrival

        if (snap.state == RescueState.RESCUE && arrival == null && snap.crashTimestampMs > 0L) {
            val detected = hospitalTracker.update(
                lat = lat,
                lon = lon,
                timestampMs = clockMs(),
                crashTimestampMs = snap.crashTimestampMs,
            )
            if (detected != null) {
                arrival = detected
                recordHospitalArrivalInternal(detected, lat, lon)
            }
        }

        _snapshot.update {
            it.copy(
                currentLat = lat,
                currentLon = lon,
                currentSpeedMps = speedMps,
                nearestHospital = nearest,
                hospitalArrival = arrival,
            )
        }
    }

    @Synchronized
    fun onCrashSample(sample: CrashSample, lat: Double? = null, lon: Double? = null) {
        val effectiveLat = lat ?: _snapshot.value.currentLat
        val effectiveLon = lon ?: _snapshot.value.currentLon
        val nearest = if (effectiveLat != null && effectiveLon != null) {
            hospitalTracker.nearestHospital(effectiveLat, effectiveLon)
        } else {
            _snapshot.value.nearestHospital
        }
        _snapshot.update {
            it.copy(
                currentLat = effectiveLat,
                currentLon = effectiveLon,
                currentSpeedMps = sample.speedMps,
                currentAccelG = sample.accelMagnitudeG,
                nearestHospital = nearest,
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
                appendRecord(
                    type = ProofEventType.CRASH,
                    ts = event.impactTimestampMs,
                    lat = effectiveLat,
                    lon = effectiveLon,
                    payload = mapOf(
                        "peakG" to String.format(Locale.US, "%.2f", event.peakG),
                        "peakGyroRadS" to String.format(Locale.US, "%.2f", event.peakGyroRadS),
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
        val now = clockMs()
        _snapshot.update {
            it.copy(
                severityReport = report,
                countdownSecondsRemaining = RescueSnapshot.DEFAULT_COUNTDOWN_SECONDS,
                crashTimestampMs = if (it.crashTimestampMs > 0L) it.crashTimestampMs else now,
                crashLat = lat ?: it.crashLat,
                crashLon = lon ?: it.crashLon,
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
        appendRecord(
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
    fun updateAiSceneDescription(description: String) {
        _snapshot.update { it.copy(aiSceneDescription = description) }
    }

    @Synchronized
    fun appendDebugLog(message: String) {
        _snapshot.update { snap ->
            val updated = (snap.debugLogs + message).takeLast(50)
            snap.copy(debugLogs = updated)
        }
    }

    @Synchronized
    fun recordHelperJoined(helperName: String, photoSha256: String? = null) {
        val snap = _snapshot.value
        val cleaned = helperName.trim().ifBlank { "Good Samaritan" }
        val payload = buildMap {
            put("helperName", cleaned)
            if (!photoSha256.isNullOrBlank()) {
                put("scenePhotoSha256", photoSha256)
            }
        }
        appendRecord(
            type = ProofEventType.HELPER_JOINED,
            ts = clockMs(),
            lat = snap.currentLat ?: snap.crashLat,
            lon = snap.currentLon ?: snap.crashLon,
            payload = payload,
        )
        _snapshot.update {
            it.copy(
                helperName = cleaned,
                helperPhotoHash = photoSha256 ?: it.helperPhotoHash,
                proofHeadHash = proofChain.headHash,
                logEntries = proofChain.records,
            )
        }
        notifyProofUpdated()
    }

    @Synchronized
    fun startTransport() {
        val snap = _snapshot.value
        if (snap.state != RescueState.RESCUE) return
        appendRecord(
            type = ProofEventType.TRANSPORT_STARTED,
            ts = clockMs(),
            lat = snap.currentLat ?: snap.crashLat,
            lon = snap.currentLon ?: snap.crashLon,
            payload = mapOf("helperName" to snap.helperName.ifBlank { "Good Samaritan" }),
        )
        transitionTo(RescueState.RESCUE, RescueSubState.TRANSPORT, "transport_started")
    }

    @Synchronized
    fun simulateHospitalArrival(hospitalOverride: HospitalEntry? = null) {
        val snap = _snapshot.value
        if (snap.state != RescueState.RESCUE) return
        val target = hospitalOverride
            ?: snap.nearestHospital?.hospital
            ?: HospitalEntry("AIG Hospitals, Gachibowli", 17.4426, 78.3665)
        val now = clockMs()
        val crashTs = if (snap.crashTimestampMs > 0L) snap.crashTimestampMs else now - 12 * 60_000L
        val elapsedMins = ((now - crashTs).coerceAtLeast(0L)) / 60_000L
        val arrival = HospitalArrival(
            hospital = target,
            distanceMeters = 25.0,
            minutesSinceCrash = elapsedMins,
            withinGoldenHour = elapsedMins < 60L,
        )
        _snapshot.update {
            it.copy(
                currentLat = target.lat,
                currentLon = target.lon,
                hospitalArrival = arrival,
            )
        }
        recordHospitalArrivalInternal(arrival, target.lat, target.lon)
    }

    @Synchronized
    fun closeIncident() {
        val snap = _snapshot.value
        if (snap.state != RescueState.RESCUE) return
        appendRecord(
            type = ProofEventType.CLOSED,
            ts = clockMs(),
            lat = snap.currentLat ?: snap.crashLat,
            lon = snap.currentLon ?: snap.crashLon,
            payload = mapOf("totalRecords" to (proofChain.records.size + 1).toString()),
        )
        transitionTo(RescueState.RESCUE, RescueSubState.CLOSED, "incident_closed")
        transitionTo(RescueState.IDLE, RescueSubState.CLOSED, "returned_to_idle")
        onRescueStoppedOrCancelled?.invoke()
    }

    @Synchronized
    fun exportProofBundle(): ProofBundle {
        val material = keyMaterialProvider?.invoke()
        return ProofBundle(
            version = 1,
            publicKeyDerBase64 = material?.publicKeyDerBase64.orEmpty(),
            attested = material?.attested ?: false,
            certChainBase64 = material?.certChainBase64.orEmpty(),
            records = proofChain.records,
        )
    }

    @Synchronized
    fun cancelRescue(reason: String = "false_alarm_rider_cancelled") {
        crashDetector.reset()
        hospitalTracker.reset()
        transitionTo(RescueState.CANCELLED, RescueSubState.NONE, reason)
        transitionTo(RescueState.RIDING, RescueSubState.NONE, "false_alarm_returned_to_riding")
        onRescueStoppedOrCancelled?.invoke()
    }

    private fun recordHospitalArrivalInternal(
        arrival: HospitalArrival,
        lat: Double,
        lon: Double,
    ) {
        appendRecord(
            type = ProofEventType.HOSPITAL_ARRIVED,
            ts = clockMs(),
            lat = lat,
            lon = lon,
            payload = mapOf(
                "hospital" to arrival.hospital.name,
                "minutesSinceCrash" to arrival.minutesSinceCrash.toString(),
                "goldenHour" to arrival.withinGoldenHour.toString(),
            ),
        )
        transitionTo(RescueState.RESCUE, RescueSubState.ARRIVED, "hospital_arrived", lat, lon)
    }

    private fun appendRecord(
        type: ProofEventType,
        ts: Long,
        lat: Double?,
        lon: Double?,
        payload: Map<String, String>,
    ) {
        proofChain.append(
            type = type,
            ts = ts,
            lat = lat,
            lon = lon,
            payload = payload,
            signer = recordSigner,
        )
        _snapshot.update {
            it.copy(
                proofHeadHash = proofChain.headHash,
                logEntries = proofChain.records,
            )
        }
        notifyProofUpdated()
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
            signer = recordSigner,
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
        notifyProofUpdated()
    }

    private fun notifyProofUpdated() {
        val cb = onProofUpdated ?: return
        if (proofChain.records.isNotEmpty()) {
            cb.invoke(exportProofBundle())
        }
    }
}
