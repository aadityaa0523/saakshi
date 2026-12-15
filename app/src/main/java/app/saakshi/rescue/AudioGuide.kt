package app.saakshi.rescue

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import app.saakshi.core.AppLanguage
import app.saakshi.core.ScriptLine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Speaks fixed script lines via bundled asset clips first (assets/audio/{lang}/{id}.mp3),
 * falling back to offline TextToSpeech in the requested locale, then English + on-screen text.
 */
class AudioGuide(private val context: Context) : TextToSpeech.OnInitListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var mediaPlayer: MediaPlayer? = null
    private var duckJob: Job? = null
    private var isDucked = false

    private val _voiceFallbackNotice = MutableStateFlow<String?>(null)
    val voiceFallbackNotice: StateFlow<String?> = _voiceFallbackNotice.asStateFlow()

    init {
        tts = runCatching { TextToSpeech(context.applicationContext, this) }.getOrNull()
    }

    override fun onInit(status: Int) {
        ttsReady = (status == TextToSpeech.SUCCESS)
    }

    fun playScriptLine(line: ScriptLine, language: AppLanguage) {
        stopActivePlayback()

        // 1. Prefer bundled recorded audio clip if present in assets/audio/{lang}/{id}.mp3
        val assetPath = "audio/${language.code}/${line.id}.mp3"
        val playedClip = runCatching {
            context.assets.openFd(assetPath).use { afd ->
                val mp = MediaPlayer()
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                val vol = if (isDucked) 0.25f else 1.0f
                mp.setVolume(vol, vol)
                mp.setOnCompletionListener { player ->
                    runCatching { player.release() }
                    if (mediaPlayer === player) mediaPlayer = null
                }
                mp.prepare()
                mp.start()
                mediaPlayer = mp
            }
            true
        }.getOrDefault(false)

        if (playedClip) {
            _voiceFallbackNotice.value = null
            return
        }

        // 2. Fallback to Android TextToSpeech with matching locale -> English fallback
        speakWithFallback(line, language)
    }

    fun speakRaw(
        text: String,
        language: AppLanguage,
        maxMediaVolume: Boolean = false,
        utteranceId: String = "saakshi_raw",
    ) {
        stopActivePlayback()
        if (maxMediaVolume) {
            runCatching {
                val am = context.getSystemService(AudioManager::class.java) ?: return@runCatching
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = true
                am.setStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    am.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
                    0,
                )
            }
        }
        if (!ttsReady) {
            _voiceFallbackNotice.value = "TTS engine unavailable — showing text on screen."
            return
        }
        val engine = tts ?: return
        val locale = localeFor(language)
        val avail = runCatching { engine.isLanguageAvailable(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (avail >= TextToSpeech.LANG_AVAILABLE) {
            engine.language = locale
            _voiceFallbackNotice.value = null
        } else {
            engine.language = Locale.ENGLISH
            if (language != AppLanguage.ENGLISH) {
                _voiceFallbackNotice.value = "${language.displayName} offline TTS missing — using screen text."
            }
        }
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, if (isDucked) 0.25f else 1.0f)
        }
        runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        }
    }

    fun speakCprPrompt(text: String, language: AppLanguage) {
        if (!ttsReady) return
        val engine = tts ?: return
        val locale = localeFor(language)
        val avail = runCatching { engine.isLanguageAvailable(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        engine.language = if (avail >= TextToSpeech.LANG_AVAILABLE) locale else Locale.ENGLISH
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, if (isDucked) 0.25f else 1.0f)
        }
        runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, "cpr_count")
        }
    }

    fun duck(durationMs: Long = 8_000L) {
        isDucked = true
        runCatching { mediaPlayer?.setVolume(0.25f, 0.25f) }
        duckJob?.cancel()
        duckJob = scope.launch {
            delay(durationMs)
            isDucked = false
            runCatching { mediaPlayer?.setVolume(1.0f, 1.0f) }
        }
    }

    fun stopActivePlayback() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        duckJob?.cancel()
        stopActivePlayback()
        runCatching { tts?.shutdown() }
        tts = null
        ttsReady = false
    }

    private fun speakWithFallback(line: ScriptLine, language: AppLanguage) {
        if (!ttsReady) {
            _voiceFallbackNotice.value = "Voice engine initializing — read instructions on screen."
            return
        }
        val engine = tts ?: return
        val desiredLocale = localeFor(language)
        val available = runCatching { engine.isLanguageAvailable(desiredLocale) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)

        val spokenText: String
        if (available >= TextToSpeech.LANG_AVAILABLE) {
            engine.language = desiredLocale
            spokenText = line.textFor(language)
            _voiceFallbackNotice.value = null
        } else {
            engine.language = Locale.ENGLISH
            spokenText = line.textFor(AppLanguage.ENGLISH)
            if (language != AppLanguage.ENGLISH) {
                _voiceFallbackNotice.value =
                    "${language.displayName} offline voice missing — playing English audio, showing ${language.shortLabel} text."
            } else {
                _voiceFallbackNotice.value = null
            }
        }

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, if (isDucked) 0.25f else 1.0f)
        }
        runCatching {
            engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, params, "line_${line.id}")
        }
    }

    private fun localeFor(language: AppLanguage): Locale = when (language) {
        AppLanguage.ENGLISH -> Locale.ENGLISH
        AppLanguage.HINDI -> Locale.forLanguageTag("hi-IN")
        AppLanguage.TELUGU -> Locale.forLanguageTag("te-IN")
    }
}
