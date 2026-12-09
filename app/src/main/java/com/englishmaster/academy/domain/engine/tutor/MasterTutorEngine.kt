package com.englishmaster.academy.domain.engine.tutor

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.LearningMode
import com.englishmaster.academy.domain.engine.analytics.WeaknessInsight
import com.englishmaster.academy.domain.engine.writing.WritingFeedbackEngine
import com.englishmaster.academy.domain.engine.translator.LocalPhraseTranslator
import com.englishmaster.academy.domain.model.GrammarTopic
import com.englishmaster.academy.domain.model.Lesson
import com.englishmaster.academy.domain.model.MistakePair
import com.englishmaster.academy.domain.model.PhraseEntry
import com.englishmaster.academy.domain.model.TutorRef
import com.englishmaster.academy.domain.model.VocabWord
import java.util.Locale

enum class TutorIntent {
    GREETING,
    CAPABILITIES_HELP,
    DEFINE_WORD,
    TRANSLATE,
    GRAMMAR_QUESTION,
    CORRECT_SENTENCE,
    EXAMPLE_SENTENCES,
    COMPARE_WORDS_OR_TOPICS,
    COMMON_MISTAKE,
    STUDY_RECOMMENDATION,
    GUIDED_CONVERSATION,
    QUIZ_ME,
    QUIZ_ANSWER,
    OUT_OF_SCOPE_GENERATIVE,
    UNKNOWN
}

/** One multiple-choice question the tutor asked, kept in context until the learner answers. */
data class TutorQuiz(
    val kind: String,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val explanationAm: String = "",
    val ref: TutorRef? = null
)

data class TutorContext(
    val profileId: String,
    val displayName: String,
    val level: CefrLevel,
    val learningMode: LearningMode = LearningMode.BILINGUAL,
    val dueReviewCount: Int = 0,
    val masteredWords: Int = 0,
    val weaknesses: List<WeaknessInsight> = emptyList(),
    val nextLesson: Lesson? = null,
    val lastIntent: TutorIntent? = null,
    val lastTopicId: String? = null,
    val pendingQuiz: TutorQuiz? = null,
    val quizCount: Int = 0
)

/** Read-only search gateway implemented by the data layer over Room. */
interface TutorKnowledgeBase {
    suspend fun lookupWords(query: String, limit: Int = 4): List<VocabWord>
    suspend fun lookupGrammar(query: String, limit: Int = 3): List<GrammarTopic>
    suspend fun lookupPhrases(query: String, limit: Int = 4): List<PhraseEntry>
    suspend fun lookupCommonMistakes(query: String, limit: Int = 4): List<MistakePair>
}

data class TutorReply(
    val text: String,
    val intent: TutorIntent,
    val refs: List<TutorRef> = emptyList(),
    val suggestedFollowUps: List<String> = emptyList(),
    val topicId: String? = null,
    val quiz: TutorQuiz? = null
)

/**
 * MASTER AI TUTOR — an offline, deterministic, rule-based English learning assistant.
 * It classifies intents, queries the bundled Room knowledge base, explains grammar & common mistakes,
 * generates template-grounded examples from real dictionary entries, and recommends study actions
 * from local performance. It always identifies itself as an offline rule-based tutor.
 */
class MasterTutorEngine(
    private val knowledgeBase: TutorKnowledgeBase,
    private val writingEngine: WritingFeedbackEngine = WritingFeedbackEngine(),
    private val translator: LocalPhraseTranslator? = null
) {

    fun classifyIntent(rawInput: String, previousIntent: TutorIntent? = null): TutorIntent {
        val text = rawInput.trim().lowercase(Locale.ROOT)
        if (text.isEmpty()) return TutorIntent.CAPABILITIES_HELP

        if (OUT_OF_SCOPE_RE.containsMatchIn(text)) return TutorIntent.OUT_OF_SCOPE_GENERATIVE
        if (HELP_RE.containsMatchIn(text)) return TutorIntent.CAPABILITIES_HELP
        if (QUIZ_RE.containsMatchIn(text)) return TutorIntent.QUIZ_ME
        if (RECOMMEND_RE.containsMatchIn(text)) return TutorIntent.STUDY_RECOMMENDATION
        if (CORRECT_RE.containsMatchIn(text)) return TutorIntent.CORRECT_SENTENCE
        if (CHAT_RE.containsMatchIn(text) || previousIntent == TutorIntent.GUIDED_CONVERSATION && text.split(' ').size <= 12 && !DEFINE_RE.containsMatchIn(text)) {
            if (CHAT_RE.containsMatchIn(text)) return TutorIntent.GUIDED_CONVERSATION
        }
        if (COMPARE_RE.containsMatchIn(text)) return TutorIntent.COMPARE_WORDS_OR_TOPICS
        if (MISTAKE_RE.containsMatchIn(text)) return TutorIntent.COMMON_MISTAKE
        if (EXAMPLE_RE.containsMatchIn(text)) return TutorIntent.EXAMPLE_SENTENCES
        if (TRANSLATE_RE.containsMatchIn(text)) return TutorIntent.TRANSLATE
        if (GRAMMAR_RE.containsMatchIn(text)) return TutorIntent.GRAMMAR_QUESTION
        if (DEFINE_RE.containsMatchIn(text)) return TutorIntent.DEFINE_WORD
        if (GREETING_RE.matches(text)) return TutorIntent.GREETING

        // Short single/double-word input: if Amharic -> translate, else dictionary lookup.
        val wordCount = text.split(Regex("\\s+")).size
        if (LocalPhraseTranslator.containsEthiopic(rawInput)) return TutorIntent.TRANSLATE
        if (wordCount <= 2 && previousIntent != TutorIntent.GUIDED_CONVERSATION) return TutorIntent.DEFINE_WORD
        if (previousIntent == TutorIntent.GUIDED_CONVERSATION) return TutorIntent.GUIDED_CONVERSATION
        if (wordCount >= 4 && text.contains(" ")) return TutorIntent.CORRECT_SENTENCE
        return TutorIntent.UNKNOWN
    }

    suspend fun respond(rawInput: String, context: TutorContext): TutorReply {
        val input = rawInput.trim()
        if (input.isEmpty()) return helpReply(context)
        val showAm = context.learningMode == LearningMode.BILINGUAL
        val pending = context.pendingQuiz
        if (pending != null && looksLikeQuizAnswer(input)) return quizAnswerReply(input, pending)

        val intent = classifyIntent(input, context.lastIntent)

        return when (intent) {
            TutorIntent.GREETING -> greetingReply(context)
            TutorIntent.CAPABILITIES_HELP -> helpReply(context)
            TutorIntent.OUT_OF_SCOPE_GENERATIVE -> outOfScopeReply(context)
            TutorIntent.STUDY_RECOMMENDATION -> recommendationReply(context)
            TutorIntent.DEFINE_WORD -> defineWordReply(input, showAm)
            TutorIntent.TRANSLATE -> translateReply(input)
            TutorIntent.GRAMMAR_QUESTION -> grammarReply(input, showAm, context)
            TutorIntent.CORRECT_SENTENCE -> correctSentenceReply(input, showAm)
            TutorIntent.EXAMPLE_SENTENCES -> examplesReply(input, showAm)
            TutorIntent.COMPARE_WORDS_OR_TOPICS -> compareReply(input, showAm)
            TutorIntent.COMMON_MISTAKE -> commonMistakeReply(input, showAm)
            TutorIntent.GUIDED_CONVERSATION -> guidedConversationReply(input, context, showAm)
            TutorIntent.QUIZ_ME, TutorIntent.QUIZ_ANSWER -> quizReply(context, showAm)
            TutorIntent.UNKNOWN -> fallbackSearchReply(input, showAm)
        }
    }

    private fun greetingReply(context: TutorContext): TutorReply {
        val name = context.displayName.ifBlank { "learner" }
        val focus = context.nextLesson?.let { "your next ${context.level.shortLabel} lesson, \"${it.titleEn}\"" }
            ?: "${context.level.shortLabel} practice"
        return TutorReply(
            text = "Hello, $name! I'm Master AI Tutor, your offline English study assistant. " +
                "You are currently working on $focus. Ask me to explain a grammar rule, define a word, " +
                "translate between English and Amharic, check a sentence, or suggest what to study next.",
            intent = TutorIntent.GREETING,
            suggestedFollowUps = defaultSuggestions(context)
        )
    }

    private fun helpReply(context: TutorContext): TutorReply = TutorReply(
        text = buildString {
            appendLine("I am Master AI Tutor — a fully offline, rule-based tutor built into English Master Academy.")
            appendLine("I do not connect to the internet or use cloud generative AI.")
            appendLine()
            appendLine("Here is what I can do offline:")
            appendLine("• Explain grammar rules with Amharic support (try: 'Explain present perfect')")
            appendLine("• Look up words, IPA, synonyms, antonyms and Amharic meanings (try: 'abundant')")
            appendLine("• Compare confusing words or tenses (try: 'difference between say and tell')")
            appendLine("• Check a sentence with the offline writing checker (try: 'Correct: she go to school every day')")
            appendLine("• Translate using our bundled phrase bank and dictionary (try: 'Translate: good morning')")
            appendLine("• Recommend your next study steps from your real quiz mistakes and due flashcards")
            appendLine("• Practice a short guided conversation at your level")
            appendLine("• Quiz you with quick vocabulary and grammar questions (try: 'quiz me')")
        }.trim(),
        intent = TutorIntent.CAPABILITIES_HELP,
        suggestedFollowUps = defaultSuggestions(context)
    )

    private fun outOfScopeReply(context: TutorContext): TutorReply = TutorReply(
        text = "I'm an offline rule-based tutor, not a cloud generative AI. I can't access live news, browse the web, " +
            "generate unlimited stories, or imitate a human expert outside our bundled curriculum. " +
            "I CAN explain any bundled grammar topic, check common sentence errors, look up over 10,000 dictionary entries " +
            "with Amharic translations, and build a study plan from your local progress.",
        intent = TutorIntent.OUT_OF_SCOPE_GENERATIVE,
        suggestedFollowUps = defaultSuggestions(context)
    )

    private suspend fun defineWordReply(input: String, showAm: Boolean): TutorReply {
        val query = extractTarget(input, DEFINE_PREFIXES)
        if (query.isBlank()) return helpReply(TutorContext("", "", CefrLevel.A1))
        val words = knowledgeBase.lookupWords(query, limit = 3)
        if (words.isEmpty()) {
            return TutorReply(
                text = "I couldn't find \"$query\" in the bundled offline dictionary. Check the spelling, try the base form of the word (for example 'running' -> 'run'), or open Vocabulary Master to search by prefix.",
                intent = TutorIntent.DEFINE_WORD,
                suggestedFollowUps = listOf("Explain articles a / an / the", "What should I study today?")
            )
        }
        val sb = StringBuilder()
        val refs = mutableListOf<TutorRef>()
        words.forEachIndexed { idx, w ->
            if (idx > 0) sb.appendLine("\n———")
            sb.appendLine("${w.word} (${w.partOfSpeech}) • ${w.level.shortLabel}")
            if (w.ipaUs.isNotBlank()) sb.appendLine("US: /${w.ipaUs.trim('/').trim()}/" + if (w.ipaGb.isNotBlank() && w.ipaGb != w.ipaUs) "   UK: /${w.ipaGb.trim('/').trim()}/" else "")
            sb.appendLine("Meaning: ${w.definitionEn}")
            if (showAm && w.translationAm.isNotBlank()) sb.appendLine("በአማርኛ፦ ${w.translationAm}")
            sb.appendLine("Example: ${w.exampleEn}")
            if (showAm && w.exampleAm.isNotBlank()) sb.appendLine("ምሳሌ፦ ${w.exampleAm}")
            if (w.synonyms.isNotEmpty()) sb.appendLine("Synonyms: ${w.synonyms.take(5).joinToString(", ")}")
            if (w.antonyms.isNotEmpty()) sb.appendLine("Antonyms: ${w.antonyms.take(5).joinToString(", ")}")
            refs += TutorRef("WORD", w.id.toString(), w.word)
        }
        return TutorReply(
            text = sb.toString().trim(),
            intent = TutorIntent.DEFINE_WORD,
            refs = refs,
            suggestedFollowUps = listOf("Example sentences with ${words.first().word}", "Synonyms of ${words.first().word}", "What should I study today?")
        )
    }

    private fun translateReply(input: String): TutorReply {
        val t = translator ?: return TutorReply(
            text = "Open the Translator tab to use the bundled English–Amharic phrase and dictionary translator.",
            intent = TutorIntent.TRANSLATE,
            refs = listOf(TutorRef("TRANSLATOR", "translator", "Offline Translator"))
        )
        val target = extractTarget(input, TRANSLATE_PREFIXES).ifBlank { input }
        val result = t.translate(target)
        val sb = StringBuilder()
        sb.appendLine(if (result.direction == com.englishmaster.academy.domain.engine.translator.TranslationDirection.EN_TO_AM) "English → Amharic" else "Amharic → English")
        sb.appendLine(result.translatedText)
        sb.appendLine()
        sb.appendLine("Confidence: ${result.confidence.name.replace('_', ' ').lowercase(Locale.ROOT)}")
        if (result.tokens.isNotEmpty()) {
            sb.appendLine("Breakdown:")
            result.tokens.filter { it.sourceToken.any { ch -> ch.isLetter() } || LocalPhraseTranslator.containsEthiopic(it.sourceToken) }
                .take(12)
                .forEach { tok -> sb.appendLine("• ${tok.sourceToken} → ${tok.translated}") }
        }
        result.notes.forEach { sb.appendLine("\nNote: $it") }
        return TutorReply(
            text = sb.toString().trim(),
            intent = TutorIntent.TRANSLATE,
            refs = listOf(TutorRef("TRANSLATOR", "translator", "Open full Translator")),
            suggestedFollowUps = listOf("Translate: How much does this cost?", "Translate: እንዴት ነህ?", "Explain prepositions of place")
        )
    }

    private suspend fun grammarReply(input: String, showAm: Boolean, @Suppress("UNUSED_PARAMETER") context: TutorContext): TutorReply {
        val query = extractTarget(input, GRAMMAR_PREFIXES)
        val topics = knowledgeBase.lookupGrammar(query, limit = 2)
        if (topics.isEmpty()) return fallbackSearchReply(input, showAm)
        val topic = topics.first()
        val sb = StringBuilder()
        sb.appendLine("${topic.titleEn} (${topic.level.shortLabel})")
        sb.appendLine(topic.summaryEn)
        if (showAm && topic.summaryAm.isNotBlank()) sb.appendLine("\nማጠቃለያ፦ ${topic.summaryAm}")
        if (topic.formulae.isNotEmpty()) {
            sb.appendLine("\nForm:")
            topic.formulae.take(4).forEach { f ->
                sb.appendLine("• ${f.form}: ${f.structureEn}")
                if (f.exampleEn.isNotBlank()) sb.appendLine("   e.g. ${f.exampleEn}")
            }
        }
        topic.sections.take(2).forEach { sec ->
            sb.appendLine("\n${sec.headingEn}")
            sb.appendLine(sec.bodyEn)
            sec.bulletPoints.take(4).forEach { sb.appendLine("  - $it") }
        }
        if (showAm && topic.explanationAm.isNotBlank()) {
            sb.appendLine("\nበአማርኛ ማብራሪያ፦\n${topic.explanationAm}")
        }
        if (topic.examples.isNotEmpty()) {
            sb.appendLine("\nExamples:")
            topic.examples.take(3).forEach { ex ->
                sb.append("• ${ex.en}")
                if (showAm && ex.am.isNotBlank()) sb.append(" — ${ex.am}")
                sb.appendLine()
            }
        }
        if (topic.commonMistakes.isNotEmpty()) {
            val m = topic.commonMistakes.first()
            sb.appendLine("\nWatch out: ✗ ${m.wrong}  →  ✓ ${m.correct}")
            sb.appendLine(m.explanationEn)
        }
        val refs = mutableListOf(TutorRef("GRAMMAR", topic.id, topic.titleEn))
        if (topics.size > 1) refs += TutorRef("GRAMMAR", topics[1].id, topics[1].titleEn)
        return TutorReply(
            text = sb.toString().trim(),
            intent = TutorIntent.GRAMMAR_QUESTION,
            refs = refs,
            topicId = topic.id,
            suggestedFollowUps = listOf("Common mistakes with ${topic.titleEn}", "Give me examples of ${topic.titleEn}", "What should I study today?")
        )
    }

    private fun correctSentenceReply(input: String, showAm: Boolean): TutorReply {
        val draft = extractTarget(input, CORRECT_PREFIXES).trim().removeSurrounding("\"")
        if (draft.split(Regex("\\s+")).size < 2) {
            return TutorReply(
                text = "Type a full sentence after 'Correct:' so I can check agreement, articles, auxiliaries and punctuation offline.",
                intent = TutorIntent.CORRECT_SENTENCE,
                suggestedFollowUps = listOf("Correct: he don't like coffee", "Correct: she go to school every day")
            )
        }
        val report = writingEngine.analyze(draft, minWords = 1, targetWords = maxOf(8, draft.split(' ').size))
        val sb = StringBuilder()
        if (report.issues.none { it.severity == com.englishmaster.academy.domain.engine.writing.IssueSeverity.ERROR || it.severity == com.englishmaster.academy.domain.engine.writing.IssueSeverity.WARNING }) {
            sb.appendLine("✓ No common grammar or mechanics errors were detected in your sentence by the offline rule checker:")
            sb.appendLine(draft)
            sb.appendLine("\nRemember: the rule checker verifies common patterns, not every stylistic nuance.")
        } else {
            sb.appendLine("Suggested revision:")
            sb.appendLine(report.correctedText)
            sb.appendLine("\nWhat to review:")
            report.issues.filter { it.severity != com.englishmaster.academy.domain.engine.writing.IssueSeverity.STYLE }.take(6).forEachIndexed { i, issue ->
                sb.appendLine("${i + 1}. ${issue.explanationEn}")
                if (showAm) sb.appendLine("   ${issue.explanationAm}")
                if (issue.original.isNotBlank()) sb.appendLine("   '${issue.original}' → '${issue.suggestion}'")
            }
        }
        return TutorReply(
            text = sb.toString().trim(),
            intent = TutorIntent.CORRECT_SENTENCE,
            refs = listOf(TutorRef("WRITING", "writing", "Open Writing Master")),
            suggestedFollowUps = listOf("Explain third person singular -s", "Explain a / an / the", "Common mistakes with present perfect")
        )
    }

    private suspend fun examplesReply(input: String, showAm: Boolean): TutorReply {
        val target = extractTarget(input, EXAMPLE_PREFIXES)
        val words = knowledgeBase.lookupWords(target, limit = 1)
        if (words.isNotEmpty()) {
            val w = words.first()
            val generated = generateTemplateExamples(w)
            val sb = StringBuilder()
            sb.appendLine("Examples for ${w.word} (${w.partOfSpeech}):")
            sb.appendLine("1. ${w.exampleEn}")
            if (showAm && w.exampleAm.isNotBlank()) sb.appendLine("   ${w.exampleAm}")
            generated.forEachIndexed { i, ex -> sb.appendLine("${i + 2}. $ex") }
            sb.appendLine("\nSentence 1 comes from the dictionary entry; sentences 2+ are built from offline grammar templates matched to '${w.partOfSpeech}'.")
            return TutorReply(
                text = sb.toString().trim(),
                intent = TutorIntent.EXAMPLE_SENTENCES,
                refs = listOf(TutorRef("WORD", w.id.toString(), w.word)),
                suggestedFollowUps = listOf("Define ${w.synonyms.firstOrNull() ?: w.word}", "Correct: ${w.exampleEn}")
            )
        }
        val grammar = knowledgeBase.lookupGrammar(target, limit = 1).firstOrNull()
        if (grammar != null) return grammarReply("Explain ${grammar.titleEn}", showAm, TutorContext("", "", grammar.level))
        return TutorReply(
            text = "I couldn't find \"$target\" in the offline dictionary or grammar library. Try a base word (e.g. 'improve') or a grammar topic (e.g. 'past continuous').",
            intent = TutorIntent.EXAMPLE_SENTENCES
        )
    }

    private suspend fun compareReply(input: String, showAm: Boolean): TutorReply {
        val cleaned = extractTarget(input, COMPARE_PREFIXES)
        val parts = cleaned.split(Regex("\\s+(?:and|vs\\.?|versus|እና|ከ)\\s+|\\s+"))
            .filter { it.isNotBlank() }
        if (parts.size < 2) return grammarReply(input, showAm, TutorContext("", "", CefrLevel.A2))
        val a = parts.first()
        val b = parts.drop(1).joinToString(" ")
        val wordsA = knowledgeBase.lookupWords(a, 1).firstOrNull()
        val wordsB = knowledgeBase.lookupWords(b, 1).firstOrNull()
        if (wordsA != null && wordsB != null) {
            val sb = StringBuilder()
            sb.appendLine("Comparing '${wordsA.word}' and '${wordsB.word}':")
            sb.appendLine("\n1) ${wordsA.word} (${wordsA.partOfSpeech})")
            sb.appendLine("   ${wordsA.definitionEn}")
            if (showAm) sb.appendLine("   ${wordsA.translationAm}")
            sb.appendLine("   e.g. ${wordsA.exampleEn}")
            sb.appendLine("\n2) ${wordsB.word} (${wordsB.partOfSpeech})")
            sb.appendLine("   ${wordsB.definitionEn}")
            if (showAm) sb.appendLine("   ${wordsB.translationAm}")
            sb.appendLine("   e.g. ${wordsB.exampleEn}")
            val special = SPECIAL_COMPARISONS["${wordsA.normalizedWord}:${wordsB.normalizedWord}"]
                ?: SPECIAL_COMPARISONS["${wordsB.normalizedWord}:${wordsA.normalizedWord}"]
            if (special != null) sb.appendLine("\nKey difference: $special")
            return TutorReply(
                text = sb.toString().trim(),
                intent = TutorIntent.COMPARE_WORDS_OR_TOPICS,
                refs = listOf(
                    TutorRef("WORD", wordsA.id.toString(), wordsA.word),
                    TutorRef("WORD", wordsB.id.toString(), wordsB.word)
                )
            )
        }
        val grammar = knowledgeBase.lookupGrammar(cleaned, limit = 2)
        if (grammar.size >= 2) {
            val (g1, g2) = grammar
            return TutorReply(
                text = "${g1.titleEn}: ${g1.summaryEn}\nExample: ${g1.examples.firstOrNull()?.en.orEmpty()}\n\n" +
                    "${g2.titleEn}: ${g2.summaryEn}\nExample: ${g2.examples.firstOrNull()?.en.orEmpty()}",
                intent = TutorIntent.COMPARE_WORDS_OR_TOPICS,
                refs = listOf(TutorRef("GRAMMAR", g1.id, g1.titleEn), TutorRef("GRAMMAR", g2.id, g2.titleEn))
            )
        }
        return grammarReply(input, showAm, TutorContext("", "", CefrLevel.B1))
    }

    private suspend fun commonMistakeReply(input: String, showAm: Boolean): TutorReply {
        val query = extractTarget(input, MISTAKE_PREFIXES)
        val mistakes = knowledgeBase.lookupCommonMistakes(query, limit = 4)
        if (mistakes.isEmpty()) return grammarReply(input, showAm, TutorContext("", "", CefrLevel.B1))
        val sb = StringBuilder()
        sb.appendLine("Common mistakes to avoid:")
        mistakes.forEachIndexed { i, m ->
            sb.appendLine("\n${i + 1}. ✗ ${m.wrong}")
            sb.appendLine("   ✓ ${m.correct}")
            sb.appendLine("   ${m.explanationEn}")
            if (showAm && m.explanationAm.isNotBlank()) sb.appendLine("   ${m.explanationAm}")
        }
        return TutorReply(
            text = sb.toString().trim(),
            intent = TutorIntent.COMMON_MISTAKE,
            suggestedFollowUps = listOf("What should I study today?", "Correct: I have seen him yesterday")
        )
    }

    private fun recommendationReply(context: TutorContext): TutorReply {
        val sb = StringBuilder()
        sb.appendLine("Your personalized offline study recommendation (${context.level.shortLabel}):")
        var step = 1
        if (context.dueReviewCount > 0) {
            sb.appendLine("\n$step. Review ${context.dueReviewCount} due flashcards first (~${maxOf(3, (context.dueReviewCount + 3) / 4)} min). Spaced repetition protects words you have already studied before they fade.")
            step++
        }
        val weak = context.weaknesses.firstOrNull()
        if (weak != null) {
            sb.appendLine("\n$step. Repair your top weakness: ${weak.displayTopic} (${weak.skill.labelEn}). ${weak.recommendationEn}")
            step++
        }
        context.nextLesson?.let { lesson ->
            sb.appendLine("\n$step. Continue your curriculum with \"${lesson.titleEn}\" (~${lesson.estimatedMinutes} min, +${lesson.xpReward} XP).")
            if (lesson.objectives.isNotEmpty()) sb.appendLine("   Goal: ${lesson.objectives.first()}")
            step++
        }
        sb.appendLine("\n$step. Finish with 5 minutes of speaking or reading aloud to turn passive knowledge into confident use.")
        if (context.masteredWords > 0) sb.appendLine("\nProgress so far: ${context.masteredWords} words mastered.")

        val refs = buildList {
            if (context.dueReviewCount > 0) add(TutorRef("SRS", "srs", "Flashcard Review"))
            weak?.let { add(TutorRef("PRACTICE", it.topicTag, "Practice ${it.displayTopic}")) }
            context.nextLesson?.let { add(TutorRef("LESSON", it.id, it.titleEn)) }
            add(TutorRef("PLANNER", "planner", "Open Daily Study Plan"))
        }
        return TutorReply(
            text = sb.toString().trim(),
            intent = TutorIntent.STUDY_RECOMMENDATION,
            refs = refs,
            suggestedFollowUps = listOf("Let's have a conversation", "Explain present perfect", "Common mistakes with articles")
        )
    }

    private fun guidedConversationReply(input: String, context: TutorContext, showAm: Boolean): TutorReply {
        val clean = extractTarget(input, CHAT_PREFIXES).lowercase(Locale.ROOT)
        val name = context.displayName.ifBlank { "friend" }
        val (reply, followUp) = when {
            clean.isBlank() || CHAT_RE.containsMatchIn(clean) ->
                "Great! Let's practice everyday ${context.level.shortLabel} English. I'll ask one question at a time. " to
                    "Question 1: Where are you from, and what do you like about your hometown?"
            clean.contains("from") || clean.contains("live") ->
                "That sounds interesting! Try adding one detail with 'because' to make your answer longer." to
                    "Question 2: What do you usually do in your free time, and why do you enjoy it?"
            clean.contains("free time") || clean.contains("like") || clean.contains("enjoy") || clean.contains("play") || clean.contains("read") ->
                "Nice! Remember: with he/she, say 'she enjoys' or 'he plays', but with 'I', say 'I enjoy' and 'I play'." to
                    "Question 3: Tell me about something good that happened to you last week. Use the past simple!"
            clean.contains("last") || clean.contains("yesterday") || clean.contains("went") || clean.contains("was") || clean.contains("had") ->
                "Well done describing a past event! Adding a time expression like 'last Saturday afternoon' makes your story clearer." to
                    "Question 4: What are your plans for next weekend? Try using 'I'm going to...' or 'I would like to...'."
            clean.contains("going to") || clean.contains("will") || clean.contains("weekend") || clean.contains("plan") ->
                "Excellent, $name! You practiced past, present and future ideas in one short conversation." to
                    "Final challenge: Summarize your weekend plan in two sentences, and ask me to check them with 'Correct: ...'!"
            else -> {
                val report = writingEngine.analyze(input, minWords = 1, targetWords = 8)
                val tip = if (report.errorCount > 0) {
                    "Quick tip on your message: ${report.issues.first { it.severity == com.englishmaster.academy.domain.engine.writing.IssueSeverity.ERROR }.explanationEn}"
                } else {
                    "Clear sentence! Try adding one adjective or a reason with 'because'."
                }
                "Thanks for sharing, $name! $tip" to "Next question: What do you do on a normal weekday morning?"
            }
        }
        val sb = StringBuilder(reply)
        sb.appendLine("\n\n$followUp")
        if (showAm) sb.appendLine("\n(ምክር፦ በአጭር ሙሉ አረፍተ ነገር ይመልሱ። ለመውደቅ 'stop chat' ይጻፉ።)")
        return TutorReply(
            text = sb.toString().trim(),
            intent = TutorIntent.GUIDED_CONVERSATION,
            refs = listOf(TutorRef("SPEAKING", "speaking", "Speaking Master")),
            suggestedFollowUps = listOf("I am from Addis Ababa because it is lively.", "In my free time I like reading books.", "What should I study today?")
        )
    }

    private fun looksLikeQuizAnswer(input: String): Boolean {
        val text = input.trim()
        if (text.isEmpty()) return false
        if (QUIZ_RE.containsMatchIn(text) || HELP_RE.containsMatchIn(text)) return false
        if (OUT_OF_SCOPE_RE.containsMatchIn(text) || RECOMMEND_RE.containsMatchIn(text)) return false
        if (STRONG_PREFIX_RE.containsMatchIn(text.lowercase(Locale.ROOT))) return false
        return text.split(Regex("\\s+")).size <= 14
    }

    private suspend fun quizReply(context: TutorContext, showAm: Boolean): TutorReply {
        val seed = context.quizCount + context.profileId.hashCode().let { if (it == Int.MIN_VALUE) 0 else kotlin.math.abs(it) }
        val weakTopic = context.weaknesses.firstOrNull()?.displayTopic
        val topic = weakTopic ?: QUIZ_TOPICS[seed % QUIZ_TOPICS.size]
        val quiz = when {
            seed % 2 == 0 -> grammarQuiz(topic, seed, showAm) ?: vocabQuiz(seed, showAm)
            else -> vocabQuiz(seed, showAm) ?: grammarQuiz(topic, seed, showAm)
        } ?: grammarQuiz(QUIZ_TOPICS[(seed + 1) % QUIZ_TOPICS.size], seed + 1, showAm)
        if (quiz == null) {
            return TutorReply(
                text = "I could not build a quiz question from the offline library right now. " +
                    "Try 'Explain present simple' or open Practice Master for a full quiz.",
                intent = TutorIntent.QUIZ_ME,
                refs = listOf(TutorRef("PRACTICE", "weakness", "Practice Master"))
            )
        }
        val letters = listOf("A", "B", "C")
        val sb = StringBuilder()
        sb.appendLine(if (quiz.kind == "VOCAB") "Vocabulary quiz:" else "Grammar quiz:")
        sb.appendLine(quiz.prompt)
        sb.appendLine()
        quiz.options.forEachIndexed { i, option -> sb.appendLine("${letters.getOrElse(i) { (i + 1).toString() }}) $option") }
        sb.appendLine()
        sb.appendLine("Reply with the letter (A, B or C) or type the full answer.")
        if (showAm) sb.appendLine("(በፊደል ወይም በሙሉ መልስ ይመልሱ።)")
        return TutorReply(
            text = sb.toString().trim(),
            intent = TutorIntent.QUIZ_ME,
            refs = listOfNotNull(quiz.ref),
            suggestedFollowUps = listOf("Another question", "What should I study today?"),
            quiz = quiz
        )
    }

    private suspend fun grammarQuiz(query: String, seed: Int, showAm: Boolean): TutorQuiz? {
        val mistakes = knowledgeBase.lookupCommonMistakes(query, limit = 4)
        if (mistakes.isEmpty()) return null
        val m = mistakes[seed % mistakes.size]
        val correctFirst = seed % 2 == 0
        val topicRef = knowledgeBase.lookupGrammar(query, 1).firstOrNull()
            ?.let { TutorRef("GRAMMAR", it.id, it.titleEn) }
        return TutorQuiz(
            kind = "GRAMMAR",
            prompt = "Which sentence is correct?",
            options = if (correctFirst) listOf(m.correct, m.wrong) else listOf(m.wrong, m.correct),
            correctIndex = if (correctFirst) 0 else 1,
            explanation = m.explanationEn,
            explanationAm = if (showAm) m.explanationAm else "",
            ref = topicRef
        )
    }

    private suspend fun vocabQuiz(seed: Int, showAm: Boolean): TutorQuiz? {
        val pool = LinkedHashMap<Long, VocabWord>()
        for (offset in 0 until 3) {
            val letter = QUIZ_LETTERS[(seed + offset) % QUIZ_LETTERS.length].toString()
            knowledgeBase.lookupWords(letter, limit = 12).forEach { w ->
                if (w.translationAm.isNotBlank() && w.definitionEn.isNotBlank()) pool[w.id] = w
            }
            if (pool.size >= 6) break
        }
        val words = pool.values.toList()
        if (words.size < 3) return null
        val answer = words[seed % words.size]
        val useAmharic = showAm && answer.translationAm.isNotBlank()
        fun label(w: VocabWord): String =
            if (useAmharic) w.translationAm.substringBefore(" / ").trim()
            else w.definitionEn
        val distractors = words.filter { it.id != answer.id && label(it) != label(answer) }
        if (distractors.size < 2) return null
        val picks = listOf(answer, distractors[seed % distractors.size], distractors[(seed + 1) % distractors.size])
            .distinctBy { label(it) }
        if (picks.size < 3) return null
        val slot = seed % 3
        val options = MutableList(3) { "" }
        var di = 1
        picks.forEachIndexed { i, w ->
            if (i == 0) options[slot] = label(w) else { options[(slot + di) % 3] = label(w); di++ }
        }
        return TutorQuiz(
            kind = "VOCAB",
            prompt = if (useAmharic) "What does \"${answer.word}\" mean in Amharic?" else "Which definition matches \"${answer.word}\"?",
            options = options,
            correctIndex = slot,
            explanation = "${answer.word} (${answer.partOfSpeech}) — ${answer.definitionEn}" +
                (answer.exampleEn.takeIf { it.isNotBlank() }?.let { " Example: $it" } ?: ""),
            explanationAm = if (useAmharic) answer.translationAm else "",
            ref = TutorRef("WORD", answer.id.toString(), answer.word)
        )
    }

    private fun quizAnswerReply(input: String, quiz: TutorQuiz): TutorReply {
        val letters = listOf("A", "B", "C", "D")
        val text = input.trim()
        var chosen = -1
        val firstToken = text.uppercase(Locale.ROOT).substringBefore(' ').trim('.', ')', ':', ',', '!')
        if (firstToken.length <= 2) {
            val byLetter = letters.indexOf(firstToken.take(1))
            val byNumber = firstToken.toIntOrNull()?.minus(1) ?: -1
            chosen = if (byLetter >= 0) byLetter else byNumber
        }
        if (chosen !in quiz.options.indices) {
            val trailing = Regex("\\b([A-Ca-c])\\b\\s*$").find(text)?.groupValues?.getOrNull(1)?.uppercase(Locale.ROOT)
            if (trailing != null) chosen = letters.indexOf(trailing)
        }
        if (chosen !in quiz.options.indices) {
            val norm = normalizeAnswer(text)
            chosen = quiz.options.indexOfFirst { opt ->
                val o = normalizeAnswer(opt)
                o.isNotEmpty() && (o == norm || (norm.length >= 4 && (o.contains(norm) || norm.contains(o))))
            }
        }
        if (chosen !in quiz.options.indices) {
            return TutorReply(
                text = "I didn't catch which option you meant. Reply with ${letters.take(quiz.options.size).joinToString(", ")} " +
                    "or type the full answer.",
                intent = TutorIntent.QUIZ_ANSWER,
                quiz = quiz
            )
        }
        val correct = chosen == quiz.correctIndex
        val sb = StringBuilder()
        if (correct) {
            sb.appendLine("✓ Correct!")
            sb.appendLine("${letters[quiz.correctIndex]}) ${quiz.options[quiz.correctIndex]}")
        } else {
            sb.appendLine("Not quite. You chose ${letters[chosen]}) ${quiz.options[chosen]}.")
            sb.appendLine("The correct answer is ${letters[quiz.correctIndex]}) ${quiz.options[quiz.correctIndex]}.")
        }
        sb.appendLine()
        sb.appendLine(quiz.explanation)
        if (quiz.explanationAm.isNotBlank()) sb.appendLine(quiz.explanationAm)
        if (!correct && quiz.kind == "GRAMMAR") {
            sb.appendLine()
            sb.appendLine("Tip: say the correct sentence out loud twice to make the pattern automatic.")
        }
        return TutorReply(
            text = sb.toString().trim(),
            intent = TutorIntent.QUIZ_ANSWER,
            refs = listOfNotNull(quiz.ref),
            suggestedFollowUps = listOf("Another question", "What should I study today?")
        )
    }

    private fun normalizeAnswer(s: String): String =
        s.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\u1200-\\u137F ]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private suspend fun fallbackSearchReply(input: String, showAm: Boolean): TutorReply {
        val words = knowledgeBase.lookupWords(input, 2)
        if (words.size == 1) return defineWordReply(words.first().word, showAm)
        val grammar = knowledgeBase.lookupGrammar(input, 2)
        if (grammar.isNotEmpty()) return grammarReply("Explain ${grammar.first().titleEn}", showAm, TutorContext("", "", grammar.first().level))
        val phrases = knowledgeBase.lookupPhrases(input, 3)
        if (phrases.isNotEmpty()) {
            val sb = StringBuilder("Here are related expressions from the offline library:\n")
            phrases.forEach { p ->
                sb.appendLine("\n• ${p.phrase} (${p.kind.titleEn})")
                sb.appendLine("  ${p.meaningEn}")
                if (showAm && p.meaningAm.isNotBlank()) sb.appendLine("  ${p.meaningAm}")
                sb.appendLine("  e.g. ${p.exampleEn}")
            }
            return TutorReply(
                text = sb.toString().trim(),
                intent = TutorIntent.UNKNOWN,
                refs = phrases.map { TutorRef("PHRASE", it.id, it.phrase) }
            )
        }
        return TutorReply(
            text = "I searched the bundled offline dictionary, grammar guide and phrase library but didn't find a close match for \"$input\". " +
                "Try asking in one of these formats:\n" +
                "• 'Explain [grammar topic]'\n• 'Define [word]'\n• 'Translate: [English or Amharic text]'\n• 'Correct: [your sentence]'\n• 'What should I study today?'",
            intent = TutorIntent.UNKNOWN,
            suggestedFollowUps = listOf("Help", "Explain conditionals", "What should I study today?")
        )
    }

    companion object {
        const val DISCLAIMER_SHORT = "Offline rule-based tutor • No cloud AI • Answers grounded in bundled lessons & dictionary"

        private val OUT_OF_SCOPE_RE = Regex("(?i)\\b(are you (chatgpt|gpt|gemini|claude|cloud|online|real ai)|today'?s news|latest news|weather (today|now|forecast)|browse the (web|internet)|search (google|online)|write me a (novel|book|1000|5000)|generate an? image|who won the match)\\b")
        private val QUIZ_RE = Regex("(?i)\\b(quiz me|test me|ask me a question|give me a quiz|practice question|another question|next question|ጥያቄ አሳኝ|ፈተነኝ)\\b")
        private val STRONG_PREFIX_RE = Regex("(?i)^(explain|define|translate|correct|fix|check|compare|difference between|common mistakes?|examples? (of|with|for)|give me examples|let'?s (chat|talk|practice|have)|what (is|does|should|can)|meaning of|synonyms? of|antonyms? of)\\b")
        private val QUIZ_TOPICS = listOf(
            "present simple", "past simple", "present perfect", "articles", "prepositions",
            "conditionals", "passive voice", "reported speech", "modal verbs", "future forms"
        )
        private const val QUIZ_LETTERS = "abcdefghilmnoprstuw"
        private val HELP_RE = Regex("(?i)^\\s*(help|what can you do|capabilities|እርዳታ|ምን መሥራት ትችላለህ)\\??\\s*$")
        private val RECOMMEND_RE = Regex("(?i)\\b(what should i (study|learn|do)|recommend|study plan|my weakness|where am i weak|next lesson|plan for today|ምን መማር አለብኝ|ዕቅድ)\\b")
        private val CORRECT_RE = Regex("(?i)^(correct|fix|check|improve|is this correct|grammar check|አስተካክል)\\b[:\\s]*")
        private val CHAT_RE = Regex("(?i)\\b(let'?s (chat|talk|have a conversation|practice speaking)|guided conversation|conversation practice|start chat|ተወያይ|ንግግር እንለማመድ)\\b")
        private val COMPARE_RE = Regex("(?i)\\b(difference between|compare|versus|\\bvs\\.?\\b|confused between|ልዩነት)\\b")
        private val MISTAKE_RE = Regex("(?i)\\b(common mistakes?|typical errors?|mistakes? (with|in|about)|ስህተቶች)\\b")
        private val EXAMPLE_RE = Regex("(?i)\\b(example sentences?|examples? (of|with|for)|use .+ in a sentence|make a sentence|sentences? with|ምሳሌ)\\b")
        private val TRANSLATE_RE = Regex("(?i)\\b(translate|in amharic|to amharic|to english|amharic meaning|how do you say|ተርጉም|ትርጉም|በአማርኛ)\\b")
        private val GRAMMAR_RE = Regex("(?i)\\b(explain|how (do|to) (i |we )?use|when (do|should) (i|we) use|grammar|tense|present |past |future |conditional|passive|reported speech|modal|articles?|prepositions?|conjunctions?|clauses?|pronouns?|adjectives?|adverbs?|punctuation|relative clause|question tags|gerund|infinitive|ሰዋሰው|ጊዜ)\\b")
        private val DEFINE_RE = Regex("(?i)\\b(define|definition of|meaning of|what (does|is) .+ mean|synonyms? (of|for)|antonyms? (of|for)|opposite of)\\b")
        private val GREETING_RE = Regex("(?i)^(hi|hello|hey|good (morning|afternoon|evening)|selam|ሰላም|ሃይ)[!. ]*$")

        private val DEFINE_PREFIXES = listOf("define", "definition of", "meaning of", "what does", "what is", "mean", "synonyms of", "synonym of", "antonyms of", "opposite of", "word")
        private val TRANSLATE_PREFIXES = listOf("translate to amharic:", "translate to english:", "translate:", "translate", "how do you say", "in amharic", "ተርጉም፦", "ተርጉም", "ትርጉም")
        private val GRAMMAR_PREFIXES = listOf("explain", "how do i use", "how to use", "when do we use", "when do i use", "when should i use", "tell me about", "what is", "grammar of")
        private val CORRECT_PREFIXES = listOf("is this correct:", "is this correct", "grammar check:", "correct:", "correct", "fix:", "fix", "check:", "check", "improve:", "improve", "አስተካክል፦", "አስተካክል")
        private val EXAMPLE_PREFIXES = listOf("example sentences with", "example sentences for", "examples of", "examples with", "examples for", "example of", "sentences with", "make a sentence with", "use", "in a sentence", "give me examples of", "give me examples")
        private val COMPARE_PREFIXES = listOf("difference between", "what is the difference between", "compare", "confused between")
        private val MISTAKE_PREFIXES = listOf("common mistakes with", "common mistakes in", "common mistakes about", "common mistakes", "typical errors with", "mistakes with", "mistakes in", "mistakes about")
        private val CHAT_PREFIXES = listOf("let's have a conversation", "let's practice speaking", "let's chat", "lets chat", "start chat", "guided conversation", "conversation practice")

        private val SPECIAL_COMPARISONS = mapOf(
            "say:tell" to "'Say' focuses on the words spoken (say something / say to somebody). 'Tell' usually takes a person as an object (tell somebody something / tell me the truth).",
            "lend:borrow" to "'Lend' means to give something temporarily to someone (Can you lend me your pen?). 'Borrow' means to receive something temporarily (Can I borrow your pen?).",
            "affect:effect" to "'Affect' is usually a verb meaning to influence (Lack of sleep affects concentration). 'Effect' is usually a noun meaning the result (The effect was immediate).",
            "make:do" to "Use 'make' for creating or producing something (make a plan, make dinner, make a mistake). Use 'do' for tasks, work and general activities (do homework, do business, do exercise).",
            "hear:listen" to "'Hear' is passive physical perception of sound (I heard a noise). 'Listen' is active attention and takes 'to' before an object (Listen to the teacher).",
            "speak:talk" to "Both involve conversation, but 'speak' is often more formal or used for languages (speak Amharic, speak to the manager); 'talk' emphasizes informal exchange (talk with friends)."
        )

        fun generateTemplateExamples(word: VocabWord): List<String> {
            val w = word.word
            return when (word.partOfSpeech.lowercase(Locale.ROOT)) {
                "noun", "n" -> listOf(
                    "The $w played an important role in our discussion yesterday.",
                    "She gave a clear explanation of the $w during the meeting."
                )
                "verb", "v" -> listOf(
                    "We need to $w the problem before it becomes more serious.",
                    "They decided to $w after discussing all the options carefully."
                )
                "adjective", "adj", "a" -> listOf(
                    "The instructions were so $w that everyone understood them immediately.",
                    "Living in a $w environment can make a real difference."
                )
                "adverb", "adv" -> listOf(
                    "He spoke $w so that everyone in the room could follow.",
                    "The team worked $w to finish the project on time."
                )
                "preposition", "prep" -> listOf(
                    "The keys are $w the table near the window.",
                    "We talked $w our plans for next week."
                )
                else -> listOf(
                    "Here is how we can use '$w' naturally in everyday English.",
                    "My teacher explained how to use '$w' in formal writing."
                )
            }
        }

        private fun extractTarget(input: String, prefixes: List<String>): String {
            var s = input.trim()
            for (p in prefixes.sortedByDescending { it.length }) {
                if (s.startsWith(p, ignoreCase = true)) {
                    s = s.substring(p.length).trimStart(' ', ':', '-', '“', '"')
                    break
                }
            }
            return s.trim().removePrefix("?").trim().trimEnd('?').trim()
        }

        private fun defaultSuggestions(context: TutorContext): List<String> = listOf(
            "Quiz me",
            "What should I study today?",
            "Explain present perfect",
            "Correct: he don't like coffee",
            if (context.level.rank >= 3) "Difference between affect and effect" else "Difference between say and tell"
        )
    }
}
