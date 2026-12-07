package com.englishmaster.academy.data.mapper

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.ContentTrack
import com.englishmaster.academy.core.common.ExamKind
import com.englishmaster.academy.core.common.ListeningGenre
import com.englishmaster.academy.core.common.PhraseKind
import com.englishmaster.academy.core.common.QuestionType
import com.englishmaster.academy.core.common.ReadingGenre
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.core.common.SpeakingCategory
import com.englishmaster.academy.core.database.entity.*
import com.englishmaster.academy.data.seed.*
import com.englishmaster.academy.domain.model.*
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

object SeedCodecs {
    val json: Json = SeedJson
    private val stringList = ListSerializer(String.serializer())
    private val longList = ListSerializer(Long.serializer())

    fun strings(list: List<String>): String = json.encodeToString(stringList, list)
    fun longs(list: List<Long>): String = json.encodeToString(longList, list)
    fun parseStrings(raw: String?): List<String> =
        if (raw.isNullOrBlank()) emptyList() else runCatching { json.decodeFromString(stringList, raw) }.getOrDefault(emptyList())
    fun parseLongs(raw: String?): List<Long> =
        if (raw.isNullOrBlank()) emptyList() else runCatching { json.decodeFromString(longList, raw) }.getOrDefault(emptyList())
    inline fun <reified T> encode(value: T): String = json.encodeToString(value)
    inline fun <reified T> decode(raw: String?, fallback: T): T =
        if (raw.isNullOrBlank()) fallback else runCatching { json.decodeFromString<T>(raw) }.getOrDefault(fallback)
}

// ---------------- DTO -> Room Entity ----------------

fun LevelDto.toEntity() = LevelEntity(
    code = code, sortOrder = sortOrder, titleEn = titleEn, titleAm = titleAm,
    descriptionEn = descriptionEn, descriptionAm = descriptionAm,
    objectivesJson = SeedCodecs.strings(objectivesEn),
    objectivesAmJson = SeedCodecs.strings(objectivesAm),
    targetVocabCount = targetVocabCount, targetHours = targetHours, colorHex = colorHex
)

fun UnitDto.toEntity() = UnitEntity(
    id = id, levelCode = levelCode, unitNumber = unitNumber, titleEn = titleEn, titleAm = titleAm,
    theme = theme, summaryEn = summaryEn, summaryAm = summaryAm, unitTestExamId = unitTestExamId
)

fun AchievementDto.toEntity() = AchievementEntity(
    id = id, titleEn = titleEn, titleAm = titleAm, descriptionEn = descriptionEn, descriptionAm = descriptionAm,
    iconName = iconName, category = category, xpReward = xpReward,
    conditionType = conditionType, conditionTarget = conditionTarget, tier = tier
)

fun LessonDto.toEntity() = LessonEntity(
    id = id, levelCode = levelCode, unitId = unitId, track = track, lessonNumber = lessonNumber,
    titleEn = titleEn, titleAm = titleAm,
    objectivesJson = SeedCodecs.strings(objectives),
    grammarTopicIdsJson = SeedCodecs.strings(grammarTopicIds),
    vocabWordIdsJson = SeedCodecs.longs(vocabWordIds),
    readingPassageId = readingPassageId, listeningTrackId = listeningTrackId, speakingScenarioId = speakingScenarioId,
    speakingTaskJson = SeedCodecs.encode(speakingTask),
    writingTaskJson = SeedCodecs.encode(writingTask),
    contentEnJson = SeedCodecs.encode(contentBlocks),
    contentAmJson = SeedCodecs.encode(contentAmBlocks),
    exerciseQuestionIdsJson = SeedCodecs.strings(exerciseQuestionIds),
    estimatedMinutes = estimatedMinutes, xpReward = xpReward
)

fun GrammarTopicDto.toEntity() = GrammarTopicEntity(
    id = id, levelCode = levelCode, category = category, titleEn = titleEn, titleAm = titleAm,
    summaryEn = summaryEn, summaryAm = summaryAm,
    explanationEnJson = SeedCodecs.encode(sections),
    explanationAm = explanationAm,
    formulaeJson = SeedCodecs.encode(formulae),
    examplesJson = SeedCodecs.encode(examples),
    commonMistakesJson = SeedCodecs.encode(commonMistakes),
    exerciseQuestionIdsJson = SeedCodecs.strings(exerciseQuestionIds),
    orderIndex = orderIndex
)

fun GrammarTopicDto.toFts(index: Int) = GrammarFtsEntity(
    rowId = index + 1, contentId = id, titleEn = titleEn, titleAm = titleAm, summaryEn = summaryEn, explanationAm = explanationAm
)

fun ReadingPassageDto.toEntity() = ReadingPassageEntity(
    id = id, levelCode = levelCode, genre = genre, titleEn = titleEn, subtitle = subtitle, bodyText = bodyText,
    summaryAm = summaryAm, wordCount = wordCount, estimatedMinutes = estimatedMinutes,
    fleschKincaidGrade = fleschKincaidGrade, sourceAttribution = sourceAttribution,
    vocabWordIdsJson = SeedCodecs.longs(vocabWordIds), questionIdsJson = SeedCodecs.strings(questionIds)
)

fun ReadingPassageDto.toFts(index: Int) = ReadingFtsEntity(
    rowId = index + 1, contentId = id, titleEn = titleEn, bodyText = bodyText
)

fun ListeningTrackDto.toEntity() = ListeningTrackEntity(
    id = id, levelCode = levelCode, genre = genre, titleEn = titleEn, titleAm = titleAm, accent = accent,
    audioPath = audioPath, durationSeconds = durationSeconds,
    transcriptJson = SeedCodecs.encode(transcript),
    glossaryJson = SeedCodecs.encode(glossary),
    questionIdsJson = SeedCodecs.strings(questionIds),
    dictationText = dictationText
)

@kotlinx.serialization.Serializable
private data class BranchingEnvelope(
    val startNodeId: String,
    val nodes: List<DialogueNodeDto>,
    val audioByAccent: Map<String, String> = emptyMap(),
    val nodeAudioByAccent: Map<String, Map<String, String>> = emptyMap()
)

fun SpeakingScenarioDto.toEntity(): SpeakingScenarioEntity {
    val fullAudio = mapOf("US" to "audio/speaking/${id}_us.mp3", "GB" to "audio/speaking/${id}_gb.mp3")
    val nodeAudio = simulatorNodes.associate { it.id to it.npcAudioPathsByAccent }
    return SpeakingScenarioEntity(
        id = id, levelCode = levelCode, category = category, titleEn = titleEn, titleAm = titleAm,
        descriptionEn = descriptionEn, descriptionAm = descriptionAm,
        usefulPhrasesJson = SeedCodecs.encode(usefulPhrases),
        dialogueJson = SeedCodecs.encode(dialogue),
        branchingJson = SeedCodecs.encode(BranchingEnvelope(startNodeId, simulatorNodes, fullAudio, nodeAudio)),
        pronunciationFocusJson = SeedCodecs.strings(pronunciationFocus)
    )
}

fun PronunciationItemDto.toEntity() = PronunciationEntity(
    id = id, kind = kind, symbol = symbol, titleEn = titleEn, titleAm = titleAm,
    descriptionEn = descriptionEn, descriptionAm = descriptionAm,
    exampleWordsJson = SeedCodecs.strings(exampleWords),
    audioUs = audioUs, audioGb = audioGb,
    extraJson = SeedCodecs.encode(mapOf("tips" to tips))
)

fun ExamDto.toEntity() = ExamEntity(
    id = id, kind = kind, levelCode = levelCode, titleEn = titleEn, titleAm = titleAm,
    descriptionEn = descriptionEn, descriptionAm = descriptionAm,
    questionIdsJson = SeedCodecs.strings(questionIds),
    durationMinutes = durationMinutes, passingScorePercent = passingScorePercent, disclaimer = disclaimer
)

fun QuestionDto.toEntity() = QuestionEntity(
    id = id, skill = skill, type = type, levelCode = levelCode, ownerId = ownerId,
    promptEn = promptEn, promptAm = promptAm, contextText = contextText,
    optionsJson = SeedCodecs.strings(options),
    correctAnswer = correctAnswer, explanationEn = explanationEn, explanationAm = explanationAm,
    topicTag = topicTag, difficulty = difficulty, timeLimitSeconds = timeLimitSeconds
)

fun VocabWordDto.toEntity() = VocabWordEntity(
    id = id, word = word, normalizedWord = normalizedWord, partOfSpeech = partOfSpeech,
    levelCode = levelCode, category = category, definitionEn = definitionEn, translationAm = translationAm,
    exampleEn = exampleEn, exampleAm = exampleAm, ipaUs = ipaUs, ipaGb = ipaGb,
    synonymsJson = SeedCodecs.strings(synonyms), antonymsJson = SeedCodecs.strings(antonyms),
    bundledAudioUs = bundledAudioUs, bundledAudioGb = bundledAudioGb,
    frequencyRank = frequencyRank, translationSource = translationSource
)

fun VocabWordDto.toFts(index: Int) = VocabFtsEntity(
    rowId = index + 1, contentId = id.toString(), word = word, definitionEn = definitionEn,
    translationAm = translationAm, synonymsJson = SeedCodecs.strings(synonyms)
)

fun PhraseDto.toEntity() = PhraseEntity(
    id = id, kind = kind, phrase = phrase, levelCode = levelCode, topic = topic, register = register,
    meaningEn = meaningEn, meaningAm = meaningAm, exampleEn = exampleEn, exampleAm = exampleAm,
    extraJson = extraJson, meaningSource = meaningSource
)

fun PhraseDto.toFts(index: Int) = PhraseFtsEntity(
    rowId = index + 1, contentId = id, phrase = phrase, meaningEn = meaningEn, meaningAm = meaningAm
)

// ---------------- Room Entity -> Domain Model ----------------

fun UnitEntity.toDomain() = CourseUnit(
    id = id, level = CefrLevel.fromCode(levelCode), unitNumber = unitNumber, titleEn = titleEn, titleAm = titleAm,
    theme = theme, summaryEn = summaryEn, summaryAm = summaryAm, unitTestExamId = unitTestExamId
)

fun LessonEntity.toDomain() = Lesson(
    id = id, level = CefrLevel.fromCode(levelCode), unitId = unitId,
    track = ContentTrack.fromName(track), lessonNumber = lessonNumber, titleEn = titleEn, titleAm = titleAm,
    objectives = SeedCodecs.parseStrings(objectivesJson),
    grammarTopicIds = SeedCodecs.parseStrings(grammarTopicIdsJson),
    vocabWordIds = SeedCodecs.parseLongs(vocabWordIdsJson),
    readingPassageId = readingPassageId, listeningTrackId = listeningTrackId, speakingScenarioId = speakingScenarioId,
    speakingTask = SeedCodecs.decode<SpeakingTaskDto?>(speakingTaskJson, null)?.toDomain(),
    writingTask = SeedCodecs.decode<WritingTaskDto?>(writingTaskJson, null)?.toDomain(),
    contentBlocks = SeedCodecs.decode<List<ContentBlockDto>>(contentEnJson, emptyList()).map { it.toDomain() },
    exerciseQuestionIds = SeedCodecs.parseStrings(exerciseQuestionIdsJson),
    estimatedMinutes = estimatedMinutes, xpReward = xpReward
)

fun LessonEntity.amharicBlocks(): List<ContentBlock> =
    SeedCodecs.decode<List<ContentBlockDto>>(contentAmJson, emptyList()).map { it.toDomain() }

fun ContentBlockDto.toDomain() = ContentBlock(
    kind = runCatching { BlockKind.valueOf(kind) }.getOrDefault(BlockKind.PARAGRAPH),
    textEn = textEn, textAm = textAm, items = items
)

fun SpeakingTaskDto.toDomain() = SpeakingTask(
    promptEn = promptEn, promptAm = promptAm, sampleAnswerEn = sampleAnswerEn, keyPhrases = keyPhrases
)

fun WritingTaskDto.toDomain() = WritingTask(
    id = id, level = CefrLevel.fromCode(level), genre = WritingGenre.fromName(genre),
    titleEn = titleEn, titleAm = titleAm, promptEn = promptEn, promptAm = promptAm,
    minWords = minWords, targetWords = targetWords, structureHints = structureHints,
    usefulPhrases = usefulPhrases, modelAnswerEn = modelAnswerEn, modelAnswerNotes = modelAnswerNotes
)

fun GrammarTopicEntity.toDomain() = GrammarTopic(
    id = id, level = CefrLevel.fromCode(levelCode), category = category, titleEn = titleEn, titleAm = titleAm,
    summaryEn = summaryEn, summaryAm = summaryAm,
    sections = SeedCodecs.decode<List<GrammarSectionDto>>(explanationEnJson, emptyList()).map {
        GrammarSection(it.headingEn, it.headingAm, it.bodyEn, it.bodyAm, it.bulletPoints)
    },
    explanationAm = explanationAm,
    formulae = SeedCodecs.decode<List<FormulaRowDto>>(formulaeJson, emptyList()).map {
        FormulaRow(it.form, it.structureEn, it.exampleEn)
    },
    examples = SeedCodecs.decode<List<ExamplePairDto>>(examplesJson, emptyList()).map {
        ExamplePair(it.en, it.am, it.noteEn)
    },
    commonMistakes = SeedCodecs.decode<List<MistakePairDto>>(commonMistakesJson, emptyList()).map {
        MistakePair(it.wrong, it.correct, it.explanationEn, it.explanationAm)
    },
    exerciseQuestionIds = SeedCodecs.parseStrings(exerciseQuestionIdsJson)
)

fun VocabWordEntity.toDomain() = VocabWord(
    id = id, word = word, normalizedWord = normalizedWord, partOfSpeech = partOfSpeech,
    level = CefrLevel.fromCode(levelCode), category = category, definitionEn = definitionEn, translationAm = translationAm,
    exampleEn = exampleEn, exampleAm = exampleAm, ipaUs = ipaUs, ipaGb = ipaGb,
    synonyms = SeedCodecs.parseStrings(synonymsJson), antonyms = SeedCodecs.parseStrings(antonymsJson),
    bundledAudioUs = bundledAudioUs, bundledAudioGb = bundledAudioGb,
    frequencyRank = frequencyRank, translationSource = translationSource
)

fun ReadingPassageEntity.toDomain() = ReadingPassage(
    id = id, level = CefrLevel.fromCode(levelCode), genre = ReadingGenre.fromName(genre),
    titleEn = titleEn, subtitle = subtitle,
    paragraphs = bodyText.split(Regex("\\n\\s*\\n")).filter { it.isNotBlank() },
    summaryAm = summaryAm, wordCount = wordCount, estimatedMinutes = estimatedMinutes,
    fleschKincaidGrade = fleschKincaidGrade, sourceAttribution = sourceAttribution,
    vocabWordIds = SeedCodecs.parseLongs(vocabWordIdsJson), questionIds = SeedCodecs.parseStrings(questionIdsJson)
)

fun ListeningTrackEntity.toDomain() = ListeningTrack(
    id = id, level = CefrLevel.fromCode(levelCode), genre = ListeningGenre.fromName(genre),
    titleEn = titleEn, titleAm = titleAm, accent = accent, audioPath = audioPath, durationSeconds = durationSeconds,
    transcript = SeedCodecs.decode<List<TranscriptLineDto>>(transcriptJson, emptyList()).map {
        TranscriptLine(it.speaker, it.text, it.startSeconds)
    },
    glossary = SeedCodecs.decode<List<ExamplePairDto>>(glossaryJson, emptyList()).map {
        ExamplePair(it.en, it.am, it.noteEn)
    },
    questionIds = SeedCodecs.parseStrings(questionIdsJson), dictationText = dictationText
)

fun SpeakingScenarioEntity.toDomain() = SpeakingScenario(
    id = id, level = CefrLevel.fromCode(levelCode), category = SpeakingCategory.fromName(category),
    titleEn = titleEn, titleAm = titleAm, descriptionEn = descriptionEn, descriptionAm = descriptionAm,
    usefulPhrases = SeedCodecs.decode<List<UsefulPhraseDto>>(usefulPhrasesJson, emptyList()).map {
        UsefulPhrase(it.en, it.am, it.noteEn)
    },
    dialogue = SeedCodecs.decode<List<DialogueTurnDto>>(dialogueJson, emptyList()).map {
        DialogueTurn(it.speaker, it.textEn, it.textAm, it.audioPath, it.noteEn)
    },
    simulatorNodes = branchingEnvelope().nodes.map { n ->
        DialogueNode(
            id = n.id, npcLineEn = n.npcLineEn, npcLineAm = n.npcLineAm, npcAudioPath = n.npcAudioPath,
            choices = n.choices.map { c ->
                DialogueChoice(
                    id = c.id, textEn = c.textEn,
                    quality = runCatching { ChoiceQuality.valueOf(c.quality) }.getOrDefault(ChoiceQuality.ACCEPTABLE),
                    feedbackEn = c.feedbackEn, feedbackAm = c.feedbackAm, nextNodeId = c.nextNodeId
                )
            },
            isEnding = n.isEnding, endingNoteEn = n.endingNoteEn
        )
    },
    startNodeId = branchingEnvelope().startNodeId,
    pronunciationFocus = SeedCodecs.parseStrings(pronunciationFocusJson)
)

private fun SpeakingScenarioEntity.branchingEnvelope(): BranchingEnvelope =
    SeedCodecs.decode(branchingJson, BranchingEnvelope("start", emptyList()))

fun SpeakingScenarioEntity.turnAudio(turnIndex: Int, accent: String): String? {
    val turns = SeedCodecs.decode<List<DialogueTurnDto>>(dialogueJson, emptyList())
    val turn = turns.getOrNull(turnIndex) ?: return null
    turn.audioPathsByAccent[accent]?.let { return it }
    // Bundled speaking dialogue clips are emitted in exact US/GB twin pairs (verified by verify_packaged_assets.py);
    // some shards only list US in audioPathsByAccent, so resolve the accent twin before falling back.
    val base = turn.audioPath
    if (!base.isNullOrBlank()) {
        val ac = accent.lowercase()
        val twin = when {
            base.endsWith("_us.mp3") -> base.removeSuffix("_us.mp3") + "_$ac.mp3"
            base.endsWith("_gb.mp3") -> base.removeSuffix("_gb.mp3") + "_$ac.mp3"
            else -> null
        }
        if (twin != null) return twin
    }
    return base
}

fun SpeakingScenarioEntity.fullDialogueAudio(accent: String): String =
    branchingEnvelope().audioByAccent[accent] ?: "audio/speaking/${id}_${accent.lowercase()}.mp3"

fun SpeakingScenarioEntity.nodeAudio(nodeId: String, accent: String): String? =
    branchingEnvelope().nodeAudioByAccent[nodeId]?.get(accent)
        ?: "audio/speaking/${id}_${nodeId}_${accent.lowercase()}.mp3"

fun PhraseEntity.extra(): PhraseExtraDto = SeedCodecs.decode(extraJson, PhraseExtraDto())

fun PhraseEntity.toDomain(): PhraseEntry {
    val ex = extra()
    return PhraseEntry(
        id = id, kind = PhraseKind.fromName(kind), phrase = phrase, level = CefrLevel.fromCode(levelCode),
        topic = topic, register = register, meaningEn = meaningEn, meaningAm = meaningAm,
        exampleEn = exampleEn, exampleAm = exampleAm, synonyms = ex.synonyms, similar = ex.similar,
        grammarNote = ex.grammarNote.ifBlank { ex.structure }, meaningSource = meaningSource
    )
}

fun PronunciationEntity.toDomain(): PronunciationItem {
    val tips = SeedCodecs.decode<Map<String, List<String>>>(extraJson, emptyMap())["tips"].orEmpty()
    return PronunciationItem(
        id = id, kind = kind, symbol = symbol, titleEn = titleEn, titleAm = titleAm,
        descriptionEn = descriptionEn, descriptionAm = descriptionAm,
        exampleWords = SeedCodecs.parseStrings(exampleWordsJson),
        audioUs = audioUs, audioGb = audioGb, tips = tips
    )
}

fun QuestionEntity.toDomain() = Question(
    id = id, skill = Skill.fromName(skill), type = QuestionType.fromName(type), level = CefrLevel.fromCode(levelCode),
    ownerId = ownerId, promptEn = promptEn, promptAm = promptAm, contextText = contextText,
    options = SeedCodecs.parseStrings(optionsJson), correctAnswer = correctAnswer,
    explanationEn = explanationEn, explanationAm = explanationAm,
    topicTag = topicTag, difficulty = difficulty, timeLimitSeconds = timeLimitSeconds
)

fun ExamEntity.toDomain() = Exam(
    id = id, kind = ExamKind.fromName(kind), level = CefrLevel.fromCode(levelCode),
    titleEn = titleEn, titleAm = titleAm, descriptionEn = descriptionEn, descriptionAm = descriptionAm,
    questionIds = SeedCodecs.parseStrings(questionIdsJson),
    durationMinutes = durationMinutes, passingScorePercent = passingScorePercent, disclaimer = disclaimer
)

fun AchievementEntity.toDomain() = Achievement(
    id = id, titleEn = titleEn, titleAm = titleAm, descriptionEn = descriptionEn, descriptionAm = descriptionAm,
    iconName = iconName, category = category, xpReward = xpReward,
    conditionType = conditionType, conditionTarget = conditionTarget, tier = tier
)
