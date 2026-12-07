package com.englishmaster.academy.core.audio

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.englishmaster.academy.core.common.Accent
import java.io.File
import java.util.Locale
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Honest capability model:
 * - ON_DEVICE_RECOGNITION: Android confirms an offline recognizer is installed -> transcript word-match check possible offline.
 * - RECOGNIZER_UNVERIFIED_OFFLINE: a recognizer exists but offline support cannot be guaranteed (often needs a downloaded voice pack).
 * - SELF_RECORDING_ONLY: record yourself and compare side-by-side with bundled model audio + a self-assessment rubric.
 *
 * We NEVER claim to grade phonetic pronunciation unless an actual recognition engine returned a transcript,
 * and even then we label the result as "word match", not an acoustic phoneme score.
 */
enum class SpeechCapability {
    ON_DEVICE_RECOGNITION,
    RECOGNIZER_UNVERIFIED_OFFLINE,
    SELF_RECORDING_ONLY
}

data class SpeechAssessmentResult(
    val targetText: String,
    val recognizedTranscript: String,
    val wordMatchPercent: Int,
    val matchedWords: List<String>,
    val missedWords: List<String>,
    val notice: String
)

class SpeechPracticeManager(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var currentRecordingFile: File? = null

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun hasMicrophoneHardware(): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_AUDIO_MICROPHONE)

    fun detectCapability(): SpeechCapability {
        if (!hasMicrophoneHardware()) return SpeechCapability.SELF_RECORDING_ONLY
        val recognizerAvailable = runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
        if (!recognizerAvailable) return SpeechCapability.SELF_RECORDING_ONLY
        val onDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
        } else {
            false
        }
        return if (onDevice) SpeechCapability.ON_DEVICE_RECOGNITION else SpeechCapability.RECOGNIZER_UNVERIFIED_OFFLINE
    }

    fun startSelfRecording(): File {
        stopSelfRecording()
        val dir = File(context.cacheDir, "speaking_practice").apply { mkdirs() }
        val outFile = File(dir, "practice_${System.currentTimeMillis()}.m4a")
        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mediaRecorder.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(96_000)
            setAudioSamplingRate(44_100)
            setOutputFile(outFile.absolutePath)
            prepare()
            start()
        }
        recorder = mediaRecorder
        currentRecordingFile = outFile
        return outFile
    }

    fun stopSelfRecording(): File? {
        val active = recorder ?: return currentRecordingFile?.takeIf { it.exists() }
        return try {
            active.stop()
            active.reset()
            active.release()
            recorder = null
            currentRecordingFile?.takeIf { it.exists() && it.length() > 0 }
        } catch (_: RuntimeException) {
            active.reset()
            active.release()
            recorder = null
            currentRecordingFile?.delete()
            null
        }
    }

    fun deletePracticeRecordings() {
        runCatching { File(context.cacheDir, "speaking_practice").deleteRecursively() }
        currentRecordingFile = null
    }

    /**
     * Runs Android speech recognition. Forces on-device processing when the device supports it.
     * Returns null if recognition fails (e.g. airplane mode on a cloud-only recognizer), so the UI
     * can transparently switch to self-recording without inventing a score.
     */
    suspend fun recognizeOnce(targetText: String, accent: Accent): SpeechAssessmentResult? {
        if (!hasMicPermission()) return null
        val capability = detectCapability()
        if (capability == SpeechCapability.SELF_RECORDING_ONLY) return null

        val transcript = suspendCancellableCoroutine<String?> { cont ->
            val recognizer = try {
                if (capability == SpeechCapability.ON_DEVICE_RECOGNITION && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                } else {
                    SpeechRecognizer.createSpeechRecognizer(context)
                }
            } catch (_: Exception) {
                cont.resume(null)
                return@suspendCancellableCoroutine
            }
            var finished = false
            fun finish(value: String?) {
                if (!finished) {
                    finished = true
                    runCatching { recognizer.destroy() }
                    if (cont.isActive) cont.resume(value)
                }
            }
            cont.invokeOnCancellation { finish(null) }
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onError(error: Int) = finish(null)
                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    finish(matches?.firstOrNull())
                }
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (accent == Accent.US) "en-US" else "en-GB")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, if (accent == Accent.US) "en-US" else "en-GB")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            runCatching { recognizer.startListening(intent) }.onFailure { finish(null) }
        } ?: return null

        return scoreTranscript(targetText, transcript)
    }

    companion object {
        /** Deterministic, transparent word-overlap check (NOT a phonetic pronunciation score). */
        fun scoreTranscript(targetText: String, transcript: String): SpeechAssessmentResult {
            val normalize = { s: String ->
                s.lowercase(Locale.ROOT)
                    .replace(Regex("[^a-z0-9'\\s]"), " ")
                    .split(Regex("\\s+"))
                    .filter { it.isNotBlank() }
            }
            val targetWords = normalize(targetText)
            val spokenWords = normalize(transcript)
            val remaining = spokenWords.toMutableList()
            val matched = mutableListOf<String>()
            val missed = mutableListOf<String>()
            for (word in targetWords) {
                val idx = remaining.indexOfFirst { it == word || levenshteinWithinOne(it, word) }
                if (idx >= 0) {
                    matched.add(word)
                    remaining.removeAt(idx)
                } else {
                    missed.add(word)
                }
            }
            val pct = if (targetWords.isEmpty()) 0 else (matched.size * 100) / targetWords.size
            return SpeechAssessmentResult(
                targetText = targetText,
                recognizedTranscript = transcript,
                wordMatchPercent = pct,
                matchedWords = matched,
                missedWords = missed,
                notice = "Transcript word match from Android's on-device recognizer. This checks whether your words were understood; it is not a phonetic accent or pronunciation grade."
            )
        }

        private fun levenshteinWithinOne(a: String, b: String): Boolean {
            if (a == b) return true
            if (a.length <= 3 || b.length <= 3) return false
            if (kotlin.math.abs(a.length - b.length) > 1) return false
            var i = 0
            var j = 0
            var edits = 0
            while (i < a.length && j < b.length) {
                if (a[i] == b[j]) {
                    i++; j++
                } else {
                    edits++
                    if (edits > 1) return false
                    when {
                        a.length > b.length -> i++
                        b.length > a.length -> j++
                        else -> { i++; j++ }
                    }
                }
            }
            return true
        }
    }
}
