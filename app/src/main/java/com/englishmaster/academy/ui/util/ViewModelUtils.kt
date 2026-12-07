package com.englishmaster.academy.ui.util

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.englishmaster.academy.core.audio.AcademySpeaker
import com.englishmaster.academy.core.audio.SpeechOutcome
import com.englishmaster.academy.core.common.Accent
import com.englishmaster.academy.di.AppContainer
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

fun formatMinutes(totalSeconds: Long): String {
    val mins = totalSeconds / 60
    return if (mins < 60) "${mins}m" else "${mins / 60}h ${mins % 60}m"
}

fun formatClock(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", s / 60, s % 60)
}

fun formatMs(ms: Long): String = formatClock((ms / 1000L).toInt())

fun Int.percentOf(total: Int): Int = if (total <= 0) 0 else ((this * 100f) / total).roundToInt()

/**
 * Inline ViewModel factory bound explicitly to an [AppContainer]; avoids any DI framework.
 *
 * Passing [container] directly is essential inside Navigation Compose: each `composable` destination is hosted by a
 * `NavBackStackEntry` ViewModelStoreOwner whose `defaultViewModelCreationExtras` does NOT inherit overrides from
 * `MainActivity`. Looking up a custom CreationExtras key there crashed immediately after onboarding ("Start learning")
 * with `AppContainer missing from CreationExtras`.
 */
inline fun <reified VM : ViewModel> academyFactory(
    container: AppContainer,
    crossinline create: (AppContainer) -> VM
): ViewModelProvider.Factory = viewModelFactory {
    initializer { create(container) }
}

object AcademyViewModelKeys {
    val CONTAINER = object : CreationExtras.Key<AppContainer> {}
    val PROFILE_ID = object : CreationExtras.Key<String?> {}
}

/** Base ViewModel providing per-screen audio playback + TTS fallback and transient user messages. */
abstract class AcademyViewModel(
    protected val container: AppContainer
) : ViewModel() {
    protected val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _accent = MutableStateFlow(Accent.US)
    private val _ttsRate = MutableStateFlow(1.0f)
    private val speakerDelegate = lazy {
        container.createSpeaker(viewModelScope, accentProvider = { _accent.value }, rateProvider = { _ttsRate.value })
    }
    val speaker: AcademySpeaker by speakerDelegate

    init {
        viewModelScope.launch {
            container.preferences.preferences.collect { p ->
                _accent.value = p.accent
                _ttsRate.value = p.ttsSpeechRate
            }
        }
    }

    fun notifyUser(text: String) {
        _messages.tryEmit(text)
    }

    fun playTextOrAsset(assetUs: String?, assetGb: String?, fallbackText: String) {
        val outcome = speaker.playWord(assetUs, assetGb, fallbackText)
        if (outcome == SpeechOutcome.UNAVAILABLE_OFFLINE_VOICE) {
            notifyUser("No bundled clip for this text and no offline system voice found. Install an offline English TTS voice in Android settings.")
        }
    }

    fun playAssetOrText(asset: String?, fallbackText: String) {
        val outcome = speaker.playAssetOrSpeak(asset, fallbackText)
        if (outcome == SpeechOutcome.UNAVAILABLE_OFFLINE_VOICE) {
            notifyUser("Install an offline English TTS voice in Android settings to hear custom text.")
        }
    }

    fun launchSafe(onError: ((Throwable) -> Unit)? = null, block: suspend () -> Unit) {
        launchJob(onError, block)
    }

    /** Same cancellation-safe semantics as [launchSafe], returning the [Job] when a screen must supersede in-flight loads. */
    protected fun launchJob(onError: ((Throwable) -> Unit)? = null, block: suspend () -> Unit): Job =
        viewModelScope.launch {
            try {
                block()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (onError != null) onError(t) else notifyUser(t.message ?: "Something went wrong")
            }
        }

    override fun onCleared() {
        if (speakerDelegate.isInitialized()) speakerDelegate.value.stop()
        super.onCleared()
    }
}
