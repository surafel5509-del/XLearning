package com.englishmaster.academy.domain

import com.englishmaster.academy.core.common.*
import com.englishmaster.academy.domain.model.*

object TestFixtures {
    fun word(
        id: Long = 1L,
        text: String = "coffee",
        pos: String = "noun",
        level: CefrLevel = CefrLevel.A1,
        definition: String = "a hot drink made from roasted beans",
        am: String = "ቡና",
        example: String = "I drink coffee in the morning.",
        source: String = "CURATED"
    ): VocabWord = VocabWord(
        id = id, word = text, normalizedWord = text.lowercase(), partOfSpeech = pos, level = level,
        category = "daily_life", definitionEn = definition, translationAm = am,
        exampleEn = example, exampleAm = "", ipaUs = "/ˈkɔːfi/", ipaGb = "/ˈkɒfi/",
        synonyms = emptyList(), antonyms = emptyList(), bundledAudioUs = "audio/vocab/us/$id.mp3",
        bundledAudioGb = null, frequencyRank = id.toInt(), translationSource = source
    )

    fun question(
        id: String,
        level: CefrLevel = CefrLevel.A1,
        skill: Skill = Skill.GRAMMAR,
        answer: String = "goes",
        options: List<String> = listOf("go", "goes", "going", "gone"),
        topic: String = "present_simple"
    ): Question = Question(
        id = id, skill = skill, type = QuestionType.MCQ, level = level, ownerId = "test_owner",
        promptEn = "She ___ to work every day.", promptAm = "እርሷ በየቀኑ ወደ ሥራ ___።",
        contextText = "", options = options, correctAnswer = answer,
        explanationEn = "Third-person singular takes -s in the present simple.",
        explanationAm = "በአሁን ጊዜ ሦስተኛ ሰው ነጠላ ግሥ «-s» ይወስዳል።",
        topicTag = topic, difficulty = (level.rank / 2 + 1).coerceIn(1, 3), timeLimitSeconds = 45
    )

    fun lesson(
        id: String = "les_a1_01",
        level: CefrLevel = CefrLevel.A1,
        title: String = "Introducing Yourself"
    ): Lesson = Lesson(
        id = id, level = level, unitId = "unit_a1_01", track = ContentTrack.CORE, lessonNumber = 1,
        titleEn = title, titleAm = "ራስን ማዋራት", objectives = listOf("Greet someone", "Say your name"),
        grammarTopicIds = listOf("gr_present_be"), vocabWordIds = listOf(1L, 2L),
        readingPassageId = null, listeningTrackId = null, speakingScenarioId = null,
        speakingTask = null, writingTask = null, contentBlocks = emptyList(),
        exerciseQuestionIds = emptyList(), estimatedMinutes = 8, xpReward = 20
    )

    fun grammar(
        id: String = "gr_present_simple",
        level: CefrLevel = CefrLevel.A1,
        title: String = "Present Simple"
    ): GrammarTopic = GrammarTopic(
        id = id, level = level, category = "Tenses", titleEn = title, titleAm = "አሁን ቀስቃሽ ጊዜ",
        summaryEn = "Use the present simple for habits and general truths.",
        summaryAm = "አሁን ቀስቃሽ ጊዜ ለልማዶች እና ለአጠቃላይ እውነታዎች ይጠቅማል።",
        sections = emptyList(), explanationAm = "ሦስተኛ ሰው ነጠላ -s/-es ይጨምራል።",
        formulae = emptyList(),
        examples = listOf(
            ExamplePair("She goes to school every day.", "እርሷ በየቀኑ ወደ ትምህርት ቤት ትሄዳለች።"),
            ExamplePair("They do not work on Sunday.", "እነርሱ እሁድ አይሰሩም።")
        ),
        commonMistakes = listOf(
            MistakePair("She go to school.", "She goes to school.", "Add -es after she/he/it.", "ከ she/he/it በኋላ -es ይጨምሩ።")
        ),
        exerciseQuestionIds = emptyList()
    )
}
