package com.englishmaster.academy.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import com.englishmaster.academy.core.common.DispatcherProvider
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AudioPlaybackState(
    val sourceKey: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val speed: Float = 1.0f,
    val errorMessage: String? = null
) {
    val progressFraction: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

/**
 * Offline audio player for bundled MP3 assets and locally recorded practice clips.
 * Supports 0.5x..1.5x speed, A/B loop for shadowing, seeking and instant replay.
 */
class AudioPlaybackController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val dispatchers: DispatcherProvider
) {
    private var player: MediaPlayer? = null
    private var tickerJob: Job? = null
    private var loopRange: Pair<Int, Int>? = null

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    val supportedSpeeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f)

    fun playAsset(assetPath: String, startMs: Int = 0, speed: Float = _state.value.speed) {
        val cleanPath = assetPath.removePrefix("assets/").removePrefix("assets://")
        playInternal(sourceKey = "asset:$cleanPath", startMs = startMs, speed = speed) { mp ->
            context.assets.openFd(cleanPath).use { afd ->
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
        }
    }

    fun playFile(file: File, startMs: Int = 0, speed: Float = _state.value.speed) {
        playInternal(sourceKey = "file:${file.absolutePath}", startMs = startMs, speed = speed) { mp ->
            mp.setDataSource(file.absolutePath)
        }
    }

    fun togglePlayPause() {
        val mp = player ?: return
        if (mp.isPlaying) pause() else resume()
    }

    fun pause() {
        player?.let { mp ->
            if (mp.isPlaying) {
                mp.pause()
                _state.update { it.copy(isPlaying = false, positionMs = mp.currentPosition) }
            }
        }
    }

    fun resume() {
        val mp = player ?: return
        if (!mp.isPlaying) {
            applySpeed(mp, _state.value.speed)
            mp.start()
            _state.update { it.copy(isPlaying = true) }
            startTicker()
        }
    }

    fun replay() {
        val mp = player ?: return
        val target = loopRange?.first ?: 0
        mp.seekTo(target)
        if (!mp.isPlaying) resume()
    }

    fun seekTo(positionMs: Int) {
        val mp = player ?: return
        val clamped = positionMs.coerceIn(0, _state.value.durationMs.coerceAtLeast(0))
        mp.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun skipBy(deltaMs: Int) {
        val mp = player ?: return
        seekTo(mp.currentPosition + deltaMs)
    }

    fun setSpeed(speed: Float) {
        val safe = speed.coerceIn(0.5f, 2.0f)
        player?.let { applySpeed(it, safe) }
        _state.update { it.copy(speed = safe) }
    }

    fun cycleSpeed(): Float {
        val speeds = supportedSpeeds
        val current = _state.value.speed
        val next = speeds.firstOrNull { it > current + 0.01f } ?: speeds.first()
        setSpeed(next)
        return next
    }

    fun setLoopRange(range: Pair<Int, Int>?) {
        loopRange = range?.takeIf { it.second > it.first }
    }

    fun stop() {
        tickerJob?.cancel()
        player?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            mp.reset()
            mp.release()
        }
        player = null
        loopRange = null
        _state.value = AudioPlaybackState(speed = _state.value.speed)
    }

    private fun playInternal(
        sourceKey: String,
        startMs: Int,
        speed: Float,
        configure: (MediaPlayer) -> Unit
    ) {
        stop()
        _state.update { it.copy(sourceKey = sourceKey, isBuffering = true, errorMessage = null, speed = speed) }
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                configure(this)
                setOnPreparedListener { prepared ->
                    val duration = prepared.duration.coerceAtLeast(0)
                    if (startMs > 0) prepared.seekTo(startMs.coerceAtMost(duration))
                    applySpeed(prepared, speed)
                    prepared.start()
                    _state.update {
                        it.copy(
                            isPlaying = true,
                            isBuffering = false,
                            durationMs = duration,
                            positionMs = startMs.coerceAtMost(duration)
                        )
                    }
                    startTicker()
                }
                setOnCompletionListener { completed ->
                    val range = loopRange
                    if (range != null) {
                        completed.seekTo(range.first)
                        completed.start()
                    } else {
                        _state.update { s ->
                            s.copy(isPlaying = false, positionMs = s.durationMs)
                        }
                    }
                }
                setOnErrorListener { _, what, extra ->
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            errorMessage = "Audio playback error ($what/$extra)"
                        )
                    }
                    true
                }
                prepareAsync()
            }
            player = mp
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "Unable to open audio: ${e.message ?: "missing asset"}"
                )
            }
        }
    }

    private fun applySpeed(mp: MediaPlayer, speed: Float) {
        runCatching {
            val wasPlaying = mp.isPlaying
            val params: PlaybackParams = mp.playbackParams ?: PlaybackParams()
            params.speed = speed
            mp.playbackParams = params
            if (!wasPlaying) mp.pause()
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch(dispatchers.main) {
            while (isActive) {
                val mp = player ?: break
                if (_state.value.isPlaying) {
                    val pos = mp.currentPosition
                    val range = loopRange
                    if (range != null && pos >= range.second) {
                        mp.seekTo(range.first)
                    }
                    _state.update { it.copy(positionMs = pos) }
                }
                delay(100)
            }
        }
    }
}
