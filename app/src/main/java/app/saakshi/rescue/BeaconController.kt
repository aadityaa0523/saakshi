package app.saakshi.rescue

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Pure burst/strobe timing rules so unit tests can verify duty cycles without Android audio hardware.
 */
object BeaconTiming {
    const val STROBE_HALF_PERIOD_MS = 250L // 2 Hz full red/white cycle (500 ms period)
    const val SIREN_BURST_MS = 3_000L
    const val SIREN_GAP_MS = 2_000L

    fun isSirenBurstActive(elapsedInRescueMs: Long): Boolean {
        val cycle = SIREN_BURST_MS + SIREN_GAP_MS
        val phase = ((elapsedInRescueMs % cycle) + cycle) % cycle
        return phase < SIREN_BURST_MS
    }
}

/**
 * Controls the M3 hazard beacon:
 * - 2 Hz red/white screen strobe phase
 * - CameraManager torch strobe
 * - AudioTrack two-tone siren on STREAM_ALARM at max volume in 3 s bursts with 2 s speech gaps
 */
class BeaconController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var strobeJob: Job? = null
    private var sirenJob: Job? = null
    private var pauseTimerJob: Job? = null

    private val _isBeaconActive = MutableStateFlow(false)
    val isBeaconActive: StateFlow<Boolean> = _isBeaconActive.asStateFlow()

    private val _isRedPhase = MutableStateFlow(true)
    val isRedPhase: StateFlow<Boolean> = _isRedPhase.asStateFlow()

    private val _isSirenPaused = MutableStateFlow(false)
    val isSirenPaused: StateFlow<Boolean> = _isSirenPaused.asStateFlow()

    private var savedAlarmVolume: Int? = null

    fun start() {
        if (_isBeaconActive.value) return
        _isBeaconActive.value = true
        _isSirenPaused.value = false
        maximizeAlarmVolume()
        startStrobeLoop()
        startSirenLoop()
    }

    fun stop() {
        if (!_isBeaconActive.value) return
        _isBeaconActive.value = false
        pauseTimerJob?.cancel()
        strobeJob?.cancel()
        sirenJob?.cancel()
        pauseTimerJob = null
        strobeJob = null
        sirenJob = null
        setTorch(false)
        restoreAlarmVolume()
    }

    fun toggleSirenPaused() {
        pauseTimerJob?.cancel()
        _isSirenPaused.value = !_isSirenPaused.value
    }

    fun pauseSirenTemporarily(durationMs: Long = 8_000L) {
        if (!_isBeaconActive.value) return
        pauseTimerJob?.cancel()
        _isSirenPaused.value = true
        pauseTimerJob = scope.launch {
            delay(durationMs)
            _isSirenPaused.value = false
        }
    }

    private fun startStrobeLoop() {
        strobeJob?.cancel()
        strobeJob = scope.launch {
            var torchOn = true
            while (isActive && _isBeaconActive.value) {
                _isRedPhase.value = torchOn
                setTorch(torchOn)
                torchOn = !torchOn
                delay(BeaconTiming.STROBE_HALF_PERIOD_MS)
            }
            setTorch(false)
        }
    }

    private fun startSirenLoop() {
        sirenJob?.cancel()
        sirenJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 22_050
            val pcm = generateTwoToneWailPcm(sampleRate = sampleRate, durationMs = 3_000)
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(pcm.size * 2)

            while (isActive && _isBeaconActive.value) {
                if (_isSirenPaused.value) {
                    delay(200L)
                    continue
                }
                val track = runCatching {
                    AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ALARM)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build(),
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setSampleRate(sampleRate)
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build(),
                        )
                        .setBufferSizeInBytes(minBuf)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()
                }.getOrNull()

                if (track == null) {
                    delay(1_000L)
                    continue
                }

                runCatching {
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    var playedMs = 0L
                    while (isActive && _isBeaconActive.value && !_isSirenPaused.value && playedMs < BeaconTiming.SIREN_BURST_MS) {
                        delay(100L)
                        playedMs += 100L
                    }
                    track.pause()
                    track.flush()
                    track.stop()
                }
                runCatching { track.release() }

                // Gap so spoken guidance and voice commands can be heard.
                var gapMs = 0L
                while (isActive && _isBeaconActive.value && gapMs < BeaconTiming.SIREN_GAP_MS) {
                    delay(100L)
                    gapMs += 100L
                }
            }
        }
    }

    private fun setTorch(enabled: Boolean) {
        runCatching {
            val cm = context.getSystemService(CameraManager::class.java) ?: return
            val flashCameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return
            cm.setTorchMode(flashCameraId, enabled)
        }
    }

    private fun maximizeAlarmVolume() {
        runCatching {
            val am = context.getSystemService(AudioManager::class.java) ?: return
            if (savedAlarmVolume == null) {
                savedAlarmVolume = am.getStreamVolume(AudioManager.STREAM_ALARM)
            }
            val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            am.setStreamVolume(AudioManager.STREAM_ALARM, max, 0)
        }
    }

    private fun restoreAlarmVolume() {
        runCatching {
            val prev = savedAlarmVolume ?: return
            val am = context.getSystemService(AudioManager::class.java) ?: return
            am.setStreamVolume(AudioManager.STREAM_ALARM, prev, 0)
            savedAlarmVolume = null
        }
    }

    companion object {
        /**
         * Generates a two-tone wail (820 Hz <-> 1240 Hz) PCM-16 buffer for AudioTrack.
         */
        fun generateTwoToneWailPcm(sampleRate: Int, durationMs: Int): ShortArray {
            val totalSamples = (sampleRate * durationMs) / 1000
            val out = ShortArray(totalSamples)
            var phase = 0.0
            for (i in 0 until totalSamples) {
                val tSec = i.toDouble() / sampleRate
                // Alternate/wail twice per second between 820 Hz and 1240 Hz
                val lfo = 0.5 * (1.0 + sin(2.0 * PI * 2.0 * tSec))
                val freq = 820.0 + lfo * 420.0
                phase += 2.0 * PI * freq / sampleRate
                out[i] = (sin(phase) * Short.MAX_VALUE * 0.92).toInt().toShort()
            }
            return out
        }
    }
}
