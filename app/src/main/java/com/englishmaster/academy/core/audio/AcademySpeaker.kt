package com.englishmaster.academy.core.audio

import com.englishmaster.academy.core.common.Accent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/**
 * Per-screen speech facade: plays bundled studio MP3s when available (US/GB aware) and falls back to
 * the device's offline TextToSpeech engine for arbitrary learner text. Exposes whether a fallback
 * notice should be shown when neither bundled audio nor an offline system voice is available.
 */
class AcademySpeaker(
    private val player: AudioPlaybackController,
    private val tts: TtsManager,
    private val accentProvider: () -> Accent,
    private val rateProvider: () -> Float = { 1.0f }
) {
    val playbackState: StateFlow<AudioPlaybackState> = player.state
    val ttsState: StateFlow<TtsState> = tts.state

    fun playWord(usAsset: String?, gbAsset: String?, fallbackText: String, accent: Accent = accentProvider()): SpeechOutcome {
        val asset = if (accent == Accent.GB) gbAsset ?: usAsset else usAsset ?: gbAsset
        if (!asset.isNullOrBlank()) {
            tts.stop()
            player.playAsset(asset)
            return SpeechOutcome.BUNDLED_AUDIO
        }
        return speakText(fallbackText, accent)
    }

    fun playAssetOrSpeak(assetPath: String?, fallbackText: String, accent: Accent = accentProvider()): SpeechOutcome {
        if (!assetPath.isNullOrBlank()) {
            tts.stop()
            player.playAsset(assetPath)
            return SpeechOutcome.BUNDLED_AUDIO
        }
        return speakText(fallbackText, accent)
    }

    fun playAsset(assetPath: String, startMs: Int = 0) {
        tts.stop()
        player.playAsset(assetPath, startMs = startMs)
    }

    fun playFile(file: java.io.File) {
        tts.stop()
        player.playFile(file)
    }

    fun speakText(text: String, accent: Accent = accentProvider()): SpeechOutcome {
        player.pause()
        val ok = tts.speak(text, accent = accent, rate = rateProvider())
        return if (ok) SpeechOutcome.DEVICE_TTS else SpeechOutcome.UNAVAILABLE_OFFLINE_VOICE
    }

    fun togglePlayPause() {
        tts.stop()
        player.togglePlayPause()
    }

    fun pause() {
        tts.stop()
        player.pause()
    }

    fun seekTo(positionMs: Int) = player.seekTo(positionMs)
    fun skipBy(deltaMs: Int) = player.skipBy(deltaMs)
    fun cycleSpeed(): Float = player.cycleSpeed()
    fun setLoopRange(range: Pair<Int, Int>?) = player.setLoopRange(range)

    fun stop() {
        tts.stop()
        player.stop()
    }
}

enum class SpeechOutcome { BUNDLED_AUDIO, DEVICE_TTS, UNAVAILABLE_OFFLINE_VOICE }
