package com.englishmaster.academy.domain

import com.englishmaster.academy.core.common.SrsCardState
import com.englishmaster.academy.core.common.SrsRating
import com.englishmaster.academy.domain.engine.srs.SpacedRepetitionEngine as Srs
import com.englishmaster.academy.domain.model.SrsFields
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SpacedRepetitionEngineTest {
    private val now = 1_800_000_000_000L

    @Test
    fun `new card follows learning steps then graduates on good`() {
        val start = SrsFields()
        val s1 = Srs.review(start, SrsRating.GOOD, now)
        assertThat(s1.state).isEqualTo(SrsCardState.LEARNING)
        assertThat(s1.dueAtMillis - now).isEqualTo(10 * Srs.MINUTE_MS)

        val s2 = Srs.review(s1, SrsRating.GOOD, s1.dueAtMillis)
        assertThat(s2.state).isEqualTo(SrsCardState.REVIEW)
        assertThat(s2.intervalDays).isEqualTo(1)
        assertThat(s2.dueAtMillis - s1.dueAtMillis).isEqualTo(Srs.DAY_MS)
    }

    @Test
    fun `easy on new card graduates to four days and again resets to one minute`() {
        val easy = Srs.review(SrsFields(), SrsRating.EASY, now)
        assertThat(easy.state).isEqualTo(SrsCardState.REVIEW)
        assertThat(easy.intervalDays).isEqualTo(4)

        val again = Srs.review(SrsFields(), SrsRating.AGAIN, now)
        assertThat(again.state).isEqualTo(SrsCardState.LEARNING)
        assertThat(again.repetitions).isEqualTo(0)
        assertThat(again.dueAtMillis - now).isEqualTo(Srs.MINUTE_MS)
    }

    @Test
    fun `lapse on mature card increments lapses and enters relearning`() {
        val mature = SrsFields(easeFactor = 2.5f, intervalDays = 21, repetitions = 4, lapses = 1, state = SrsCardState.REVIEW)
        val lapsed = Srs.review(mature, SrsRating.AGAIN, now)
        assertThat(lapsed.state).isEqualTo(SrsCardState.RELEARNING)
        assertThat(lapsed.lapses).isEqualTo(2)
        assertThat(lapsed.repetitions).isEqualTo(0)
        assertThat(lapsed.dueAtMillis - now).isEqualTo(10 * Srs.MINUTE_MS)
        assertThat(lapsed.easeFactor < mature.easeFactor).isTrue()
    }

    @Test
    fun `mature intervals grow and ease stays within bounds`() {
        var ease = Srs.INITIAL_EASE
        repeat(30) { ease = Srs.updateEase(ease, SrsRating.AGAIN.grade) }
        assertThat(ease).isEqualTo(Srs.MIN_EASE)
        repeat(60) { ease = Srs.updateEase(ease, SrsRating.EASY.grade) }
        assertThat(ease).isEqualTo(Srs.MAX_EASE)

        val mature = SrsFields(easeFactor = 2.5f, intervalDays = 60, repetitions = 5, lapses = 0, state = SrsCardState.REVIEW)
        val good = Srs.review(mature, SrsRating.GOOD, now, cardSeed = 42L)
        val same = Srs.review(mature, SrsRating.GOOD, now, cardSeed = 42L)
        assertThat(good).isEqualTo(same) // deterministic fuzz
        assertThat(good.state).isEqualTo(SrsCardState.MASTERED)
        assertThat(good.intervalDays >= 135).isTrue()
        val hard = Srs.review(mature, SrsRating.HARD, now, cardSeed = 42L)
        assertThat(hard.state).isEqualTo(SrsCardState.REVIEW) // HARD never auto-masters
    }

    @Test
    fun `fuzz is bounded and never drops below one day`() {
        for (days in listOf(1, 2, 3, 7, 14, 30, 100)) {
            for (seed in -20L..20L) {
                val f = Srs.applyFuzz(days, seed)
                assertThat(f >= 1).isTrue()
                if (days < 3) assertThat(f).isEqualTo(days)
                else {
                    val span = maxOf(1, Math.round(days * 0.08f))
                    assertThat(kotlin.math.abs(f - days) <= span).isTrue()
                }
            }
        }
    }

    @Test
    fun `preview labels and mastery levels are consistent`() {
        val fresh = SrsFields()
        assertThat(Srs.previewLabel(fresh, SrsRating.AGAIN)).isEqualTo("1m")
        assertThat(Srs.previewLabel(fresh, SrsRating.GOOD)).isEqualTo("10m")
        assertThat(Srs.previewLabel(fresh, SrsRating.EASY)).isEqualTo("4d")
        assertThat(Srs.formatDelay(2L * 60 * Srs.MINUTE_MS)).isEqualTo("2h")
        assertThat(Srs.formatDelay(62L * Srs.DAY_MS)).isEqualTo("2mo")

        assertThat(Srs.masteryLevel(SrsFields())).isEqualTo(0)
        assertThat(Srs.masteryLevel(SrsFields(state = SrsCardState.LEARNING))).isEqualTo(1)
        assertThat(Srs.masteryLevel(SrsFields(state = SrsCardState.REVIEW, intervalDays = 15))).isEqualTo(3)
        assertThat(Srs.masteryLevel(SrsFields(state = SrsCardState.MASTERED, intervalDays = 90))).isEqualTo(5)
    }

    @Test
    fun `queue respects caps preserves order and interleaves new cards`() {
        val reviews = (1..10).map { "r$it" }
        val fresh = (1..4).map { "n$it" }
        val q = Srs.buildQueue(reviews, fresh, maxReviews = 6, maxNew = 3)
        assertThat(q).hasSize(9)
        assertThat(q.filter { it.startsWith("r") }).isEqualTo(reviews.take(6))
        assertThat(q.filter { it.startsWith("n") }).isEqualTo(fresh.take(3))
        assertThat(q.first()).isEqualTo("r1")
        assertThat(q.indexOf("n1") > 0).isTrue()
        assertThat(Srs.buildQueue(emptyList<String>(), fresh, 5, 2)).isEqualTo(listOf("n1", "n2"))
        assertThat(Srs.buildQueue(reviews, emptyList(), 4, 3)).isEqualTo(reviews.take(4))
    }
}
