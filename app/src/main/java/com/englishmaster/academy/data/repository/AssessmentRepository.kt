package com.englishmaster.academy.data.repository

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.ClockProvider
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.domain.engine.placement.PlacementResult
import com.englishmaster.academy.domain.engine.placement.PlacementScorer
import com.englishmaster.academy.domain.engine.search.DailyChallengeSelector
import com.englishmaster.academy.domain.model.Exam
import com.englishmaster.academy.domain.model.Question

data class LoadedExam(val exam: Exam, val questions: List<Question>)

class AssessmentRepository(
    private val contentRepository: ContentRepository,
    private val studyRepository: StudyRepository,
    private val clock: ClockProvider
) {
    suspend fun loadExam(examId: String): LoadedExam? {
        val exam = contentRepository.getExam(examId) ?: return null
        return LoadedExam(exam, contentRepository.getQuestions(exam.questionIds))
    }

    suspend fun loadPlacement(): LoadedExam? {
        val exam = contentRepository.getPlacementExam() ?: return null
        val ordered = exam.questionIds.mapNotNull { id ->
            contentRepository.getQuestions(listOf(id)).firstOrNull()
        }.sortedWith(compareBy({ it.level.rank }, { it.difficulty }, { it.id }))
        return LoadedExam(exam, ordered.ifEmpty { contentRepository.getQuestions(exam.questionIds) })
    }

    fun scorePlacement(questions: List<Question>, answers: Map<String, String?>): PlacementResult =
        PlacementScorer.score(questions, answers)

    /** Practice quiz restricted to exam-owned / copied question IDs so exam items are never spoiled early. */
    suspend fun buildCustomQuiz(
        skills: List<Skill>,
        levels: List<CefrLevel>,
        count: Int = 10,
        topics: List<String> = emptyList()
    ): List<Question> {
        val safeLevels = levels.ifEmpty { listOf(CefrLevel.A1) }
        val safeSkills = skills.ifEmpty { listOf(Skill.GRAMMAR, Skill.VOCABULARY) }
        val byTopic = if (topics.isNotEmpty()) {
            contentRepository.getCustomQuizByTopics(safeSkills, safeLevels, topics, count)
        } else emptyList()
        if (byTopic.size >= minOf(count, 3)) return byTopic.take(count)
        val general = contentRepository.getCustomQuiz(safeSkills, safeLevels, count)
        return (byTopic + general).distinctBy { it.id }.take(count)
    }

    /** Deterministic 10-question daily challenge; identical offline for the same calendar day & level. */
    suspend fun buildDailyChallenge(level: CefrLevel, count: Int = 10): List<Question> {
        val pool = (0..12).flatMap { i ->
            contentRepository.getCustomQuiz(
                listOf(Skill.GRAMMAR, Skill.VOCABULARY, Skill.MIXED),
                listOf(level),
                limit = 8
            )
        }.distinctBy { it.id }.sortedBy { it.id }
        if (pool.size <= count) return pool
        return DailyChallengeSelector.pickDailySet(pool, clock.currentEpochDay(), "daily-${level.code}", count)
    }

    /** Targeted remediation quiz from unresolved mistake topics at the learner's level. */
    suspend fun buildWeaknessQuiz(profileId: String, level: CefrLevel, count: Int = 8): List<Question> {
        val unresolved = studyRepository.getUnresolvedMistakes(profileId)
        val direct = unresolved.mapNotNull { it.questionId }.distinct()
            .let { ids -> contentRepository.getQuestions(ids) }
        if (direct.size >= count) return direct.shuffled().take(count)
        val topics = unresolved.map { it.topicTag }.filter { it.isNotBlank() }.distinct().take(4)
        val extra = if (topics.isNotEmpty()) buildCustomQuiz(emptyList(), listOf(level), count, topics) else emptyList()
        return (direct + extra).distinctBy { it.id }.take(count)
    }
}
