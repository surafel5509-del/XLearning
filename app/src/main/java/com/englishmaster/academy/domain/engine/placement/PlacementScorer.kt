package com.englishmaster.academy.domain.engine.placement

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.domain.model.Question

data class PlacementResult(
    val recommendedLevel: CefrLevel,
    val overallPercent: Int,
    val weightedScore: Float,
    val confidencePercent: Int,
    val correctByLevel: Map<CefrLevel, Pair<Int, Int>>,
    val correctBySkill: Map<Skill, Pair<Int, Int>>,
    val rationaleEn: String,
    val rationaleAm: String
)

/**
 * Scores the multi-level placement test using CEFR prerequisite mastery:
 * a learner is placed at the highest level L where they answer >= 60% of L items correctly
 * AND maintain >= 50% cumulative accuracy across all levels up to L (prevents lucky C1 guesses
 * from placing an A2 learner into advanced classes).
 */
object PlacementScorer {
    fun score(questions: List<Question>, answers: Map<String, String?>): PlacementResult {
        val answeredQuestions = questions.distinctBy { it.id }
        require(answeredQuestions.isNotEmpty()) { "Placement test requires at least one question" }

        val byLevel = CefrLevel.entries.associateWith { level ->
            val qs = answeredQuestions.filter { it.level == level }
            val correct = qs.count { q -> q.isCorrect(answers[q.id]) }
            correct to qs.size
        }
        val bySkill = answeredQuestions.groupBy { it.skill }.mapValues { (_, qs) ->
            qs.count { q -> q.isCorrect(answers[q.id]) } to qs.size
        }

        var recommended = CefrLevel.PRE_A1
        var cumulativeCorrect = 0
        var cumulativeTotal = 0
        for (level in CefrLevel.entries) {
            val (c, t) = byLevel.getValue(level)
            cumulativeCorrect += c
            cumulativeTotal += t
            if (t == 0) continue
            val levelAccuracy = c.toFloat() / t
            val cumulativeAccuracy = if (cumulativeTotal > 0) cumulativeCorrect.toFloat() / cumulativeTotal else 0f
            if (levelAccuracy >= 0.60f && cumulativeAccuracy >= 0.50f) {
                recommended = level
            } else {
                break
            }
        }

        // If Pre-A1 itself was below 60%, learner starts at Pre-A1 foundations.
        val totalCorrect = answeredQuestions.count { q -> q.isCorrect(answers[q.id]) }
        val total = answeredQuestions.size
        val overallPercent = (totalCorrect * 100) / total

        // Weight harder items slightly higher for diagnostic reporting.
        val maxWeight = answeredQuestions.sumOf { 1.0 + it.level.rank * 0.35 }
        val earnedWeight = answeredQuestions.filter { it.isCorrect(answers[it.id]) }
            .sumOf { 1.0 + it.level.rank * 0.35 }
        val weighted = if (maxWeight > 0) (earnedWeight / maxWeight).toFloat() else 0f

        val answeredCount = answers.values.count { !it.isNullOrBlank() }
        val completionRatio = answeredCount.toFloat() / total
        val decisiveLevels = CefrLevel.entries.count { lv ->
            val (c, t) = byLevel.getValue(lv)
            t >= 3 && (c.toFloat() / t >= 0.75f || c.toFloat() / t <= 0.25f)
        }
        val confidence = ((completionRatio * 55f) + (decisiveLevels / 7f) * 45f)
            .roundToIntSafe()
            .coerceIn(25, 96)

        val rationaleEn = buildString {
            append("You answered $totalCorrect of $total questions correctly ($overallPercent%). ")
            append("Your strongest consistent foundation places you at ${recommended.shortLabel} (${recommended.titleEn}). ")
            if (recommended != CefrLevel.C2) {
                append("You can change your level at any time or re-take this placement test from your profile.")
            }
        }
        val rationaleAm = "ከ$total ጥያቄዎች $totalCorrect ትክክል መልሰዋል ($overallPercent%)። የተሰራው መሠረትዎ ለ${recommended.shortLabel} (${recommended.titleAm}) ደረጃ ይመችዎታል። በፕሮፋይልዎ ላይ ደረጃዎን በማንኛውም ጊዜ መቀየር ወይም ፈተናውን እንደገና መውሰድ ይችላሉ።"

        return PlacementResult(
            recommendedLevel = recommended,
            overallPercent = overallPercent,
            weightedScore = weighted,
            confidencePercent = confidence,
            correctByLevel = byLevel,
            correctBySkill = bySkill,
            rationaleEn = rationaleEn,
            rationaleAm = rationaleAm
        )
    }

    private fun Float.roundToIntSafe(): Int = kotlin.math.round(this).toInt()
}
