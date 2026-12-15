package app.saakshi.rescue

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import app.saakshi.core.AppLanguage
import app.saakshi.core.CprPacer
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
import kotlin.math.exp
import kotlin.math.sin

/**
 * Drives the 110 BPM CPR metronome click via AudioTrack and spoken compression counts via AudioGuide.
 */
class CprAudioPlayer(
    private val audioGuide: AudioGuide,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val pacer = CprPacer()
    private var job: Job? = null

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _beatCount = MutableStateFlow(0)
    val beatCount: StateFlow<Int> = _beatCount.asStateFlow()

    private val _cycleNumber = MutableStateFlow(1)
    val cycleNumber: StateFlow<Int> = _cycleNumber.asStateFlow()

    private val _includeRescueBreaths = MutableStateFlow(false)
    val includeRescueBreaths: StateFlow<Boolean> = _includeRescueBreaths.asStateFlow()

    fun setIncludeRescueBreaths(include: Boolean) {
        _includeRescueBreaths.value = include
        pacer.includeRescueBreaths = include
    }

    fun start(languageProvider: () -> AppLanguage) {
        if (_isRunning.value) return
        _isRunning.value = true
        pacer.reset()
        pacer.includeRescueBreaths = _includeRescueBreaths.value

        job = scope.launch {
            val sampleRate = 22_050
            val clickPcm = generateClickPcm(sampleRate)
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(clickPcm.size * 2)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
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

            runCatching { track?.write(clickPcm, 0, clickPcm.size) }

            try {
                while (isActive && _isRunning.value) {
                    val now = System.nanoTime()
                    val beat = pacer.pollBeat(now)
                    if (beat != null) {
                        _beatCount.value = beat.beatIndex
                        _cycleNumber.value = beat.cycleNumber

                        runCatching {
                            track?.stop()
                            track?.reloadStaticData()
                            track?.play()
                        }

                        // Speak counts 1..30 (every beat on 1, 5, 10.. or every count concisely)
                        val lang = languageProvider()
                        if (beat.promptTwoBreaths) {
                            val breathsPrompt = when (lang) {
                                AppLanguage.HINDI -> "तीस। दो साँस दें।"
                                AppLanguage.TELUGU -> "ముప్పై. రెండు శ్వాసలు ఇవ్వండి."
                                AppLanguage.ENGLISH -> "30. Give two breaths."
                            }
                            audioGuide.speakCprPrompt(breathsPrompt, lang)
                        } else {
                            audioGuide.speakCprPrompt(beat.beatIndex.toString(), lang)
                        }
                    }

                    val waitMs = pacer.nextBeatDelayMs(System.nanoTime()).coerceIn(5L, 40L)
                    delay(waitMs)
                }
            } finally {
                runCatching {
                    track?.stop()
                    track?.release()
                }
            }
        }
    }

    fun stop() {
        if (!_isRunning.value) return
        _isRunning.value = false
        job?.cancel()
        job = null
        _beatCount.value = 0
    }

    private fun generateClickPcm(sampleRate: Int): ShortArray {
        val len = (sampleRate * 35) / 1000 // crisp 35 ms click
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 95.0)
            out[i] = (sin(2.0 * PI * 1100.0 * t) * env * Short.MAX_VALUE * 0.9).toInt().toShort()
        }
        return out
    }
}
