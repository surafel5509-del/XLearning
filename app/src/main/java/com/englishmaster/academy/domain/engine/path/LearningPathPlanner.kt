package com.englishmaster.academy.domain.engine.path

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PathStopKind { LESSON, REVIEW_CHEST, UNIT_EXAM, LEVEL_FINAL }

enum class PathStopStatus { COMPLETED, CURRENT, OPEN, LOCKED }

data class PathLessonInput(
    val id: String,
    val title: String,
    val lessonNumber: Int,
    val xpReward: Int,
    val estimatedMinutes: Int,
    val completed: Boolean,
    val inProgress: Boolean = false,
    val bestScorePercent: Int? = null
)

data class LearningPathStop(
    val id: String,
    val kind: PathStopKind,
    val title: String,
    val stepIndex: Int,
    /** Horizontal sway in [-0.72, 0.72] of available half-width around the path centerline. */
    val swayFraction: Float,
    val status: PathStopStatus,
    val stars: Int = 0,
    val xpReward: Int = 0,
    val estimatedMinutes: Int = 0,
    /** 1-based index among real lessons inside the unit (null for chests/exams). */
    val lessonOrdinal: Int? = null,
    val lessonCount: Int = 0,
    val bestScorePercent: Int? = null,
    val inProgress: Boolean = false,
    /** True when a bundled character should stand beside this stop (deterministic, never on exam stops). */
    val showCompanion: Boolean = false
)

/**
 * Deterministic winding learning-path geometry & progression rules (pure JVM, no Android/Compose dependency).
 * Existing curriculum access rules are preserved: every real lesson stays tappable; the first unfinished lesson
 * is highlighted as CURRENT, finished lessons show 1–3 stars from their real best score, and review chests +
 * unit/level exam trophies punctuate the trail.
 */
object LearningPathPlanner {
    const val MAX_SWAY: Float = 0.72f
    const val CHEST_INTERVAL: Int = 2

    private val WAVE = floatArrayOf(0f, 0.48f, MAX_SWAY, 0.48f, 0f, -0.48f, -MAX_SWAY, -0.48f)

    fun swayForStep(stepIndex: Int): Float = WAVE[Math.floorMod(stepIndex, WAVE.size)]

    /** 0 stars when unfinished; otherwise 3 >= 90%, 2 >= 70%, 1 for any earlier completion (null score included). */
    fun starsFor(completed: Boolean, bestScorePercent: Int?): Int {
        if (!completed) return 0
        val score = bestScorePercent ?: return 1
        return when {
            score >= 90 -> 3
            score >= 70 -> 2
            else -> 1
        }.coerceIn(0, 3)
    }

    fun statusFor(index: Int, lessons: List<PathLessonInput>): PathStopStatus {
        val lsn = lessons[index]
        if (lsn.completed) return PathStopStatus.COMPLETED
        val firstOpen = lessons.indexOfFirst { !it.completed }
        return if (index == firstOpen) PathStopStatus.CURRENT else PathStopStatus.OPEN
    }

    fun buildUnitStops(
        unitId: String,
        unitTitle: String,
        lessons: List<PathLessonInput>,
        startingStep: Int = 0,
        examId: String? = null,
        examTitle: String = "",
        examPassed: Boolean = false
    ): List<LearningPathStop> {
        val stops = mutableListOf<LearningPathStop>()
        var step = startingStep.coerceAtLeast(0)
        val total = lessons.size
        lessons.forEachIndexed { idx, lsn ->
            val status = statusFor(idx, lessons)
            stops += LearningPathStop(
                id = lsn.id,
                kind = PathStopKind.LESSON,
                title = lsn.title,
                stepIndex = step,
                swayFraction = swayForStep(step),
                status = status,
                stars = starsFor(lsn.completed, lsn.bestScorePercent),
                xpReward = lsn.xpReward.coerceAtLeast(0),
                estimatedMinutes = lsn.estimatedMinutes.coerceAtLeast(0),
                lessonOrdinal = idx + 1,
                lessonCount = total,
                bestScorePercent = lsn.bestScorePercent,
                inProgress = lsn.inProgress,
                showCompanion = idx > 0 && idx % 3 == 1
            )
            step += 1
            val isLast = idx == lessons.lastIndex
            if (!isLast && (idx + 1) % CHEST_INTERVAL == 0) {
                val priorDone = lessons.take(idx + 1).all { it.completed }
                stops += LearningPathStop(
                    id = "$unitId:chest:${idx + 1}",
                    kind = PathStopKind.REVIEW_CHEST,
                    title = unitTitle,
                    stepIndex = step,
                    swayFraction = swayForStep(step),
                    status = if (priorDone) PathStopStatus.COMPLETED else PathStopStatus.OPEN,
                    showCompanion = false
                )
                step += 1
            }
        }
        if (examId != null) {
            val allDone = total > 0 && lessons.all { it.completed }
            stops += LearningPathStop(
                id = examId,
                kind = PathStopKind.UNIT_EXAM,
                title = examTitle.ifBlank { unitTitle },
                stepIndex = step,
                swayFraction = swayForStep(step),
                status = when {
                    examPassed -> PathStopStatus.COMPLETED
                    allDone -> PathStopStatus.CURRENT
                    else -> PathStopStatus.OPEN
                },
                stars = if (examPassed) 3 else 0,
                lessonCount = total
            )
        }
        return stops
    }

    fun finalExamStop(
        examId: String,
        title: String,
        stepIndex: Int,
        passed: Boolean,
        questionCount: Int,
        durationMinutes: Int
    ): LearningPathStop = LearningPathStop(
        id = examId,
        kind = PathStopKind.LEVEL_FINAL,
        title = title,
        stepIndex = stepIndex.coerceAtLeast(0),
        swayFraction = 0f,
        status = if (passed) PathStopStatus.COMPLETED else PathStopStatus.CURRENT,
        stars = if (passed) 3 else 0,
        lessonCount = questionCount.coerceAtLeast(0),
        estimatedMinutes = durationMinutes.coerceAtLeast(0)
    )
}

enum class WordMatchState { MATCHED, MISSED, NEUTRAL }

data class WordMatchToken(
    val surface: String,
    val normalized: String,
    val state: WordMatchState
)

/**
 * Word-level coloring for real on-device recognizer output (never an invented acoustic phoneme score).
 * Punctuation around words (`you?`, `don't`, `hamburguesa.`) is normalized with Locale.ROOT so display keeps
 * original typography while comparison ignores surrounding punctuation. Missed wins if a word appears in both sets.
 */
object WordMatchPlanner {
    fun normalize(word: String): String = word.trim()
        .lowercase(Locale.ROOT)
        .trim { c -> !c.isLetterOrDigit() && c != '\'' }

    fun tokenize(
        target: String,
        matchedWords: Collection<String>,
        missedWords: Collection<String>
    ): List<WordMatchToken> {
        val matched = matchedWords.mapNotNull { normalize(it).takeIf(String::isNotEmpty) }.toSet()
        val missed = missedWords.mapNotNull { normalize(it).takeIf(String::isNotEmpty) }.toSet()
        return target.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.map { surface ->
            val key = normalize(surface)
            val state = when {
                key.isEmpty() -> WordMatchState.NEUTRAL
                key in missed -> WordMatchState.MISSED
                key in matched -> WordMatchState.MATCHED
                else -> WordMatchState.NEUTRAL
            }
            WordMatchToken(surface = surface, normalized = key, state = state)
        }
    }

    /** Locale-stable one-decimal percentage label (e.g. 32.26 -> "32.3%") for real recognizer percentages. */
    fun formatPercent(percent: Int): String = formatPercent(percent.toDouble())

    fun formatPercent(percent: Double): String {
        val safe = if (percent.isNaN()) 0.0 else percent.coerceIn(0.0, 100.0)
        val tenths = (safe * 10.0).roundToInt()
        return "${tenths / 10}.${abs(tenths % 10)}%"
    }
}
