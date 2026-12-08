package com.englishmaster.academy.domain

import com.englishmaster.academy.domain.engine.path.LearningPathPlanner
import com.englishmaster.academy.domain.engine.path.LearningPathStop
import com.englishmaster.academy.domain.engine.path.PathLessonInput
import com.englishmaster.academy.domain.engine.path.PathStopKind
import com.englishmaster.academy.domain.engine.path.PathStopStatus
import com.englishmaster.academy.domain.engine.path.WordMatchPlanner
import com.englishmaster.academy.domain.engine.path.WordMatchState
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LearningPathPlannerTest {

    private fun lesson(n: Int, done: Boolean = false, score: Int? = null) = PathLessonInput(
        id = "lsn_$n", title = "Lesson $n", lessonNumber = n,
        xpReward = 15, estimatedMinutes = 6, completed = done, bestScorePercent = score
    )

    @Test
    fun windingSwayStartsCenteredAlternatesSidesAndStaysBoundedForNegativeAndHugeSteps() {
        assertThat(LearningPathPlanner.swayForStep(0)).isEqualTo(0f)
        assertThat(LearningPathPlanner.swayForStep(2)).isEqualTo(LearningPathPlanner.MAX_SWAY)
        assertThat(LearningPathPlanner.swayForStep(6)).isEqualTo(-LearningPathPlanner.MAX_SWAY)
        assertThat(LearningPathPlanner.swayForStep(8)).isEqualTo(LearningPathPlanner.swayForStep(0))
        for (i in listOf(Int.MIN_VALUE, -9, -1, 0, 1, 5, 99, Int.MAX_VALUE)) {
            val v = LearningPathPlanner.swayForStep(i)
            assertThat(v >= -LearningPathPlanner.MAX_SWAY && v <= LearningPathPlanner.MAX_SWAY).isTrue()
        }
    }

    @Test
    fun starThresholdsRewardRealBestScoresAndNeverAwardUnfinishedLessons() {
        assertThat(LearningPathPlanner.starsFor(false, 100)).isEqualTo(0)
        assertThat(LearningPathPlanner.starsFor(true, null)).isEqualTo(1)
        assertThat(LearningPathPlanner.starsFor(true, 40)).isEqualTo(1)
        assertThat(LearningPathPlanner.starsFor(true, 70)).isEqualTo(2)
        assertThat(LearningPathPlanner.starsFor(true, 90)).isEqualTo(3)
        assertThat(LearningPathPlanner.starsFor(true, Int.MAX_VALUE)).isEqualTo(3)
    }

    @Test
    fun unitStopsMarkFirstUnfinishedCurrentInsertChestsEveryTwoLessonsAndAppendUnitExam() {
        val lessons = listOf(lesson(1, true, 95), lesson(2, true, 72), lesson(3), lesson(4), lesson(5))
        val stops = LearningPathPlanner.buildUnitStops(
            unitId = "u1", unitTitle = "Greetings", lessons = lessons,
            startingStep = 1, examId = "exam_u1", examTitle = "Unit 1 Test", examPassed = false
        )
        val realLessons = stops.filter { it.kind == PathStopKind.LESSON }
        assertThat(realLessons).hasSize(5)
        assertThat(realLessons[0].status).isEqualTo(PathStopStatus.COMPLETED)
        assertThat(realLessons[0].stars).isEqualTo(3)
        assertThat(realLessons[1].stars).isEqualTo(2)
        assertThat(realLessons[2].status).isEqualTo(PathStopStatus.CURRENT)
        assertThat(realLessons[3].status).isEqualTo(PathStopStatus.OPEN)
        assertThat(realLessons[2].lessonOrdinal).isEqualTo(3)
        assertThat(realLessons[2].lessonCount).isEqualTo(5)
        val chests = stops.filter { it.kind == PathStopKind.REVIEW_CHEST }
        assertThat(chests).hasSize(2)
        assertThat(chests[0].status).isEqualTo(PathStopStatus.COMPLETED)
        assertThat(chests[1].status).isEqualTo(PathStopStatus.OPEN)
        assertThat(stops.last().kind).isEqualTo(PathStopKind.UNIT_EXAM)
        assertThat(stops.last().id).isEqualTo("exam_u1")
        assertThat(stops.last().status).isEqualTo(PathStopStatus.OPEN)
        assertThat(stops[0].stepIndex).isEqualTo(1)
    }

    @Test
    fun completedUnitPromotesExamToCurrentOrCompletedAndEmptyUnitIsSafe() {
        val allDone = listOf(lesson(1, true, 100), lesson(2, true, 80))
        val ready = LearningPathPlanner.buildUnitStops("u2", "Unit 2", allDone, examId = "ex2")
        assertThat(ready.last().kind).isEqualTo(PathStopKind.UNIT_EXAM)
        assertThat(ready.last().status).isEqualTo(PathStopStatus.CURRENT)
        val passed = LearningPathPlanner.buildUnitStops("u2", "Unit 2", allDone, examId = "ex2", examPassed = true)
        assertThat(passed.last().status).isEqualTo(PathStopStatus.COMPLETED)
        assertThat(passed.last().stars).isEqualTo(3)
        val empty = LearningPathPlanner.buildUnitStops("u3", "Unit 3", emptyList(), examId = "ex3")
        assertThat(empty).hasSize(1)
        assertThat(empty.single().status).isEqualTo(PathStopStatus.OPEN)
    }

    @Test
    fun finalExamStopCentersTrophyAndClampsNegativeMetadata() {
        val stop: LearningPathStop = LearningPathPlanner.finalExamStop(
            examId = "exam_final_a1", title = "A1 Final", stepIndex = -4,
            passed = false, questionCount = -2, durationMinutes = -10
        )
        assertThat(stop.kind).isEqualTo(PathStopKind.LEVEL_FINAL)
        assertThat(stop.swayFraction).isEqualTo(0f)
        assertThat(stop.status).isEqualTo(PathStopStatus.CURRENT)
        assertThat(stop.lessonCount).isEqualTo(0)
        assertThat(stop.estimatedMinutes).isEqualTo(0)
    }

    @Test
    fun wordMatchTokenizerPreservesPunctuationPrefersMissedAndFormatsPercentHonestly() {
        val tokens = WordMatchPlanner.tokenize(
            target = "Me gustaría una hamburguesa, don't you?",
            matchedWords = listOf("me", "una", "hamburguesa", "don't", "you"),
            missedWords = listOf("gustaría", "you")
        )
        assertThat(tokens.map { it.surface }).isEqualTo(listOf("Me", "gustaría", "una", "hamburguesa,", "don't", "you?"))
        assertThat(tokens.map { it.state }).isEqualTo(
            listOf(
                WordMatchState.MATCHED, WordMatchState.MISSED, WordMatchState.MATCHED,
                WordMatchState.MATCHED, WordMatchState.MATCHED, WordMatchState.MISSED
            )
        )
        val neutral = WordMatchPlanner.tokenize("How are you?", emptyList(), emptyList())
        assertThat(neutral.all { it.state == WordMatchState.NEUTRAL }).isTrue()
        assertThat(WordMatchPlanner.formatPercent(32.26)).isEqualTo("32.3%")
        assertThat(WordMatchPlanner.formatPercent(100)).isEqualTo("100.0%")
        assertThat(WordMatchPlanner.formatPercent(Double.NaN)).isEqualTo("0.0%")
        assertThat(WordMatchPlanner.formatPercent(-5.0)).isEqualTo("0.0%")
    }
}
