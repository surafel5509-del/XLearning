package com.englishmaster.academy.domain.engine.writing

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.domain.model.WritingGenre
import java.util.Locale
import kotlin.math.roundToInt

enum class IssueSeverity { ERROR, WARNING, STYLE, PRAISE }
enum class IssueCategory { GRAMMAR, SPELLING_MECHANICS, PUNCTUATION, VOCABULARY, COHERENCE, REGISTER, STRUCTURE }

data class WritingIssue(
    val startOffset: Int,
    val endOffset: Int,
    val severity: IssueSeverity,
    val category: IssueCategory,
    val original: String,
    val suggestion: String,
    val explanationEn: String,
    val explanationAm: String,
    val ruleId: String
)

data class RubricScores(
    val grammarAccuracy: Int,
    val mechanicsAndSpelling: Int,
    val vocabularyRange: Int,
    val coherenceAndCohesion: Int,
    val taskCompletion: Int
) {
    val overall: Int
        get() = (
            grammarAccuracy * 0.30f +
                mechanicsAndSpelling * 0.15f +
                vocabularyRange * 0.20f +
                coherenceAndCohesion * 0.20f +
                taskCompletion * 0.15f
            ).roundToInt().coerceIn(0, 100)
}

data class WritingReport(
    val originalText: String,
    val correctedText: String,
    val wordCount: Int,
    val sentenceCount: Int,
    val paragraphCount: Int,
    val averageSentenceLength: Float,
    val estimatedCefrLevel: CefrLevel,
    val scores: RubricScores,
    val issues: List<WritingIssue>,
    val strengths: List<String>,
    val linkingWordsFound: List<String>,
    val limitations: List<String>
) {
    val errorCount: Int get() = issues.count { it.severity == IssueSeverity.ERROR }
    val errorsPer100Words: Float get() = if (wordCount > 0) errorCount * 100f / wordCount else 0f
}

data class ConfusedWordRule(
    val id: String,
    val pattern: Regex,
    val replacement: String,
    val explanationEn: String,
    val explanationAm: String
)

/**
 * Deterministic, fully offline rule-based writing analyzer.
 * It inspects morphology, subject-verb agreement, articles, auxiliaries, countability,
 * commonly confused words, punctuation, register, cohesion and genre structure.
 * It explicitly states its limitations: it is NOT a generative AI or human examiner.
 */
class WritingFeedbackEngine(
    private val wordLevelLookup: Map<String, CefrLevel> = emptyMap(),
    private val knownBaseVerbs: Set<String> = DEFAULT_BASE_VERBS,
    private val extraConfusedRules: List<ConfusedWordRule> = emptyList()
) {

    fun analyze(
        text: String,
        genre: WritingGenre = WritingGenre.PARAGRAPH,
        minWords: Int = 30,
        targetWords: Int = 80,
        prompt: String = ""
    ): WritingReport {
        val trimmed = text.trim()
        val words = WORD_RE.findAll(trimmed).map { it.value.lowercase(Locale.ROOT) }.toList()
        val wordCount = words.size
        val sentences = splitSentences(trimmed)
        val paragraphs = trimmed.split(Regex("\\n\\s*\\n")).filter { it.isNotBlank() }

        if (wordCount == 0) {
            return WritingReport(
                originalText = text,
                correctedText = text,
                wordCount = 0,
                sentenceCount = 0,
                paragraphCount = 0,
                averageSentenceLength = 0f,
                estimatedCefrLevel = CefrLevel.PRE_A1,
                scores = RubricScores(0, 0, 0, 0, 0),
                issues = listOf(
                    WritingIssue(
                        0, text.length, IssueSeverity.WARNING, IssueCategory.STRUCTURE,
                        "", "Write at least $minWords words",
                        "Your draft is empty. Start with one clear sentence that answers the prompt.",
                        "ጽሑፍዎ ባዶ ነው። ጥያቄውን በአንድ ግልጽ አረፍተ ነገር መመለስ ይጀምሩ።",
                        "empty_text"
                    )
                ),
                strengths = emptyList(),
                linkingWordsFound = emptyList(),
                limitations = LIMITATIONS
            )
        }

        val issues = mutableListOf<WritingIssue>()
        checkCapitalizationAndPunctuation(text, issues)
        checkRepeatedWords(text, issues)
        checkArticles(text, issues)
        checkBeAgreement(text, issues)
        checkThirdPersonSingular(text, issues)
        checkAuxiliaries(text, issues)
        checkPluralsAndCountability(text, issues)
        checkDoubleNegatives(text, issues)
        checkConfusedWords(text, issues)
        checkRegister(text, genre, issues)
        checkSentenceLength(sentences, issues)

        val distinctIssues = issues.distinctBy { it.startOffset to it.ruleId }
            .sortedWith(compareBy<WritingIssue> { it.startOffset }.thenBy { it.severity.ordinal })

        val corrected = applyNonOverlappingSuggestions(text, distinctIssues)
        val linkers = LINKING_WORDS.filter { linker ->
            Regex("\\b${Regex.escape(linker)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)
        }

        val errors = distinctIssues.count { it.severity == IssueSeverity.ERROR }
        val warnings = distinctIssues.count { it.severity == IssueSeverity.WARNING }
        val styleNotes = distinctIssues.count { it.severity == IssueSeverity.STYLE }
        val perWordPenalty = (errors * 100f / wordCount.coerceAtLeast(10))

        val grammarScore = (100f - perWordPenalty * 7.5f).roundToInt().coerceIn(15, 100)
        val mechanicsCount = distinctIssues.count { it.category == IssueCategory.PUNCTUATION || it.category == IssueCategory.SPELLING_MECHANICS }
        val mechanicsScore = (100f - (mechanicsCount * 100f / wordCount.coerceAtLeast(8)) * 6f).roundToInt().coerceIn(20, 100)

        val uniqueRatio = words.toSet().size.toFloat() / wordCount
        val advancedRatio = estimateCefrDistribution(words).let { dist ->
            val total = dist.values.sum().coerceAtLeast(1)
            ((dist[CefrLevel.B2] ?: 0) + (dist[CefrLevel.C1] ?: 0) + (dist[CefrLevel.C2] ?: 0)).toFloat() / total
        }
        val vocabScore = (
            45f +
                (uniqueRatio.coerceAtMost(0.85f) / 0.85f) * 35f +
                (advancedRatio.coerceAtMost(0.25f) / 0.25f) * 20f -
                warnings * 2f
            ).roundToInt().coerceIn(20, 100)

        val avgLen = wordCount.toFloat() / sentences.size.coerceAtLeast(1)
        var coherence = 50
        if (linkers.isNotEmpty()) coherence += (linkers.size * 8).coerceAtMost(24)
        if (paragraphs.size >= 2 || wordCount < 60) coherence += 10
        if (avgLen in 8.0f..24.0f) coherence += 12
        if (genre == WritingGenre.ESSAY || genre == WritingGenre.ARGUMENTATIVE) {
            if (paragraphs.size >= 3) coherence += 6 else coherence -= 12
        }
        coherence = (coherence - styleNotes * 2).coerceIn(20, 100)

        var taskScore = when {
            wordCount >= targetWords -> 92
            wordCount >= minWords -> 75 + ((wordCount - minWords).toFloat() / (targetWords - minWords).coerceAtLeast(1) * 17f).roundToInt()
            else -> (wordCount.toFloat() / minWords.coerceAtLeast(1) * 70f).roundToInt()
        }
        val isEmailOrLetter = genre in setOf(
            WritingGenre.EMAIL_FORMAL, WritingGenre.EMAIL_INFORMAL,
            WritingGenre.LETTER_FORMAL, WritingGenre.LETTER_INFORMAL
        )
        if (isEmailOrLetter) {
            val hasGreeting = Regex("(?i)^(dear|hello|hi|good morning|good afternoon)\\b").containsMatchIn(trimmed)
            val hasSignOff = Regex("(?i)(yours sincerely|yours faithfully|kind regards|best regards|best wishes|sincerely|see you soon|take care|love,)").containsMatchIn(trimmed)
            if (hasGreeting && hasSignOff) taskScore = minOf(100, taskScore + 8)
            else {
                taskScore -= 10
                issues += WritingIssue(
                    0, 0, IssueSeverity.WARNING, IssueCategory.STRUCTURE,
                    "", "Add a greeting (e.g., 'Dear Mr. Bekele,') and a sign-off (e.g., 'Kind regards,')",
                    "Letters and emails need an opening greeting and a closing sign-off appropriate to formality.",
                    "ደብዳቤዎችና ኢሜይሎች ተገቢ የሆነ የመግቢያ ሰላምታ እና የመዝጊያ ሰላምታ ሊኖራቸው ይገባል።",
                    "letter_format"
                )
            }
        }
        taskScore = taskScore.coerceIn(5, 100)

        val scores = RubricScores(
            grammarAccuracy = grammarScore,
            mechanicsAndSpelling = mechanicsScore,
            vocabularyRange = vocabScore,
            coherenceAndCohesion = coherence,
            taskCompletion = taskScore
        )

        val strengths = buildList {
            if (errors == 0 && wordCount >= minWords) add("No common agreement or auxiliary errors were detected by the rule checker.")
            if (linkers.size >= 2) add("Good use of cohesive linking words (${linkers.take(4).joinToString(", ")}).")
            if (uniqueRatio >= 0.55f && wordCount >= 25) add("Varied vocabulary with limited unnecessary repetition.")
            if (paragraphs.size >= 3 && wordCount >= 120) add("Clear multi-paragraph organization.")
            if (avgLen in 10.0f..22.0f) add("Balanced sentence length (${"%.1f".format(Locale.US, avgLen)} words per sentence).")
        }

        val estimatedLevel = estimateTextLevel(scores.overall, avgLen, advancedRatio)

        return WritingReport(
            originalText = text,
            correctedText = corrected,
            wordCount = wordCount,
            sentenceCount = sentences.size,
            paragraphCount = paragraphs.size.coerceAtLeast(1),
            averageSentenceLength = avgLen,
            estimatedCefrLevel = estimatedLevel,
            scores = scores,
            issues = distinctIssues,
            strengths = strengths,
            linkingWordsFound = linkers,
            limitations = LIMITATIONS
        )
    }

    private fun checkCapitalizationAndPunctuation(text: String, out: MutableList<WritingIssue>) {
        // Sentence-start capitalization (ignoring leading whitespace and quotes).
        val startPattern = Regex("(?m)(^|[.!?]\\s+)([\"'(]?)([a-z])")
        for (m in startPattern.findAll(text)) {
            val chIdx = m.range.first + m.groupValues[1].length + m.groupValues[2].length
            out += WritingIssue(
                chIdx, chIdx + 1, IssueSeverity.ERROR, IssueCategory.SPELLING_MECHANICS,
                text[chIdx].toString(), text[chIdx].uppercaseChar().toString(),
                "Begin every new sentence with a capital letter.",
                "እያንዳንዱን አዲስ አረፍተ ነገር በካፒታል (አቢይ) ፊደል ይጀምሩ።",
                "sentence_capital"
            )
        }
        // Pronoun "i" -> "I"
        for (m in Regex("\\bi\\b").findAll(text)) {
            out += WritingIssue(
                m.range.first, m.range.last + 1, IssueSeverity.ERROR, IssueCategory.SPELLING_MECHANICS,
                "i", "I",
                "The first-person pronoun 'I' is always capitalized in English.",
                "የአንደኛ ሰው ነጠላ ምትክ 'I' ሁልጊዜ በካፒታል ፊደል ይጻፋል።",
                "pronoun_i"
            )
        }
        // Missing final punctuation on non-empty paragraphs/lines
        val lines = text.trimEnd().split('\n')
        var offset = 0
        for (rawLine in lines) {
            val line = rawLine.trimEnd()
            if (line.isNotBlank() && !line.endsWith(".") && !line.endsWith("?") && !line.endsWith("!") &&
                !line.endsWith(":") && !line.endsWith(",") && WORD_RE.containsMatchIn(line) &&
                line.split(Regex("\\s+")).size >= 3
            ) {
                val end = offset + line.length
                out += WritingIssue(
                    end, end, IssueSeverity.ERROR, IssueCategory.PUNCTUATION,
                    "", ".",
                    "End a complete statement with a full stop (period), or use '?' for a direct question.",
                    "ሙሉ የሆነ የመግለጫ አረፍተ ነገር በነጥብ (.) ይጨርሱ፤ ጥያቄ ከሆነ በጥያቄ ምልክት (?)።",
                    "terminal_punctuation"
                )
            }
            offset += rawLine.length + 1
        }
    }

    private fun checkRepeatedWords(text: String, out: MutableList<WritingIssue>) {
        val re = Regex("(?i)\\b([a-z]+)\\s+\\1\\b")
        for (m in re.findAll(text)) {
            val w = m.groupValues[1].lowercase(Locale.ROOT)
            if (w in setOf("had", "that", "very")) continue // 'had had' / 'that that' can be grammatical
            out += WritingIssue(
                m.range.first, m.range.last + 1, IssueSeverity.ERROR, IssueCategory.SPELLING_MECHANICS,
                m.value, m.groupValues[1],
                "The word '${m.groupValues[1]}' is repeated consecutively.",
                "«${m.groupValues[1]}» የሚለው ቃል ተከታትሎ ጎርብጥሯል።",
                "repeated_word"
            )
        }
    }

    private fun checkArticles(text: String, out: MutableList<WritingIssue>) {
        val re = Regex("(?i)\\b(a|an)\\s+([a-z]+)\\b")
        for (m in re.findAll(text)) {
            val article = m.groupValues[1]
            val next = m.groupValues[2]
            val lower = next.lowercase(Locale.ROOT)
            val startsVowelSound = when {
                lower in CONSONANT_SOUND_VOWEL_WORDS -> false
                lower.any { w -> lower.startsWith(w) } && lower in VOWEL_SOUND_CONSONANT_WORDS -> true
                lower.startsWith("uni") && lower !in setOf("unicorn") -> false
                lower.startsWith("eu") -> false
                lower.startsWith("one") -> false
                lower.startsWith("use") || lower.startsWith("usu") -> false
                else -> lower.first() in "aeiou"
            }
            val needsAn = startsVowelSound
            val hasAn = article.equals("an", ignoreCase = true)
            if (needsAn != hasAn) {
                val correctArticle = if (needsAn) {
                    if (article.first().isUpperCase()) "An" else "an"
                } else {
                    if (article.first().isUpperCase()) "A" else "a"
                }
                out += WritingIssue(
                    m.range.first, m.range.first + article.length, IssueSeverity.ERROR, IssueCategory.GRAMMAR,
                    article, correctArticle,
                    "Use 'an' before a vowel sound ('an $lower') and 'a' before a consonant sound. It is the sound, not just the letter, that matters.",
                    "ከድምፅ ቀዳሚ (vowel) ድምፅ ጋር 'an'፣ ከኮንሶናንት ድምፅ ጋር 'a' ይጠቀሙ። ፊደሉ ሳይሆን ድምፁ ወሳኝ ነው።",
                    "article_a_an"
                )
            }
        }
    }

    private fun checkBeAgreement(text: String, out: MutableList<WritingIssue>) {
        val correctBe = mapOf(
            "i" to "am",
            "he" to "is", "she" to "is", "it" to "is",
            "you" to "are", "we" to "are", "they" to "are"
        )
        val re = Regex("(?i)\\b(i|he|she|it|you|we|they)\\s+(am|is|are|be)\\b")
        for (m in re.findAll(text)) {
            val subj = m.groupValues[1]
            val verb = m.groupValues[2]
            val expected = correctBe.getValue(subj.lowercase(Locale.ROOT))
            if (!verb.equals(expected, ignoreCase = true)) {
                val fixedVerb = if (verb.first().isUpperCase()) expected.replaceFirstChar { it.uppercase() } else expected
                out += WritingIssue(
                    m.range.first, m.range.last + 1, IssueSeverity.ERROR, IssueCategory.GRAMMAR,
                    m.value, "$subj $fixedVerb",
                    "Subject-verb agreement: use '$subj $expected' in the present simple of 'be'.",
                    "በአሁን ጊዜ (present simple) የ'be' ግስ ከተዋናይ ጋር ይስማማል፦ '$subj $expected'።",
                    "be_agreement"
                )
            }
        }
        // Singular noun phrase "this/the ... are" or "these ... is"
        for (m in Regex("(?i)\\b(this|that)\\s+are\\b").findAll(text)) {
            out += WritingIssue(
                m.range.first, m.range.last + 1, IssueSeverity.ERROR, IssueCategory.GRAMMAR,
                m.value, "${m.groupValues[1]} is",
                "'This' and 'that' are singular and take 'is'.",
                "'This' እና 'that' ነጠላ ስለሆኑ 'is' ይወስዳሉ።",
                "demonstrative_be"
            )
        }
        for (m in Regex("(?i)\\b(these|those)\\s+is\\b").findAll(text)) {
            out += WritingIssue(
                m.range.first, m.range.last + 1, IssueSeverity.ERROR, IssueCategory.GRAMMAR,
                m.value, "${m.groupValues[1]} are",
                "'These' and 'those' are plural and take 'are'.",
                "'These' እና 'those' ብዙ ስለሆኑ 'are' ይወስዳሉ።",
                "demonstrative_be_plural"
            )
        }
    }

    private fun checkThirdPersonSingular(text: String, out: MutableList<WritingIssue>) {
        val timeMarkers = "(?:always|usually|often|every day|every morning|sometimes|generally|normally|regularly|now|today)?\\s*"
        val re = Regex("(?i)\\b(he|she|it|everyone|everybody|someone|nobody)\\s+$timeMarkers(${knownBaseVerbs.joinToString("|") { Regex.escape(it) }})\\b(?![s\\s]*s\\b)")
        for (m in re.findAll(text)) {
            // Skip if preceded by past context markers ('yesterday', 'last', 'did').
            val before = text.substring(maxOf(0, m.range.first - 45), m.range.first).lowercase(Locale.ROOT)
            if (Regex("\\b(yesterday|last night|last week|last year|ago|when i was|did)\\b[^.!?]*$").containsMatchIn(before)) continue

            val verb = m.groups.last()?.value ?: continue
            val verbStart = m.range.last - verb.length + 1
            val conjugated = conjugateThirdPerson(verb.lowercase(Locale.ROOT))
            val replacement = if (verb.first().isUpperCase()) conjugated.replaceFirstChar { it.uppercase() } else conjugated
            out += WritingIssue(
                verbStart, m.range.last + 1, IssueSeverity.ERROR, IssueCategory.GRAMMAR,
                verb, replacement,
                "In the present simple with he/she/it, add -s/-es to the main verb: '$replacement' (unless a modal like can/must is used).",
                "በpresent simple ከhe/she/it ጋር ዋናው ግስ -s/-es ይወስዳል፦ '$replacement' (can/must ባሉ ሞዳል ግሶች በኋላ ቀላል ግስ ይመጣል)።",
                "third_person_s"
            )
        }
    }

    private fun checkAuxiliaries(text: String, out: MutableList<WritingIssue>) {
        for (m in Regex("(?i)\\b(he|she|it)\\s+don't\\b").findAll(text)) {
            val subj = m.groupValues[1]
            out += WritingIssue(
                m.range.first, m.range.last + 1, IssueSeverity.ERROR, IssueCategory.GRAMMAR,
                m.value, "$subj doesn't",
                "With he/she/it in the present simple negative, use 'doesn't' (does not).",
                "ከhe/she/it ጋር አሉታዊ አሁን ጊዜ 'doesn't' (does not) ይጠቀሙ።",
                "dont_doesnt"
            )
        }
        for (m in Regex("(?i)\\b(doesn't|does not|didn't|did not|don't|do not|can|could|will|would|should|must|may|might)\\s+([a-z]+)\\b").findAll(text)) {
            val aux = m.groupValues[1]
            val next = m.groupValues[2].lowercase(Locale.ROOT)
            val base = baseFormOf(next)
            if (base != null && base != next && base in knownBaseVerbs) {
                // Allow passive/perfect constructions: 'did not finished' is wrong, 'will be' fine ('be' not inflected)
                out += WritingIssue(
                    m.range.first, m.range.last + 1, IssueSeverity.ERROR, IssueCategory.GRAMMAR,
                    m.value, "$aux $base",
                    "After '$aux', use the base (infinitive without 'to') form of the verb: '$base'.",
                    "ከ'$aux' በኋላ ግሱ በቀላል (base) ቅርጹ ይመጣል፦ '$base'።",
                    "aux_base_verb"
                )
            }
        }
    }

    private fun checkPluralsAndCountability(text: String, out: MutableList<WritingIssue>) {
        for ((badPlural, singular) in UNCOUNTABLE_PLURALS) {
            for (m in Regex("(?i)\\b${Regex.escape(badPlural)}\\b").findAll(text)) {
                out += WritingIssue(
                    m.range.first, m.range.last + 1, IssueSeverity.ERROR, IssueCategory.GRAMMAR,
                    m.value, singular,
                    "'$singular' is uncountable in English and has no regular plural form. Say 'some $singular' or 'a piece of $singular'.",
                    "«$singular» የማይቆጠር (uncountable) ስም ስለሆነ ብዙ ቅርጽ አለው። 'some $singular' ይበሉ።",
                    "uncountable_plural"
                )
            }
        }
        val numRe = Regex("(?i)\\b(two|three|four|five|six|seven|eight|nine|ten|[2-9]\\d*|many|several|a few)\\s+([a-z]+)\\b")
        for (m in numRe.findAll(text)) {
            val noun = m.groupValues[2]
            val lower = noun.lowercase(Locale.ROOT)
            if (lower in IRREGULAR_PLURALS.values || lower in UNCOUNTABLE_PLURALS.values ||
                lower.endsWith("s") || lower in NON_PLURAL_ADJECTIVES_OR_WORDS || lower in knownBaseVerbs
            ) continue
            val plural = IRREGULAR_PLURALS[lower] ?: pluralize(lower)
            out += WritingIssue(
                m.range.first, m.range.last + 1, IssueSeverity.ERROR, IssueCategory.GRAMMAR,
                m.value, "${m.groupValues[1]} $plural",
                "After '${m.groupValues[1]}', use a plural countable noun: '$plural'.",
                "ከ'${m.groupValues[1]}' በኋላ የሚቆጠር ስም በብዙ ቅርጽ ይመጣል፦ '$plural'።",
                "plural_after_quantifier"
            )
        }
    }

    private fun checkDoubleNegatives(text: String, out: MutableList<WritingIssue>) {
        val re = Regex("(?i)\\b(don't|doesn't|didn't|can't|cannot|couldn't|won't|wouldn't|never|nobody|no one|nothing)\\b([^.!?\\n]{0,45}?)\\b(nothing|nobody|nowhere|none|no)\\b")
        for (m in re.findAll(text)) {
            val second = m.groupValues[3]
            val replacement = when (second.lowercase(Locale.ROOT)) {
                "nothing" -> "anything"
                "nobody", "no one" -> "anybody"
                "nowhere" -> "anywhere"
                "none" -> "any"
                else -> "any"
            }
            val badIdx = m.range.last - second.length + 1
            out += WritingIssue(
                badIdx, m.range.last + 1, IssueSeverity.ERROR, IssueCategory.GRAMMAR,
                second, replacement,
                "Standard English avoids double negatives in one clause. Use '$replacement' after a negative verb.",
                "ስታንዳርድ እንግሊዝኛ በአንድ አረፍተ ነገር ውስጥ ባለሁለት አሉታዊ (double negative) አይጠቀምም። ከአሉታዊ ግስ በኋላ '$replacement' ይጠቀሙ።",
                "double_negative"
            )
        }
    }

    private fun checkConfusedWords(text: String, out: MutableList<WritingIssue>) {
        for (rule in DEFAULT_CONFUSED_RULES + extraConfusedRules) {
            for (m in rule.pattern.findAll(text)) {
                out += WritingIssue(
                    m.range.first, m.range.last + 1, IssueSeverity.WARNING, IssueCategory.VOCABULARY,
                    m.value, rule.replacement,
                    rule.explanationEn, rule.explanationAm, rule.id
                )
            }
        }
    }

    private fun checkRegister(text: String, genre: WritingGenre, out: MutableList<WritingIssue>) {
        val isFormal = genre in setOf(
            WritingGenre.EMAIL_FORMAL, WritingGenre.LETTER_FORMAL, WritingGenre.ESSAY,
            WritingGenre.ARGUMENTATIVE
        )
        for (m in Regex("(?i)\\b(gonna|wanna|gotta|kinda|sorta|stuff|guys)\\b").findAll(text)) {
            val repl = FORMAL_REPLACEMENTS[m.value.lowercase(Locale.ROOT)] ?: "a more formal expression"
            out += WritingIssue(
                m.range.first, m.range.last + 1,
                if (isFormal) IssueSeverity.WARNING else IssueSeverity.STYLE,
                IssueCategory.REGISTER,
                m.value, repl,
                "'${m.value}' is informal spoken English. " + if (isFormal) "Use '$repl' in formal or academic writing." else "Use '$repl' in careful writing.",
                "«${m.value}» እንደውሃዊ የንግግር ቋንቋ ነው። በጽሑፍ '$repl' ይጠቀሙ።",
                "informal_word"
            )
        }
        if (isFormal) {
            for (m in Regex("\\b(do n't|don't|doesn't|didn't|can't|won't|isn't|aren't|I'm|it's|we're|they're|I've)\\b", RegexOption.IGNORE_CASE).findAll(text)) {
                val full = CONTRACTIONS[m.value.lowercase(Locale.ROOT)] ?: m.value
                out += WritingIssue(
                    m.range.first, m.range.last + 1, IssueSeverity.STYLE, IssueCategory.REGISTER,
                    m.value, full,
                    "In formal and academic writing, prefer full forms ('$full') over contractions.",
                    "በኦፊሴላዊ እና አካዳሚክ ጽሑፍ ከማሳጠር (contraction) ይልቅ ሙሉውን ቅርጽ ('$full') ይጠቀሙ።",
                    "formal_contraction"
                )
            }
        }
    }

    private fun checkSentenceLength(sentences: List<SentenceSpan>, out: MutableList<WritingIssue>) {
        for (s in sentences) {
            val wc = WORD_RE.findAll(s.text).count()
            if (wc > 38) {
                out += WritingIssue(
                    s.start, s.end, IssueSeverity.WARNING, IssueCategory.COHERENCE,
                    s.text.take(60) + "…", "Split into two sentences or add a linking word",
                    "This sentence has $wc words. Long sentences become hard to follow; break the idea into two clear sentences.",
                    "ይህ አረፍተ ነገር $wc ቃላት አሉት። ረጅም አረፍተ ነገር ለመረዳት ከባድ ስለሚሆን ሀሳቡን በሁለት አረፍተ ነገር ይከፋፍሉ።",
                    "run_on_sentence"
                )
            }
            if (Regex("(?i)^\\s*(because|although|when|if|while|since)\\b").containsMatchIn(s.text) &&
                !s.text.contains(",") && wc <= 9
            ) {
                out += WritingIssue(
                    s.start, s.end, IssueSeverity.WARNING, IssueCategory.GRAMMAR,
                    s.text, "Add a main clause after a comma",
                    "A dependent clause starting with 'because/although/when/if' needs a main clause to be a complete sentence.",
                    "በ'because/although/when/if' የሚጀመር ተጓዳኝ አረፍተ ነገር ሙሉ እንዲሆን ዋና አረፍተ ነገር ያስፈልገዋል።",
                    "sentence_fragment"
                )
            }
        }
    }

    private fun applyNonOverlappingSuggestions(text: String, issues: List<WritingIssue>): String {
        val sb = StringBuilder(text)
        var lastStart = Int.MAX_VALUE
        // Apply from end to start so earlier offsets remain valid.
        for (issue in issues.sortedByDescending { it.startOffset }) {
            if (issue.endOffset > lastStart) continue
            if (issue.severity == IssueSeverity.STYLE || issue.severity == IssueSeverity.PRAISE) continue
            if (issue.startOffset == 0 && issue.endOffset == 0 && issue.original.isEmpty()) continue
            val safeSuggestion = when (issue.ruleId) {
                "confused_possessive_their", "confused_your", "confused_its", "confused_than" -> continue // context-dependent; don't auto-replace ambiguous homophones
                else -> issue.suggestion
            }
            if (safeSuggestion.length > 80) continue
            sb.replace(issue.startOffset, issue.endOffset, safeSuggestion)
            lastStart = issue.startOffset
        }
        return sb.toString()
    }

    private data class SentenceSpan(val text: String, val start: Int, val end: Int)

    private fun splitSentences(text: String): List<SentenceSpan> {
        if (text.isBlank()) return emptyList()
        val re = Regex("[^.!?\\n]+[.!?]+|[^.!?\\n]+")
        return re.findAll(text)
            .filter { WORD_RE.containsMatchIn(it.value) }
            .map { SentenceSpan(it.value, it.range.first, it.range.last + 1) }
            .toList()
    }

    private fun estimateCefrDistribution(words: List<String>): Map<CefrLevel, Int> {
        val out = mutableMapOf<CefrLevel, Int>()
        for (w in words) {
            val lv = wordLevelLookup[w] ?: heuristicWordLevel(w)
            out[lv] = (out[lv] ?: 0) + 1
        }
        return out
    }

    private fun heuristicWordLevel(word: String): CefrLevel = when {
        word.length <= 4 -> CefrLevel.A1
        word.length <= 6 -> CefrLevel.A2
        word.length <= 8 -> CefrLevel.B1
        word.length <= 10 -> CefrLevel.B2
        word.length <= 12 -> CefrLevel.C1
        else -> CefrLevel.C2
    }

    private fun estimateTextLevel(overall: Int, avgLen: Float, advancedRatio: Float): CefrLevel = when {
        overall >= 88 && avgLen >= 18f && advancedRatio >= 0.12f -> CefrLevel.C1
        overall >= 80 && avgLen >= 14f -> CefrLevel.B2
        overall >= 70 && avgLen >= 10f -> CefrLevel.B1
        overall >= 55 -> CefrLevel.A2
        overall >= 35 -> CefrLevel.A1
        else -> CefrLevel.PRE_A1
    }

    companion object {
        val LIMITATIONS = listOf(
            "This is an offline, rule-based writing checker built into English Master Academy — not a cloud AI or human examiner.",
            "It detects common grammar, agreement, article, punctuation, countability, register and cohesion patterns, but cannot judge factual accuracy, creativity, or every idiomatic nuance.",
            "Not every suggestion fits every context; always review highlighted changes and compare your draft with the model answer."
        )

        private val WORD_RE = Regex("[A-Za-z]+(?:'[A-Za-z]+)?")

        private val CONSONANT_SOUND_VOWEL_WORDS = setOf(
            "university", "uniform", "union", "unit", "unique", "user", "useful", "usual", "european",
            "one", "once", "umbrella" // 'umbrella' IS vowel sound, removed below
        ) - "umbrella"

        private val VOWEL_SOUND_CONSONANT_WORDS = setOf(
            "hour", "honest", "honor", "honour", "heir", "honestly", "hourly"
        )

        private val UNCOUNTABLE_PLURALS = mapOf(
            "informations" to "information",
            "advices" to "advice",
            "furnitures" to "furniture",
            "homeworks" to "homework",
            "equipments" to "equipment",
            "luggages" to "luggage",
            "baggages" to "baggage",
            "knowledges" to "knowledge",
            "moneys" to "money",
            "newses" to "news",
            "traffics" to "traffic",
            "weathers" to "weather",
            "researches" to "research",
            "feedbacks" to "feedback"
        )

        private val IRREGULAR_PLURALS = mapOf(
            "child" to "children", "person" to "people", "man" to "men", "woman" to "women",
            "foot" to "feet", "tooth" to "teeth", "mouse" to "mice", "goose" to "geese",
            "sheep" to "sheep", "fish" to "fish", "deer" to "deer"
        )

        private val NON_PLURAL_ADJECTIVES_OR_WORDS = setOf(
            "more", "much", "good", "new", "old", "young", "happy", "big", "small", "other",
            "different", "important", "beautiful", "interesting", "very", "well", "tall", "short",
            "long", "early", "late", "fast", "hard", "best", "better", "english", "free"
        )

        private val FORMAL_REPLACEMENTS = mapOf(
            "gonna" to "going to",
            "wanna" to "want to",
            "gotta" to "have to / must",
            "kinda" to "somewhat / rather",
            "sorta" to "somewhat / rather",
            "stuff" to "things / materials / items",
            "guys" to "everyone / colleagues / people"
        )

        private val CONTRACTIONS = mapOf(
            "don't" to "do not", "doesn't" to "does not", "didn't" to "did not",
            "can't" to "cannot", "won't" to "will not", "isn't" to "is not",
            "aren't" to "are not", "i'm" to "I am", "it's" to "it is",
            "we're" to "we are", "they're" to "they are", "i've" to "I have"
        )

        val LINKING_WORDS = listOf(
            "however", "moreover", "furthermore", "in addition", "on the other hand",
            "therefore", "consequently", "as a result", "for example", "for instance",
            "in conclusion", "firstly", "secondly", "finally", "although", "nevertheless",
            "because", "while", "whereas", "despite"
        )

        val DEFAULT_BASE_VERBS: Set<String> = setOf(
            "accept", "add", "agree", "allow", "answer", "arrive", "ask", "bake", "be", "become", "begin",
            "believe", "belong", "borrow", "bring", "build", "buy", "call", "carry", "change", "choose",
            "clean", "close", "come", "cook", "cost", "create", "cry", "cut", "dance", "decide", "deliver",
            "do", "draw", "drink", "drive", "eat", "enjoy", "explain", "fall", "feel", "find", "finish",
            "fly", "follow", "forget", "get", "give", "go", "grow", "happen", "have", "hear", "help",
            "hold", "hope", "improve", "include", "keep", "know", "learn", "leave", "lend", "like",
            "listen", "live", "look", "lose", "love", "make", "mean", "meet", "move", "need", "open",
            "pay", "play", "prefer", "prepare", "put", "rain", "read", "remember", "return", "run",
            "say", "see", "sell", "send", "show", "sing", "sit", "sleep", "speak", "spend", "stand",
            "start", "stay", "stop", "study", "swim", "take", "talk", "teach", "tell", "think", "travel",
            "try", "turn", "understand", "use", "visit", "wait", "walk", "want", "wash", "watch", "wear",
            "win", "work", "write"
        )

        fun conjugateThirdPerson(base: String): String = when (base) {
            "have" -> "has"
            "be" -> "is"
            "go" -> "goes"
            "do" -> "does"
            else -> when {
                base.endsWith("y") && base.length > 1 && base[base.length - 2] !in "aeiou" ->
                    base.dropLast(1) + "ies"
                base.endsWith("s") || base.endsWith("sh") || base.endsWith("ch") ||
                    base.endsWith("x") || base.endsWith("z") || base.endsWith("o") -> base + "es"
                else -> base + "s"
            }
        }

        fun pluralize(noun: String): String = when {
            noun.endsWith("y") && noun.length > 1 && noun[noun.length - 2] !in "aeiou" -> noun.dropLast(1) + "ies"
            noun.endsWith("s") || noun.endsWith("sh") || noun.endsWith("ch") ||
                noun.endsWith("x") || noun.endsWith("z") -> noun + "es"
            noun.endsWith("f") -> noun.dropLast(1) + "ves"
            noun.endsWith("fe") -> noun.dropLast(2) + "ves"
            else -> noun + "s"
        }

        /** Maps an inflected verb back to its base form when unambiguous. */
        fun baseFormOf(inflected: String): String? {
            if (inflected in DEFAULT_BASE_VERBS) return inflected
            IRREGULAR_VERBS[inflected]?.let { return it }
            if (inflected.endsWith("ies") && inflected.length > 4) return inflected.dropLast(3) + "y"
            if (inflected.endsWith("es") && inflected.length > 3) {
                val stem = inflected.dropLast(2)
                if (stem in DEFAULT_BASE_VERBS || stem.endsWith("s") || stem.endsWith("sh") ||
                    stem.endsWith("ch") || stem.endsWith("x") || stem.endsWith("o")
                ) return stem
            }
            if (inflected.endsWith("s") && !inflected.endsWith("ss") && inflected.length > 3) {
                val stem = inflected.dropLast(1)
                if (stem in DEFAULT_BASE_VERBS) return stem
            }
            if (inflected.endsWith("ing") && inflected.length > 5) {
                val stem = inflected.dropLast(3)
                if (stem in DEFAULT_BASE_VERBS) return stem
                if ((stem + "e") in DEFAULT_BASE_VERBS) return stem + "e"
                if (stem.length >= 2 && stem.last() == stem[stem.lastIndex - 1] && stem.dropLast(1) in DEFAULT_BASE_VERBS) {
                    return stem.dropLast(1)
                }
            }
            if (inflected.endsWith("ed") && inflected.length > 4) {
                val stem = inflected.dropLast(2)
                if (stem in DEFAULT_BASE_VERBS) return stem
                if ((stem + "e") in DEFAULT_BASE_VERBS) return stem + "e"
            }
            return null
        }

        private val IRREGULAR_VERBS = mapOf(
            "went" to "go", "gone" to "go", "goes" to "go",
            "has" to "have", "had" to "have",
            "did" to "do", "done" to "do", "does" to "do",
            "saw" to "see", "seen" to "see",
            "ate" to "eat", "eaten" to "eat",
            "took" to "take", "taken" to "take",
            "made" to "make", "wrote" to "write", "written" to "write",
            "spoke" to "speak", "spoken" to "speak",
            "said" to "say", "told" to "tell", "thought" to "think",
            "bought" to "buy", "brought" to "bring", "taught" to "teach",
            "came" to "come", "gave" to "give", "given" to "give",
            "knew" to "know", "known" to "know", "found" to "find",
            "left" to "leave", "felt" to "feel", "met" to "meet",
            "ran" to "run", "sat" to "sit", "slept" to "sleep",
            "studied" to "study", "tries" to "try", "tried" to "try",
            "was" to "be", "were" to "be", "been" to "be", "is" to "be", "are" to "be", "am" to "be"
        )

        val DEFAULT_CONFUSED_RULES = listOf(
            ConfusedWordRule(
                "confused_possessive_their",
                Regex("(?i)\\btheir\\s+(going|coming|working|studying|happy|here|not|very)\\b"),
                "they're (they are) + verb/adjective",
                "Before a verb or adjective, you probably mean 'they're' (they are), not the possessive 'their'.",
                "ከግስ ወይም ከቃል መግለጫ በፊት 'they're' (they are) ሊሆን ይገባል፤ 'their' የባለቤትነት ምትክ ነው።"
            ),
            ConfusedWordRule(
                "confused_your",
                Regex("(?i)\\byour\\s+(welcome|going|coming|not|very|happy|right|late)\\b"),
                "you're (you are)",
                "Before 'welcome/going/not/very', use 'you're' (you are). 'Your' shows possession.",
                "'your' የባለቤትነት ነው፤ 'you are' ማለት ሲፈልጉ 'you're' ይጠቀሙ።"
            ),
            ConfusedWordRule(
                "confused_its",
                Regex("(?i)\\bits\\s+(a|an|the|very|not|been|important|difficult|easy|hard|time)\\b"),
                "it's (it is / it has)",
                "'It's' means 'it is' or 'it has'; 'its' shows possession.",
                "'It's' ማለት 'it is' ወይም 'it has' ማለት ነው፤ 'its' የባለቤትነት ነው።"
            ),
            ConfusedWordRule(
                "confused_than",
                Regex("(?i)\\b(bigger|smaller|better|worse|more|less|faster|taller|older|younger)\\s+then\\b"),
                "than",
                "Use 'than' for comparisons ('better than'), and 'then' for time or sequence ('first..., then...').",
                "ለንጽጽር 'than' ('better than')፣ ለጊዜ ቅደም ተከተል 'then' ይጠቀሙ።"
            ),
            ConfusedWordRule(
                "confused_loose",
                Regex("(?i)\\b(don't|did not|didn't|will not|won't|not to|to)\\s+loose\\b"),
                "lose",
                "'Lose' (verb) means to misplace or be defeated; 'loose' (adjective) means not tight.",
                "'lose' ማጣት ማለት ነው፤ 'loose' ቅልቅል የሆነ ማለት ነው።"
            ),
            ConfusedWordRule(
                "confused_much_many",
                Regex("(?i)\\bmuch\\s+(people|books|students|friends|cars|children|things|words|questions)\\b"),
                "many",
                "Use 'many' with countable plural nouns ('many people'), and 'much' with uncountable nouns ('much water').",
                "ከሚቆጠሩ ብዙ ስሞች ጋር 'many' ('many people')፣ ከማይቆጠሩ ስሞች ጋር 'much' ('much water') ይጠቀሙ።"
            )
        )
    }
}
