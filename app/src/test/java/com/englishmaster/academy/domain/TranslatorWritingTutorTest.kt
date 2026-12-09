package com.englishmaster.academy.domain

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.LearningMode
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.domain.engine.analytics.WeaknessInsight
import com.englishmaster.academy.domain.engine.translator.CuratedPhrasePairs
import com.englishmaster.academy.domain.engine.translator.EthiopicTransliterator
import com.englishmaster.academy.domain.engine.translator.LocalPhraseTranslator
import com.englishmaster.academy.domain.engine.translator.TranslationConfidence
import com.englishmaster.academy.domain.engine.translator.TranslationDirection
import com.englishmaster.academy.domain.engine.tutor.MasterTutorEngine
import com.englishmaster.academy.domain.engine.tutor.TutorContext
import com.englishmaster.academy.domain.engine.tutor.TutorIntent
import com.englishmaster.academy.domain.engine.tutor.TutorQuiz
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
        mode: LearningMode = LearningMode.BILINGUAL,
        pendingQuiz: TutorQuiz? = null,
        quizCount: Int = 0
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
        lastIntent = lastIntent,
        pendingQuiz = pendingQuiz,
        quizCount = quizCount
    )

    private val quizKb = object : TutorKnowledgeBase {
        val words = listOf(
            TestFixtures.word(id = 1, text = "coffee", am = "ቡና"),
            TestFixtures.word(id = 2, text = "tea", am = "ሻይ"),
            TestFixtures.word(id = 3, text = "milk", am = "ወተት"),
            TestFixtures.word(id = 4, text = "bread", am = "ብርቱካን")
        )
        override suspend fun lookupWords(query: String, limit: Int): List<VocabWord> = words.take(limit)
        override suspend fun lookupGrammar(query: String, limit: Int): List<GrammarTopic> = emptyList()
        override suspend fun lookupPhrases(query: String, limit: Int): List<PhraseEntry> = emptyList()
        override suspend fun lookupCommonMistakes(query: String, limit: Int): List<MistakePair> = emptyList()
    }
    private val quizTutor = MasterTutorEngine(quizKb, WritingFeedbackEngine(), translator)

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

    @Test
    fun `tutor quizzes vocabulary and grades the learner answer`() {
        assertThat(quizTutor.classifyIntent("quiz me")).isEqualTo(TutorIntent.QUIZ_ME)
        val asked = runBlocking { quizTutor.respond("Quiz me", context(quizCount = 1)) }
        assertThat(asked.intent).isEqualTo(TutorIntent.QUIZ_ME)
        val quiz = asked.quiz
        assertThat(quiz).isNotNull()
        assertThat(quiz!!.kind).isEqualTo("VOCAB")
        assertThat(quiz.options).hasSize(3)
        assertThat(quiz.correctIndex in 0..2).isTrue()
        assertThat(asked.text).contains("A)")
        assertThat(asked.text).contains("C)")

        val right = runBlocking { quizTutor.respond(listOf("A", "B", "C")[quiz.correctIndex], context(pendingQuiz = quiz)) }
        assertThat(right.intent).isEqualTo(TutorIntent.QUIZ_ANSWER)
        assertThat(right.text).contains("Correct!")
        assertThat(right.quiz).isNull()

        val wrong = runBlocking {
            quizTutor.respond(quiz.options[(quiz.correctIndex + 1) % 3], context(pendingQuiz = quiz))
        }
        assertThat(wrong.text).contains("The correct answer is")
        assertThat(wrong.quiz).isNull()

        val unclear = runBlocking { quizTutor.respond("hmm", context(pendingQuiz = quiz)) }
        assertThat(unclear.text).contains("didn't catch")
        assertThat(unclear.quiz).isEqualTo(quiz)

        val again = runBlocking { quizTutor.respond("another question", context(pendingQuiz = quiz)) }
        assertThat(again.intent).isEqualTo(TutorIntent.QUIZ_ME)
        assertThat(again.quiz).isNotNull()
    }

    @Test
    fun `tutor builds a grammar quiz and a pending question does not swallow other intents`() = runBlocking {
        val asked = tutor.respond("quiz me", context(quizCount = 1))
        assertThat(asked.intent).isEqualTo(TutorIntent.QUIZ_ME)
        val quiz = asked.quiz
        assertThat(quiz).isNotNull()
        assertThat(quiz!!.kind).isEqualTo("GRAMMAR")
        assertThat(quiz.options).hasSize(2)
        assertThat(asked.text).contains("Which sentence is correct?")

        val right = tutor.respond(listOf("A", "B")[quiz.correctIndex], context(pendingQuiz = quiz))
        assertThat(right.text).contains("Correct!")

        val grammar = tutor.respond("Explain present simple tense", context(pendingQuiz = quiz))
        assertThat(grammar.intent).isEqualTo(TutorIntent.GRAMMAR_QUESTION)
        val help = tutor.respond("help", context(pendingQuiz = quiz))
        assertThat(help.intent).isEqualTo(TutorIntent.CAPABILITIES_HELP)
    }

    private val rich = LocalPhraseTranslator(
        phraseBankEnToAm = CuratedPhrasePairs.enToAm + mapOf(
            "Thank you very much." to "በጣም አመሰግናለሁ።",
            "How are you?" to "እንዴት ነህ?"
        ),
        enToAmGlosses = mapOf(
            "coffee" to listOf("ቡና"), "drink" to listOf("መጠጣት"), "eat" to listOf("መብላት"),
            "rice" to listOf("ሩዝ"), "go" to listOf("መሄድ"), "school" to listOf("ትምህርት ቤት"),
            "study" to listOf("መማር"), "english" to listOf("እንግሊዝኛ"), "bus" to listOf("አውቶብስ"),
            "happy" to listOf("ደስተኛ"), "swim" to listOf("መዋኘት"), "book" to listOf("መጽሐፍ"),
            "want" to listOf("መፈለግ"), "come" to listOf("መምጣት"), "live" to listOf("መኖር"),
            "lime" to listOf("ኖራ")
        ),
        enPartsOfSpeech = mapOf(
            "drink" to "verb", "eat" to "verb", "go" to "verb", "study" to "verb", "swim" to "verb",
            "want" to "verb", "come" to "verb", "live" to "verb", "lime" to "noun"
        )
    )

    @Test
    fun `translator puts the amharic verb last and drops articles`() {
        val r = rich.translate("I drink coffee.")
        assertThat(r.direction).isEqualTo(TranslationDirection.EN_TO_AM)
        assertThat(r.translatedText).isEqualTo("እኔ ቡና መጠጣት።")
        assertThat(r.reordered).isTrue()
        assertThat(r.literalText).isEqualTo("እኔ መጠጣት ቡና።")
        assertThat(r.tokens.first { it.sourceToken == "coffee" }.translated).isEqualTo("ቡና")

        val withArticle = rich.translate("I drink the coffee")
        assertThat(withArticle.translatedText).isEqualTo("እኔ ቡና መጠጣት")
        assertThat(withArticle.tokens.first { it.sourceToken == "the" }.translated).isEmpty()
    }

    @Test
    fun `translator negates verbs with the amharic circumfix`() {
        assertThat(rich.translate("I do not drink coffee.").translatedText).isEqualTo("እኔ ቡና አልጠጣም።")
        assertThat(rich.translate("She does not drink coffee.").translatedText).isEqualTo("እሷ ቡና አይጠጣም።")
        assertThat(rich.translate("He is not happy.").translatedText).isEqualTo("እሱ ደስተኛ አይደለም።")
    }

    @Test
    fun `translator handles auxiliaries progressive infinitives and circumpositions`() {
        assertThat(rich.translate("She is studying English.").translatedText)
            .isEqualTo("እሷ እንግሊዝኛ እየመማር ነው።")
        assertThat(rich.translate("I want to eat rice.").translatedText)
            .isEqualTo("እኔ ሩዝ መብላት መፈለግ።")
        assertThat(rich.translate("I am on the bus.").translatedText)
            .isEqualTo("እኔ በአውቶብስ ላይ ነው።")
        val future = rich.translate("They will come tomorrow.")
        assertThat(future.translatedText).isEqualTo("እነሱ ነገ መምጣት።")
        assertThat(future.tokens.first { it.sourceToken == "will" }.translated).isEmpty()
    }

    @Test
    fun `translator keeps question words next to the verb`() {
        assertThat(rich.translate("Where is the bus?").translatedText).isEqualTo("አውቶብስ የት ነው?")
        assertThat(rich.translate("What is this?").translatedText).isEqualTo("ይህ ምን ነው?")
    }

    @Test
    fun `transliterator reads ethiopic in latin letters`() {
        assertThat(EthiopicTransliterator.transliterate("ሰላም")).isEqualTo("Selam")
        assertThat(EthiopicTransliterator.transliterate("ቡና")).isEqualTo("Buna")
        assertThat(EthiopicTransliterator.transliterate("እኔ")).isEqualTo("Enee")
        assertThat(EthiopicTransliterator.transliterate("አመሰግናለሁ።")).isEqualTo("Amesegnalehu.")
        assertThat(EthiopicTransliterator.transliterate("")).isEmpty()
        assertThat(EthiopicTransliterator.hasEthiopic("abc")).isFalse()

        val r = rich.translate("I drink coffee.")
        assertThat(r.transliteration).isEqualTo("Enee buna mechechat.")
        val am = rich.translate("እኔ ቡና መጠጣት።")
        assertThat(am.transliteration).isEqualTo("Enee buna mechechat.")
    }

    @Test
    fun `amharic to english moves the verb after the subject and reads inflected verbs`() {
        val r = rich.translate("እኔ ቡና መጠጣት።")
        assertThat(r.direction).isEqualTo(TranslationDirection.AM_TO_EN)
        assertThat(r.translatedText).isEqualTo("I drink coffee.")
        assertThat(r.reordered).isTrue()
        assertThat(r.literalText).isEqualTo("I coffee drink.")

        val inflected = rich.translate("እኖራለን")
        assertThat(inflected.translatedText).isEqualTo("I live")
        assertThat(inflected.tokens.single().found).isTrue()

        val negated = rich.translate("እኔ ቡና አልጠጣም")
        assertThat(negated.translatedText).isEqualTo("I do not drink coffee")

        val phrase = rich.translate("ወደ ትምህርት ቤት መሄድ")
        assertThat(phrase.translatedText).isEqualTo("go to school")
    }

    @Test
    fun `curated phrases translate exactly in both directions`() {
        val en = rich.translate("Please speak slowly.")
        assertThat(en.confidence).isEqualTo(TranslationConfidence.EXACT_PHRASE)
        assertThat(en.translatedText).isEqualTo("እባክዎ ቀስ ብለው ይናገሩ።")
        val am = rich.translate("እባክዎ ቀስ ብለው ይናገሩ።")
        assertThat(am.confidence).isEqualTo(TranslationConfidence.EXACT_PHRASE)
        assertThat(am.translatedText).isEqualTo("Please speak slowly.")
        assertThat(rich.translate("እንግሊዝኛ መናገር እፈልጋለሁ።").translatedText)
            .isEqualTo("I want to speak English.")
    }
}
