package com.englishmaster.academy.domain.engine.srs

import com.englishmaster.academy.core.common.SrsCardState
import com.englishmaster.academy.core.common.SrsRating
import com.englishmaster.academy.domain.model.SrsFields
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * SM-2 derived Spaced Repetition scheduler with short learning steps, lapse tracking,
 * ease-factor bounds [1.3, 2.8], and deterministic per-card interval fuzzing.
 */
object SpacedRepetitionEngine {
    const val MINUTE_MS = 60_000L
    const val DAY_MS = 86_400_000L
    const val MIN_EASE = 1.3f
    const val MAX_EASE = 2.8f
    const val INITIAL_EASE = 2.5f
    const val MASTERY_INTERVAL_DAYS = 45

    private val learningStepsMs = longArrayOf(1L * MINUTE_MS, 10L * MINUTE_MS)

    fun review(
        current: SrsFields,
        rating: SrsRating,
        nowMillis: Long,
        cardSeed: Long = 0L
    ): SrsFields {
        val ease = updateEase(current.easeFactor, rating.grade)
        return when (current.state) {
            SrsCardState.NEW, SrsCardState.LEARNING -> reviewLearning(current, rating, ease, nowMillis)
            SrsCardState.REVIEW, SrsCardState.RELEARNING, SrsCardState.MASTERED ->
                reviewMature(current, rating, ease, nowMillis, cardSeed)
        }
    }

    private fun reviewLearning(
        current: SrsFields,
        rating: SrsRating,
        ease: Float,
        nowMillis: Long
    ): SrsFields {
        val step = current.repetitions.coerceIn(0, learningStepsMs.lastIndex)
        return when (rating) {
            SrsRating.AGAIN -> current.copy(
                easeFactor = ease,
                repetitions = 0,
                intervalDays = 0,
                dueAtMillis = nowMillis + learningStepsMs[0],
                state = SrsCardState.LEARNING,
                lastReviewedAt = nowMillis
            )
            SrsRating.HARD -> current.copy(
                easeFactor = ease,
                repetitions = step,
                intervalDays = 0,
                dueAtMillis = nowMillis + ((learningStepsMs[step] * 3) / 2).coerceAtLeast(5 * MINUTE_MS),
                state = SrsCardState.LEARNING,
                lastReviewedAt = nowMillis
            )
            SrsRating.GOOD -> {
                if (step + 1 < learningStepsMs.size) {
                    current.copy(
                        easeFactor = ease,
                        repetitions = step + 1,
                        intervalDays = 0,
                        dueAtMillis = nowMillis + learningStepsMs[step + 1],
                        state = SrsCardState.LEARNING,
                        lastReviewedAt = nowMillis
                    )
                } else {
                    current.copy(
                        easeFactor = ease,
                        repetitions = 0,
                        intervalDays = 1,
                        dueAtMillis = nowMillis + DAY_MS,
                        state = SrsCardState.REVIEW,
                        lastReviewedAt = nowMillis
                    )
                }
            }
            SrsRating.EASY -> current.copy(
                easeFactor = ease,
                repetitions = 0,
                intervalDays = 4,
                dueAtMillis = nowMillis + 4 * DAY_MS,
                state = SrsCardState.REVIEW,
                lastReviewedAt = nowMillis
            )
        }
    }

    private fun reviewMature(
        current: SrsFields,
        rating: SrsRating,
        ease: Float,
        nowMillis: Long,
        cardSeed: Long
    ): SrsFields {
        val prev = max(1, current.intervalDays)
        if (rating == SrsRating.AGAIN) {
            return current.copy(
                easeFactor = ease,
                repetitions = 0,
                lapses = current.lapses + 1,
                intervalDays = 0,
                dueAtMillis = nowMillis + 10 * MINUTE_MS,
                state = SrsCardState.RELEARNING,
                lastReviewedAt = nowMillis
            )
        }
        val rawDays = when (rating) {
            SrsRating.HARD -> max(prev + 1, (prev * 1.2f).roundToInt())
            SrsRating.GOOD -> {
                if (current.state == SrsCardState.RELEARNING) max(1, (prev * 0.5f).roundToInt())
                else max(prev + 1, (prev * ease).roundToInt())
            }
            SrsRating.EASY -> max(prev + 2, (prev * ease * 1.3f).roundToInt())
            SrsRating.AGAIN -> 1
        }
        val fuzzed = applyFuzz(rawDays, cardSeed + current.repetitions)
        val newReps = if (current.state == SrsCardState.RELEARNING) 1 else current.repetitions + 1
        val newState = if (fuzzed >= MASTERY_INTERVAL_DAYS && current.lapses <= 2 && rating != SrsRating.HARD) {
            SrsCardState.MASTERED
        } else {
            SrsCardState.REVIEW
        }
        return current.copy(
            easeFactor = ease,
            repetitions = newReps,
            intervalDays = fuzzed,
            dueAtMillis = nowMillis + fuzzed * DAY_MS,
            state = newState,
            lastReviewedAt = nowMillis
        )
    }

    fun updateEase(currentEase: Float, grade: Int): Float {
        val q = grade.coerceIn(0, 5)
        val delta = 0.1f - (5 - q) * (0.08f + (5 - q) * 0.02f)
        return (currentEase + delta).coerceIn(MIN_EASE, MAX_EASE)
    }

    /** +/- 8% deterministic fuzz so cards reviewed together do not all clump on the same future day. */
    fun applyFuzz(days: Int, seed: Long): Int {
        if (days < 3) return days
        val span = max(1, (days * 0.08f).roundToInt())
        val offset = (Math.floorMod(seed, (2 * span + 1).toLong()) - span).toInt()
        return max(1, days + offset)
    }

    fun masteryLevel(srs: SrsFields): Int = when (srs.state) {
        SrsCardState.NEW -> 0
        SrsCardState.LEARNING -> 1
        SrsCardState.RELEARNING -> min(2, max(1, srs.intervalDays / 4))
        SrsCardState.REVIEW -> when {
            srs.intervalDays >= 30 -> 4
            srs.intervalDays >= 14 -> 3
            srs.intervalDays >= 4 -> 2
            else -> 1
        }
        SrsCardState.MASTERED -> 5
    }

    /** Human-readable preview shown on the Again / Hard / Good / Easy buttons. */
    fun previewLabel(current: SrsFields, rating: SrsRating): String {
        val ms = review(current, rating, nowMillis = 0L).dueAtMillis
        return formatDelay(ms)
    }

    fun formatDelay(delayMs: Long): String = when {
        delayMs < 60 * MINUTE_MS -> "${max(1, delayMs / MINUTE_MS)}m"
        delayMs < DAY_MS -> "${max(1, delayMs / (60 * MINUTE_MS))}h"
        delayMs < 30L * DAY_MS -> "${delayMs / DAY_MS}d"
        else -> "${(delayMs / DAY_MS) / 30}mo"
    }

    /**
     * Builds a study queue: overdue reviews first (oldest due first), then new cards interleaved
     * in small batches so beginners are not overwhelmed by all new items at the end.
     */
    fun <T> buildQueue(
        dueReviews: List<T>,
        newCards: List<T>,
        maxReviews: Int = 50,
        maxNew: Int = 10
    ): List<T> {
        val reviews = dueReviews.take(maxReviews)
        val fresh = newCards.take(maxNew)
        if (fresh.isEmpty()) return reviews
        if (reviews.isEmpty()) return fresh
        val result = ArrayList<T>(reviews.size + fresh.size)
        val batchSize = max(1, reviews.size / (fresh.size + 1))
        var r = 0
        var n = 0
        while (r < reviews.size || n < fresh.size) {
            repeat(batchSize) { if (r < reviews.size) result.add(reviews[r++]) }
            if (n < fresh.size) result.add(fresh[n++])
        }
        return result
    }
}
