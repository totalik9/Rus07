package com.rus07.app.audio

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.rus07.app.data.UserProgressRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

enum class TtsStatus {
    INITIALIZING,
    READY,
    MISSING_RUSSIAN_VOICE,
    UNAVAILABLE
}

/**
 * Cleans Russian study strings before sending them to TTS so linguistic notes,
 * arrows, and trailing ellipses sound natural.
 */
object TtsTextSanitizer {
    private val parenNoteRegex = Regex("\\s*\\([^)]*\\)")
    private val arrowRegex = Regex("\\s*→\\s*")
    private val multiSpaceRegex = Regex("\\s{2,}")

    fun sanitize(raw: String): String {
        return raw
            .replace("\u0301", "")
            .replace(parenNoteRegex, "")
            .replace(arrowRegex, ", ")
            .replace("…", "")
            .replace("...", "")
            .replace(multiSpaceRegex, " ")
            .trim()
    }
}

/**
 * On-device Russian speech engine wrapping Android's TextToSpeech (ru-RU).
 * Supports cold-start pending utterance queuing, accurate per-utterance playing state,
 * configurable speech rate, slow replay, and sequential lesson auto-play.
 */
@Singleton
class AudioEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val progressRepo: UserProgressRepository
) {
    private data class PendingSpeech(val displayText: String, val rateOverride: Float?)

    private val _playingText = MutableStateFlow<String?>(null)
    val playingText: StateFlow<String?> = _playingText.asStateFlow()

    private val _isPlayingSequence = MutableStateFlow(false)
    val isPlayingSequence: StateFlow<Boolean> = _isPlayingSequence.asStateFlow()

    private val _ttsStatus = MutableStateFlow(TtsStatus.INITIALIZING)
    val ttsStatus: StateFlow<TtsStatus> = _ttsStatus.asStateFlow()

    private val ttsLock = Any()
    private val utteranceCounter = AtomicLong(0L)
    private val utteranceTexts = ConcurrentHashMap<String, String>()
    private val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val speechAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val audioFocusRequest: AudioFocusRequest =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(speechAudioAttributes)
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                    stop()
                }
            }
            .build()

    @Volatile private var hasAudioFocus = false
    @Volatile private var tts: TextToSpeech? = null
    @Volatile private var initialized = false
    @Volatile private var lastUtteranceId: String? = null
    @Volatile private var pendingSpeech: PendingSpeech? = null
    @Volatile private var cachedLocale: Locale = Locale.forLanguageTag("ru-RU")

    init {
        ensureTts()
    }

    fun setLocale(locale: Locale = Locale.forLanguageTag("ru-RU")) {
        cachedLocale = locale
        tts?.let { if (initialized) applyLocale(it, locale) }
    }

    fun playTargetLanguage(text: String, rateOverride: Float? = null) {
        if (text.isBlank()) return
        _isPlayingSequence.value = false
        val engine = ensureTts()
        if (engine == null || !initialized) {
            pendingSpeech = PendingSpeech(text, rateOverride)
            _playingText.value = text
            return
        }
        speakSingle(engine, text, rateOverride)
    }

    fun togglePlay(text: String, rateOverride: Float? = null) {
        if (_playingText.value == text && rateOverride == null) {
            stop()
        } else {
            playTargetLanguage(text, rateOverride)
        }
    }

    fun playSequence(texts: List<String>, pauseMs: Long = 450L) {
        val valid = texts.filter { it.isNotBlank() }
        if (valid.isEmpty()) return
        val engine = ensureTts() ?: return
        if (!initialized) {
            playTargetLanguage(valid.first())
            return
        }
        if (_ttsStatus.value != TtsStatus.READY) {
            applyLocale(engine, cachedLocale)
        }
        utteranceTexts.clear()
        engine.stop()
        requestAudioFocus()
        _isPlayingSequence.value = true
        val rate = progressRepo.progress.value.speechSpeed.rate
        engine.setSpeechRate(rate)
        engine.setPitch(1.0f)

        var queuedAny = false
        val sanitized = valid.mapNotNull { displayText ->
            val spoken = TtsTextSanitizer.sanitize(displayText)
            if (spoken.isBlank()) null else displayText to spoken
        }
        if (sanitized.isEmpty()) {
            _isPlayingSequence.value = false
            abandonAudioFocus()
            return
        }

        sanitized.forEachIndexed { index, (displayText, spoken) ->
            val id = nextUtteranceId()
            utteranceTexts[id] = displayText
            lastUtteranceId = id
            val mode = if (!queuedAny) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            if (!queuedAny) {
                _playingText.value = displayText
                queuedAny = true
            }
            engine.speak(spoken, mode, null, id)
            if (index < sanitized.lastIndex) {
                engine.playSilentUtterance(pauseMs.coerceAtLeast(150L), TextToSpeech.QUEUE_ADD, nextUtteranceId())
            }
        }
    }

    fun stop() {
        pendingSpeech = null
        utteranceTexts.clear()
        lastUtteranceId = null
        tts?.stop()
        abandonAudioFocus()
        _playingText.value = null
        _isPlayingSequence.value = false
    }

    fun refreshVoiceStatus() {
        val engine = tts
        when {
            engine != null && initialized -> applyLocale(engine, cachedLocale)
            _ttsStatus.value == TtsStatus.UNAVAILABLE -> {
                synchronized(ttsLock) {
                    tts?.shutdown()
                    tts = null
                    initialized = false
                }
                ensureTts()
            }
            engine == null -> ensureTts()
        }
    }

    fun openTtsSettings(activityContext: Context): Boolean {
        val intents = listOf(
            Intent("com.android.settings.TTS_SETTINGS"),
            Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
        )
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = intent.resolveActivity(activityContext.packageManager)
            if (resolved != null) {
                activityContext.startActivity(intent)
                return true
            }
        }
        return false
    }

    fun release() {
        synchronized(ttsLock) {
            stop()
            tts?.shutdown()
            tts = null
            initialized = false
            _ttsStatus.value = TtsStatus.INITIALIZING
        }
    }

    private fun ensureTts(): TextToSpeech? {
        tts?.let { return it }
        synchronized(ttsLock) {
            tts?.let { return it }
            _ttsStatus.value = TtsStatus.INITIALIZING
            val created = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    initialized = true
                    engine.setAudioAttributes(speechAudioAttributes)
                    registerListener(engine)
                    applyLocale(engine, cachedLocale)
                    val pending = pendingSpeech
                    pendingSpeech = null
                    if (pending != null) {
                        speakSingle(engine, pending.displayText, pending.rateOverride)
                    }
                } else {
                    initialized = false
                    pendingSpeech = null
                    _playingText.value = null
                    _ttsStatus.value = TtsStatus.UNAVAILABLE
                }
            }
            tts = created
            return created
        }
    }

    private fun registerListener(engine: TextToSpeech) {
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val display = utteranceId?.let { utteranceTexts[it] }
                if (display != null) {
                    _playingText.value = display
                }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId != null) {
                    utteranceTexts.remove(utteranceId)
                    if (utteranceId == lastUtteranceId) {
                        abandonAudioFocus()
                        _playingText.value = null
                        _isPlayingSequence.value = false
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handleError(utteranceId)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                handleError(utteranceId)
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                if (utteranceId != null) {
                    utteranceTexts.remove(utteranceId)
                    if (utteranceId == lastUtteranceId && !interrupted) {
                        abandonAudioFocus()
                        _playingText.value = null
                        _isPlayingSequence.value = false
                    }
                }
            }
        })
    }

    private fun handleError(utteranceId: String?) {
        if (utteranceId != null) {
            utteranceTexts.remove(utteranceId)
        }
        if (utteranceId == null || utteranceId == lastUtteranceId) {
            abandonAudioFocus()
            _playingText.value = null
            _isPlayingSequence.value = false
        }
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        val res = runCatching { am.requestAudioFocus(audioFocusRequest) }.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        if (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            hasAudioFocus = true
        }
    }

    private fun abandonAudioFocus() {
        if (!hasAudioFocus) return
        hasAudioFocus = false
        runCatching { audioManager?.abandonAudioFocusRequest(audioFocusRequest) }
    }

    private fun applyLocale(engine: TextToSpeech, locale: Locale) {
        val result = engine.setLanguage(locale)
        _ttsStatus.value = when (result) {
            TextToSpeech.LANG_MISSING_DATA, TextToSpeech.LANG_NOT_SUPPORTED -> TtsStatus.MISSING_RUSSIAN_VOICE
            else -> TtsStatus.READY
        }
    }

    private fun speakSingle(engine: TextToSpeech, displayText: String, rateOverride: Float?) {
        val spoken = TtsTextSanitizer.sanitize(displayText)
        if (spoken.isBlank()) {
            _playingText.value = null
            return
        }
        if (_ttsStatus.value != TtsStatus.READY) {
            applyLocale(engine, cachedLocale)
        }
        requestAudioFocus()
        val rate = rateOverride ?: progressRepo.progress.value.speechSpeed.rate
        engine.setSpeechRate(rate)
        engine.setPitch(1.0f)
        utteranceTexts.clear()
        val id = nextUtteranceId()
        utteranceTexts[id] = displayText
        lastUtteranceId = id
        _playingText.value = displayText
        engine.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    private fun nextUtteranceId(): String = "rus07_${utteranceCounter.incrementAndGet()}"
}
