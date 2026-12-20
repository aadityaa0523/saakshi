package app.saakshi.rescue

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Debug
import android.util.Log
import androidx.core.content.ContextCompat
import app.saakshi.speech.ModelLocator
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Offline Silero VAD listener active only while in RESCUE.
 * Pauses the siren for 8 s and ducks audio when speech starts; forwards speech segments to callback.
 */
class VadListener(
    private val context: Context,
    private val onSpeechStarted: () -> Unit,
    private val onSpeechSegment: (FloatArray) -> Unit,
    private val onTelemetry: (String) -> Unit = {},
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var vad: Vad? = null
    private var audioRecord: AudioRecord? = null

    @Volatile
    var isRunning: Boolean = false
        private set

    fun start() {
        if (isRunning) return
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            onTelemetry("Speech AI skipped: RECORD_AUDIO permission not granted.")
            return
        }

        val vadPath = ModelLocator.resolveModelPath(context, ModelLocator.SILERO_VAD_FILE)
        if (vadPath == null) {
            onTelemetry("Silero VAD model (${ModelLocator.SILERO_VAD_FILE}) not present; mic VAD skipped.")
            return
        }

        val ramBeforeKb = Debug.getNativeHeapAllocatedSize() / 1024L
        val startMs = System.currentTimeMillis()
        val loadedVad = runCatching {
            val vadConfig = VadModelConfig(
                sileroVadModelConfig = SileroVadModelConfig(
                    model = vadPath,
                    threshold = 0.5f,
                    minSilenceDuration = 0.5f,
                    minSpeechDuration = 0.25f,
                    windowSize = 512,
                ),
                sampleRate = SAMPLE_RATE,
                numThreads = 1,
                provider = "cpu",
                debug = false,
            )
            Vad(config = vadConfig)
        }.getOrNull()

        if (loadedVad == null) {
            onTelemetry("Failed to initialize Silero VAD.")
            return
        }
        vad = loadedVad

        val loadMs = System.currentTimeMillis() - startMs
        val ramDeltaKb = ((Debug.getNativeHeapAllocatedSize() / 1024L) - ramBeforeKb).coerceAtLeast(0L)
        val msg = "Silero VAD loaded in ${loadMs}ms (native heap +${ramDeltaKb} KB)"
        Log.i(TAG, msg)
        onTelemetry(msg)

        val minBufShorts = (AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ) / 2).coerceAtLeast(1024)

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBufShorts * 2,
            )
        }.getOrNull()

        if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder?.release() }
            runCatching { vad?.release() }
            vad = null
            onTelemetry("AudioRecord unavailable (locked/in-use); beacon & guide continue.")
            return
        }

        audioRecord = recorder
        isRunning = true
        runCatching { recorder.startRecording() }.onFailure {
            stop()
            return
        }

        job = scope.launch {
            val shortBuf = ShortArray(512)
            var speechSignaled = false
            try {
                while (isActive && isRunning) {
                    val read = recorder.read(shortBuf, 0, shortBuf.size)
                    if (read < 0) break
                    if (read == 0) continue
                    val floats = FloatArray(read) { i -> shortBuf[i] / 32768.0f }
                    loadedVad.acceptWaveform(floats)

                    if (loadedVad.isSpeechDetected() && !speechSignaled) {
                        speechSignaled = true
                        onSpeechStarted()
                    } else if (!loadedVad.isSpeechDetected()) {
                        speechSignaled = false
                    }

                    while (!loadedVad.empty()) {
                        val segment = loadedVad.front()
                        loadedVad.pop()
                        if (segment.samples.isNotEmpty()) {
                            onSpeechSegment(segment.samples)
                        }
                    }
                }
            } catch (_: Throwable) {
                // Never crash rescue loop if AudioRecord stops unexpectedly.
            }
        }
    }

    fun stop() {
        isRunning = false
        val worker = job
        val model = vad
        val recorder = audioRecord
        job = null
        audioRecord = null
        vad = null
        worker?.cancel()
        runCatching { recorder?.stop() }
        // Native speech reads can still be in flight after cancellation.
        fun release() {
            runCatching { recorder?.release() }
            runCatching { model?.release() }
        }
        if (worker != null) worker.invokeOnCompletion { release() } else release()
    }

    companion object {
        private const val TAG = "SaakshiVad"
        const val SAMPLE_RATE = 16_000
    }
}
