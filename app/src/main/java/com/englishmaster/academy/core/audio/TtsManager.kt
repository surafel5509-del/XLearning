package com.englishmaster.academy.core.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.englishmaster.academy.core.common.Accent
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class TtsAvailability {
    INITIALIZING,
    READY,
    MISSING_LANGUAGE_VOICE,
    ENGINE_UNAVAILABLE,
    ERROR
}

data class TtsState(
    val availability: TtsAvailability = TtsAvailability.INITIALIZING,
    val isSpeaking: Boolean = false,
    val currentText: String? = null,
    val defaultRate: Float = 1.0f,
    val offlineVoiceInstalledUs: Boolean = false,
    val offlineVoiceInstalledGb: Boolean = false,
    val statusMessage: String? = null
)

/**
 * Wraps Android's on-device TextToSpeech engine for arbitrary words and sentences that do not
 * have a bundled studio file. Explicitly reports when an offline voice is missing so callers can
 * fall back to bundled audio or guide the learner to install an offline system voice.
 */
class TtsManager(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var initialized = false

    private val _state = MutableStateFlow(TtsState())
    val state: StateFlow<TtsState> = _state.asStateFlow()

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext, this)
        }.onFailure {
            _state.update {
                it.copy(
                    availability = TtsAvailability.ENGINE_UNAVAILABLE,
                    statusMessage = "No Text-to-Speech engine is installed on this device. Bundled audio still works offline."
                )
            }
        }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            _state.update {
                it.copy(
                    availability = TtsAvailability.ENGINE_UNAVAILABLE,
                    statusMessage = "Text-to-Speech could not start. Bundled audio lessons remain fully available."
                )
            }
            return
        }
        initialized = true
        val engine = tts ?: return
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _state.update { it.copy(isSpeaking = true) }
            }

            override fun onDone(utteranceId: String?) {
                _state.update { it.copy(isSpeaking = false, currentText = null) }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _state.update { it.copy(isSpeaking = false, currentText = null) }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _state.update { it.copy(isSpeaking = false, currentText = null) }
            }
        })

        val usStatus = engine.isLanguageAvailable(Locale.US)
        val gbStatus = engine.isLanguageAvailable(Locale.UK)
        val supported = usStatus >= TextToSpeech.LANG_AVAILABLE || gbStatus >= TextToSpeech.LANG_AVAILABLE
        val usOffline = hasOfflineVoice(engine, Locale.US)
        val gbOffline = hasOfflineVoice(engine, Locale.UK)

        _state.update {
            it.copy(
                availability = if (supported) TtsAvailability.READY else TtsAvailability.MISSING_LANGUAGE_VOICE,
                offlineVoiceInstalledUs = usOffline,
                offlineVoiceInstalledGb = gbOffline,
                statusMessage = when {
                    !supported -> "No English TTS voice is installed. Install an offline English voice in Android Settings to hear custom text."
                    !usOffline && !gbOffline -> "English TTS is installed, but no offline voice pack was detected. Bundled lesson audio works offline."
                    else -> null
                }
            )
        }
    }

    fun speak(
        text: String,
        accent: Accent = Accent.US,
        rate: Float = _state.value.defaultRate,
        queueMode: Int = TextToSpeech.QUEUE_FLUSH
    ): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        val engine = tts
        if (!initialized || engine == null || _state.value.availability != TtsAvailability.READY) {
            return false
        }
        val locale = if (accent == Accent.US) Locale.US else Locale.UK
        val langResult = engine.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            _state.update {
                it.copy(
                    availability = TtsAvailability.MISSING_LANGUAGE_VOICE,
                    statusMessage = "The ${accent.labelEn} voice is not installed on this device."
                )
            }
            return false
        }
        selectMatchingVoice(engine, locale)
        engine.setSpeechRate(rate.coerceIn(0.5f, 1.6f))
        engine.setPitch(1.0f)
        _state.update { it.copy(currentText = trimmed, isSpeaking = true, defaultRate = rate) }
        val result = engine.speak(trimmed, queueMode, null, "ema-${UUID.randomUUID()}")
        if (result == TextToSpeech.ERROR) {
            _state.update { it.copy(isSpeaking = false, currentText = null) }
            return false
        }
        return true
    }

    fun stop() {
        tts?.stop()
        _state.update { it.copy(isSpeaking = false, currentText = null) }
    }

    fun shutdown() {
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        initialized = false
    }

    private fun hasOfflineVoice(engine: TextToSpeech, locale: Locale): Boolean =
        runCatching {
            engine.voices?.any { voice: Voice ->
                voice.locale.language == locale.language &&
                    (locale.country.isEmpty() || voice.locale.country == locale.country) &&
                    !voice.isNetworkConnectionRequired &&
                    voice.quality >= Voice.QUALITY_NORMAL
            } == true
        }.getOrDefault(false)

    private fun selectMatchingVoice(engine: TextToSpeech, locale: Locale) {
        runCatching {
            val candidates = engine.voices?.filter { v ->
                v.locale.language == locale.language &&
                    v.locale.country == locale.country &&
                    v.quality >= Voice.QUALITY_NORMAL
            } ?: return
            val best = candidates.sortedWith(
                compareBy<Voice> { it.isNetworkConnectionRequired }
                    .thenByDescending { it.quality }
            ).firstOrNull()
            if (best != null) engine.voice = best
        }
    }
}
