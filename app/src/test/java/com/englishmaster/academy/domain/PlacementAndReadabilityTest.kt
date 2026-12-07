package com.englishmaster.academy.domain

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.domain.engine.placement.PlacementScorer
import com.englishmaster.academy.domain.engine.readability.ReadabilityAnalyzer
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PlacementAndReadabilityTest {

    private fun multiLevelQuestions(perLevel: Int = 5) = CefrLevel.entries.flatMap { lv ->
        (1..perLevel).map { i -> TestFixtures.question("${lv.name}_$i", level = lv) }
    }

    @Test
    fun `question correctness accepts text case-insensitively or option index`() {
        val q = TestFixtures.question("q1", answer = "goes", options = listOf("go", "goes", "going", "gone"))
        assertThat(q.isCorrect("  GOES. ")).isTrue()
        assertThat(q.isCorrect("1")).isTrue()
        assertThat(q.isCorrect("0")).isFalse()
        assertThat(q.isCorrect("going")).isFalse()
        assertThat(q.isCorrect(null)).isFalse()
    }

    @Test
    fun `full mastery places at c2 with high confidence`() {
        val qs = multiLevelQuestions()
        val answers = qs.associate { it.id to it.correctAnswer }
        val res = PlacementScorer.score(qs, answers)
        assertThat(res.recommendedLevel).isEqualTo(CefrLevel.C2)
        assertThat(res.overallPercent).isEqualTo(100)
        assertThat(res.confidencePercent >= 85).isTrue()
        assertThat(res.rationaleAm.any { it.code in 0x1200..0x137F }).isTrue()
    }

    @Test
    fun `prerequisite gate prevents lucky advanced guesses from over-placing`() {
        val qs = multiLevelQuestions()
        val lucky = qs.filter { it.level == CefrLevel.C1 }.associate { it.id to it.correctAnswer }
        val res = PlacementScorer.score(qs, lucky)
        assertThat(res.recommendedLevel).isEqualTo(CefrLevel.PRE_A1)
        assertThat(res.overallPercent < 20).isTrue()
    }

    @Test
    fun `solid a1 foundation with weak a2 stops at a1 and deduplicates ids`() {
        val qs = multiLevelQuestions() + TestFixtures.question("PRE_A1_1", level = CefrLevel.PRE_A1)
        val answers = qs.distinctBy { it.id }.mapNotNull { q ->
            when (q.level) {
                CefrLevel.PRE_A1 -> q.id to q.correctAnswer
                CefrLevel.A1 -> if (q.id.endsWith("_5")) null else q.id to q.correctAnswer // 4/5 = 80%
                CefrLevel.A2 -> if (q.id.endsWith("_1")) q.id to q.correctAnswer else null // 1/5 = 20%
                else -> null
            }
        }.toMap()
        val res = PlacementScorer.score(qs, answers)
        assertThat(res.recommendedLevel).isEqualTo(CefrLevel.A1)
        assertThat(res.correctByLevel.getValue(CefrLevel.A1)).isEqualTo(4 to 5)
        assertThat(res.confidencePercent in 25..96).isTrue()
    }

    @Test
    fun `empty answers place at pre-a1 and blank bank fails clearly`() {
        val res = PlacementScorer.score(multiLevelQuestions(), emptyMap())
        assertThat(res.recommendedLevel).isEqualTo(CefrLevel.PRE_A1)
        assertThat(res.overallPercent).isEqualTo(0)
        val thrown = runCatching { PlacementScorer.score(emptyList(), emptyMap()) }.exceptionOrNull()
        assertThat(thrown is IllegalArgumentException).isTrue()
    }

    @Test
    fun `readability separates beginner and academic prose`() {
        val empty = ReadabilityAnalyzer.analyze("   ")
        assertThat(empty.wordCount).isEqualTo(0)
        assertThat(empty.suggestedLevel).isEqualTo(CefrLevel.PRE_A1)

        val easy = ReadabilityAnalyzer.analyze("I am home. We eat rice. She has a cat. The sun is hot.")
        val hard = ReadabilityAnalyzer.analyze(
            "Although contemporary socioeconomic transformation fundamentally reorganizes institutional governance, " +
                "interdisciplinary researchers nevertheless demonstrate that disproportionate vulnerabilities persist " +
                "among marginalized communities whose limited representation constrains equitable policy implementation."
        )
        assertThat(easy.suggestedLevel.rank < hard.suggestedLevel.rank).isTrue()
        assertThat(easy.fleschReadingEase > hard.fleschReadingEase).isTrue()
        assertThat(hard.fleschKincaidGrade > easy.fleschKincaidGrade).isTrue()
        assertThat(easy.sentenceCount).isEqualTo(4)
    }

    @Test
    fun `syllables wpm and reading time heuristics are bounded`() {
        assertThat(ReadabilityAnalyzer.countSyllables("cat")).isEqualTo(1)
        assertThat(ReadabilityAnalyzer.countSyllables("table")).isEqualTo(2)
        assertThat(ReadabilityAnalyzer.countSyllables("walked")).isEqualTo(1)
        assertThat(ReadabilityAnalyzer.countSyllables("wanted")).isEqualTo(2)
        assertThat(ReadabilityAnalyzer.countSyllables("!!!")).isEqualTo(0)

        assertThat(ReadabilityAnalyzer.calculateWpm(100, 1_000L)).isEqualTo(0)
        assertThat(ReadabilityAnalyzer.calculateWpm(100, 60_000L)).isEqualTo(100)
        assertThat(ReadabilityAnalyzer.calculateWpm(10_000, 3_000L)).isEqualTo(600)
        assertThat(ReadabilityAnalyzer.estimateMinutes(1, CefrLevel.B1)).isEqualTo(1)

        val wpms = CefrLevel.entries.map { ReadabilityAnalyzer.targetWpm(it) }
        assertThat(wpms).isEqualTo(wpms.sorted())
        assertThat(wpms.distinct().size).isEqualTo(wpms.size)
    }
}
