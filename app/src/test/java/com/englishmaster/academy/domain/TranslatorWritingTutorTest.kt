package com.englishmaster.academy.domain

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.LearningMode
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.domain.engine.analytics.WeaknessInsight
import com.englishmaster.academy.domain.engine.translator.LocalPhraseTranslator
import com.englishmaster.academy.domain.engine.translator.TranslationConfidence
import com.englishmaster.academy.domain.engine.translator.TranslationDirection
import com.englishmaster.academy.domain.engine.tutor.MasterTutorEngine
import com.englishmaster.academy.domain.engine.tutor.TutorContext
import com.englishmaster.academy.domain.engine.tutor.TutorIntent
import com.englishmaster.academy.domain.engine.tutor.TutorKnowledgeBase
import com.englishmaster.academy.domain.engine.writing.IssueSeverity
import com.englishmaster.academy.domain.engine.writing.WritingFeedbackEngine
import com.englishmaster.academy.domain.model.*
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Test

class TranslatorWritingTutorTest {

    private val translator = LocalPhraseTranslator(
        phraseBankEnToAm = mapOf(
            "Thank you very much." to "በጣም አመሰግናለሁ።",
            "How are you?" to "እንዴት ነህ?"
        ),
        enToAmGlosses = mapOf(
            "coffee" to listOf("ቡና"),
            "go" to listOf("ሄደ", "መሄድ"),
            "child" to listOf("ልጅ"),
            "i" to listOf("እኔ"),
            "drink" to listOf("ጠጣ", "መጠጣት")
        )
    )

    @Test
    fun `translator matches exact phrases in both directions`() {
        val en = translator.translate("thank you very much!")
        assertThat(en.direction).isEqualTo(TranslationDirection.EN_TO_AM)
        assertThat(en.confidence).isEqualTo(TranslationConfidence.EXACT_PHRASE)
        assertThat(en.translatedText).isEqualTo("በጣም አመሰግናለሁ።")

        val am = translator.translate("በጣም አመሰግናለሁ።")
        assertThat(am.direction).isEqualTo(TranslationDirection.AM_TO_EN)
        assertThat(am.confidence).isEqualTo(TranslationConfidence.EXACT_PHRASE)
        assertThat(am.translatedText).isEqualTo("Thank you very much.")
    }

    @Test
    fun `translator lemmatizes inflections and flags unknown words honestly`() {
        val went = translator.translate("went")
        assertThat(went.tokens.single().lookupLemma).isEqualTo("go")
        assertThat(went.translatedText).contains("ሄደ")

        val children = translator.translate("children")
        assertThat(children.tokens.single().lookupLemma).isEqualTo("child")
        assertThat(children.translatedText).contains("ልጅ")

        val mixed = translator.translate("I drink coffee at zephyrcafe")
        assertThat(mixed.translatedText).contains("[zephyrcafe]")
        assertThat(mixed.confidence).isNotEqualTo(TranslationConfidence.HIGH)
        assertThat(mixed.tokens.last { it.sourceToken.equals("zephyrcafe", true) }.found).isFalse()
        assertThat(mixed.notes).isNotEmpty()

        val blank = translator.translate("   ")
        assertThat(blank.confidence).isEqualTo(TranslationConfidence.LOW)
    }

    @Test
    fun `writing engine bounds rubric flags sva and states limitations`() {
        val engine = WritingFeedbackEngine(
            wordLevelLookup = mapOf("beautiful" to CefrLevel.B1, "go" to CefrLevel.A1)
        )
        val empty = engine.analyze("   ")
        assertThat(empty.wordCount).isEqualTo(0)
        assertThat(empty.limitations).isNotEmpty()

        val flawed = engine.analyze(
            text = "she go to school every day and he don't like coffee however they studies hard",
            minWords = 5, targetWords = 30
        )
        assertThat(flawed.wordCount > 10).isTrue()
        assertThat(flawed.errorCount > 0).isTrue()
        assertThat(flawed.linkingWordsFound.map { it.lowercase() }).contains("however")
        assertThat(flawed.limitations.joinToString(" ").contains("human", ignoreCase = true) ||
            flawed.limitations.joinToString(" ").contains("rule", ignoreCase = true)).isTrue()
        val s = flawed.scores
        for (sub in listOf(s.grammarAccuracy, s.mechanicsAndSpelling, s.vocabularyRange, s.coherenceAndCohesion, s.taskCompletion)) {
            assertThat(sub in 0..100).isTrue()
        }
        val weighted = kotlin.math.round(
            s.grammarAccuracy * 0.30f + s.mechanicsAndSpelling * 0.15f + s.vocabularyRange * 0.20f +
                s.coherenceAndCohesion * 0.20f + s.taskCompletion * 0.15f
        ).toInt().coerceIn(0, 100)
        assertThat(s.overall).isEqualTo(weighted)
        for (issue in flawed.issues) {
            assertThat(issue.startOffset >= 0).isTrue()
            assertThat(issue.endOffset >= issue.startOffset).isTrue()
            assertThat(issue.explanationEn).isNotEmpty()
        }
    }

    @Test
    fun `writing engine praises well-structured cohesive draft and penalizes very short task`() {
        val engine = WritingFeedbackEngine()
        val good = engine.analyze(
            text = "Learning English opens many doors for young people in Ethiopia. " +
                "First, it helps students read science books and university materials. " +
                "In addition, workers can speak with international customers with confidence. " +
                "However, regular practice is necessary because vocabulary fades without review. " +
                "Therefore, a short daily study habit builds lasting fluency.",
            minWords = 30, targetWords = 80
        )
        assertThat(good.wordCount in 30..80).isTrue()
        assertThat(good.linkingWordsFound.size >= 3).isTrue()
        assertThat(good.scores.coherenceAndCohesion >= 60).isTrue()
        assertThat(good.strengths).isNotEmpty()
        assertThat(good.scores.taskCompletion >= 60).isTrue()

        val short = engine.analyze("I like English.", minWords = 30, targetWords = 80)
        assertThat(short.scores.taskCompletion < good.scores.taskCompletion).isTrue()
        assertThat(IssueSeverity.entries.map { it.name }).contains("PRAISE")
    }

    // ---------------- MASTER Tutor (offline, rule-based) ----------------

    private val coffee = TestFixtures.word(id = 1, text = "coffee")
    private val tea = TestFixtures.word(id = 2, text = "tea", am = "ሻይ")
    private val presentSimple = TestFixtures.grammar()

    private val kb = object : TutorKnowledgeBase {
        override suspend fun lookupWords(query: String, limit: Int): List<VocabWord> =
            listOf(coffee, tea).filter { query.contains(it.word, true) || it.word.contains(query.trim(), true) }.take(limit)
        override suspend fun lookupGrammar(query: String, limit: Int): List<GrammarTopic> =
            if (query.contains("present", true) || query.contains("tense", true) || query.contains("simple", true)) listOf(presentSimple) else emptyList()
        override suspend fun lookupPhrases(query: String, limit: Int): List<PhraseEntry> = emptyList()
        override suspend fun lookupCommonMistakes(query: String, limit: Int): List<MistakePair> =
            presentSimple.commonMistakes.take(limit)
    }

    private val tutor = MasterTutorEngine(kb, WritingFeedbackEngine(), translator)

    private fun context(
        lastIntent: TutorIntent? = null,
        mode: LearningMode = LearningMode.BILINGUAL
    ) = TutorContext(
        profileId = "p1", displayName = "Selam", level = CefrLevel.A1, learningMode = mode,
        dueReviewCount = 12, masteredWords = 45,
        weaknesses = listOf(
            WeaknessInsight(
                skill = Skill.GRAMMAR, topicTag = "present_simple", displayTopic = "Present simple",
                severity = 0.8f, errorRate = 1f, occurrences = 6,
                recommendationEn = "Review present simple", recommendationAm = "አሁን ቀስቃሽን ይገምግሙ"
            )
        ),
        nextLesson = TestFixtures.lesson(),
        lastIntent = lastIntent
    )

    @Test
    fun `tutor classifies core intents deterministically`() {
        assertThat(tutor.classifyIntent("hello")).isEqualTo(TutorIntent.GREETING)
        assertThat(tutor.classifyIntent("help")).isEqualTo(TutorIntent.CAPABILITIES_HELP)
        assertThat(tutor.classifyIntent("define coffee")).isEqualTo(TutorIntent.DEFINE_WORD)
        assertThat(tutor.classifyIntent("coffee")).isEqualTo(TutorIntent.DEFINE_WORD)
        assertThat(tutor.classifyIntent("ቡና")).isEqualTo(TutorIntent.TRANSLATE)
        assertThat(tutor.classifyIntent("translate coffee to Amharic")).isEqualTo(TutorIntent.TRANSLATE)
        assertThat(tutor.classifyIntent("explain present simple tense")).isEqualTo(TutorIntent.GRAMMAR_QUESTION)
        assertThat(tutor.classifyIntent("difference between coffee and tea")).isEqualTo(TutorIntent.COMPARE_WORDS_OR_TOPICS)
        assertThat(tutor.classifyIntent("examples of coffee")).isEqualTo(TutorIntent.EXAMPLE_SENTENCES)
        assertThat(tutor.classifyIntent("common mistakes with present simple")).isEqualTo(TutorIntent.COMMON_MISTAKE)
        assertThat(tutor.classifyIntent("correct: she go to school every day")).isEqualTo(TutorIntent.CORRECT_SENTENCE)
        assertThat(tutor.classifyIntent("what should I study today?")).isEqualTo(TutorIntent.STUDY_RECOMMENDATION)
        assertThat(tutor.classifyIntent("let's chat")).isEqualTo(TutorIntent.GUIDED_CONVERSATION)
        assertThat(tutor.classifyIntent("search Google for today's news")).isEqualTo(TutorIntent.OUT_OF_SCOPE_GENERATIVE)
    }

    @Test
    fun `tutor is honest about being offline and stays in scope`(): Unit = runBlocking {
        val help = tutor.respond("", context())
        assertThat(help.intent).isEqualTo(TutorIntent.CAPABILITIES_HELP)
        assertThat(help.text.lowercase()).contains("offline")
        assertThat(help.suggestedFollowUps).isNotEmpty()

        val oos = tutor.respond("Are you ChatGPT? Search Google for today's news", context())
        assertThat(oos.intent).isEqualTo(TutorIntent.OUT_OF_SCOPE_GENERATIVE)
        assertThat(oos.text.lowercase()).contains("offline")
    }

    @Test
    fun `tutor grounds definitions grammar and study plan in knowledge base with refs`(): Unit = runBlocking {
        val def = tutor.respond("define coffee", context())
        assertThat(def.intent).isEqualTo(TutorIntent.DEFINE_WORD)
        assertThat(def.text).contains("roasted beans")
        assertThat(def.text).contains("ቡና")
        assertThat(def.refs.map { it.type }).contains("WORD")

        val englishOnly = tutor.respond("define coffee", context(mode = LearningMode.ENGLISH_ONLY))
        assertThat(englishOnly.text).doesNotContain("ቡና")

        val gram = tutor.respond("explain present simple tense", context())
        assertThat(gram.intent).isEqualTo(TutorIntent.GRAMMAR_QUESTION)
        assertThat(gram.text).contains("habits")
        assertThat(gram.refs.map { it.type }).contains("GRAMMAR")

        val rec = tutor.respond("What should I study today?", context())
        assertThat(rec.intent).isEqualTo(TutorIntent.STUDY_RECOMMENDATION)
        val refTypes = rec.refs.map { it.type }.toSet()
        assertThat("SRS" in refTypes).isTrue()
        assertThat("LESSON" in refTypes).isTrue()
        assertThat("PRACTICE" in refTypes).isTrue()
    }

    @Test
    fun `tutor corrects learner sentences and translates amharic words offline`(): Unit = runBlocking {
        val fix = tutor.respond("correct: she go to school every day", context())
        assertThat(fix.intent).isEqualTo(TutorIntent.CORRECT_SENTENCE)
        assertThat(fix.text).isNotEmpty()

        val tr = tutor.respond("translate: coffee", context())
        assertThat(tr.intent).isEqualTo(TutorIntent.TRANSLATE)
        assertThat(tr.text).contains("ቡና")
        assertThat(tr.refs.map { it.type }).contains("TRANSLATOR")
    }
}
