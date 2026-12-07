package com.englishmaster.academy.data.repository

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.ContentTrack
import com.englishmaster.academy.core.common.ExamKind
import com.englishmaster.academy.core.common.PhraseKind
import com.englishmaster.academy.core.common.ReadingGenre
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.core.common.SpeakingCategory
import com.englishmaster.academy.core.database.AcademyDatabase
import com.englishmaster.academy.core.database.entity.LessonEntity
import com.englishmaster.academy.core.database.entity.LevelEntity
import com.englishmaster.academy.data.mapper.toDomain
import com.englishmaster.academy.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Read access to curriculum, skills, questions, exams, and achievements stored in Room. */
class ContentRepository(private val db: AcademyDatabase) {
    private val contentDao get() = db.contentDao()
    private val skillDao get() = db.skillContentDao()
    private val lexiconDao get() = db.lexiconDao()

    fun observeLevels(): Flow<List<LevelEntity>> = contentDao.observeLevels()
    suspend fun getLevel(code: String): LevelEntity? = contentDao.getLevel(code)

    fun observeUnits(level: CefrLevel): Flow<List<CourseUnit>> =
        contentDao.observeUnits(level.code).map { list -> list.map { it.toDomain() } }
    suspend fun getUnit(unitId: String): CourseUnit? = contentDao.getUnit(unitId)?.toDomain()

    fun observeLessons(level: CefrLevel, track: ContentTrack = ContentTrack.CORE): Flow<List<Lesson>> =
        contentDao.observeLessons(level.code, track.name).map { list -> list.map { it.toDomain() } }

    fun observeLessonEntities(level: CefrLevel, track: ContentTrack = ContentTrack.CORE): Flow<List<LessonEntity>> =
        contentDao.observeLessons(level.code, track.name)

    fun observeTrackLessons(track: ContentTrack): Flow<List<Lesson>> =
        contentDao.observeTrackLessons(track.name).map { list ->
            list.sortedWith(compareBy({ CefrLevel.fromCode(it.levelCode).rank }, { it.lessonNumber })).map { it.toDomain() }
        }

    suspend fun getLessonsForUnit(unitId: String): List<Lesson> =
        contentDao.getLessonsForUnit(unitId).map { it.toDomain() }

    suspend fun getLesson(lessonId: String): Lesson? = contentDao.getLesson(lessonId)?.toDomain()
    suspend fun getLessonEntity(lessonId: String): LessonEntity? = contentDao.getLesson(lessonId)
    fun observeLesson(lessonId: String): Flow<Lesson?> =
        contentDao.observeLesson(lessonId).map { it?.toDomain() }

    suspend fun getFirstLesson(level: CefrLevel): Lesson? = contentDao.getFirstLesson(level.code)?.toDomain()
    suspend fun getNextLesson(level: CefrLevel, currentLessonId: String): Lesson? =
        contentDao.getNextLesson(level.code, currentLessonId)?.toDomain()
    suspend fun countCoreLessons(level: CefrLevel): Int = contentDao.countCoreLessons(level.code)

    /** Next core lesson for a learner: first incomplete/unstarted lesson at or after their current level. */
    suspend fun getRecommendedLesson(profileId: String, level: CefrLevel): Lesson? {
        val lessons = contentDao.observeLessons(level.code, ContentTrack.CORE.name).first()
        val lastOpened = db.learnerDao().getLastInProgressLesson(profileId) ?: db.learnerDao().getLastOpenedLesson(profileId)
        val inProgress = lastOpened?.let { contentDao.getLesson(it.lessonId) }
        if (inProgress != null && inProgress.levelCode == level.code && inProgress.track == ContentTrack.CORE.name &&
            lastOpened.status != "COMPLETED"
        ) return inProgress.toDomain()

        // Find first lesson without COMPLETED progress at this level.
        for (entity in lessons) {
            val p = db.learnerDao().getLessonProgress(profileId, entity.id)
            if (p?.status != "COMPLETED") return entity.toDomain()
        }
        // Level fully completed -> move to next CEFR level's first lesson, else return last lesson for review.
        return level.next?.let { contentDao.getFirstLesson(it.code)?.toDomain() } ?: lessons.lastOrNull()?.toDomain()
    }

    // ---- Questions ----
    suspend fun getQuestions(ids: List<String>): List<Question> {
        if (ids.isEmpty()) return emptyList()
        val byId = ids.distinct().chunked(500).flatMap { contentDao.getQuestionsByIds(it) }.associateBy { it.id }
        return ids.mapNotNull { byId[it]?.toDomain() }
    }
    suspend fun getQuestionsForOwner(ownerId: String): List<Question> =
        contentDao.getQuestionsForOwner(ownerId).map { it.toDomain() }
    suspend fun getCustomQuiz(skills: List<Skill>, levels: List<CefrLevel>, limit: Int = 10): List<Question> =
        contentDao.getCustomQuizQuestions(skills.map { it.name }, levels.map { it.code }, limit).map { it.toDomain() }
    suspend fun getCustomQuizByTopics(
        skills: List<Skill>, levels: List<CefrLevel>, topics: List<String>, limit: Int = 10
    ): List<Question> = contentDao.getCustomQuizByTopics(
        skills.map { it.name }, levels.map { it.code }, topics, limit
    ).map { it.toDomain() }

    // ---- Grammar ----
    fun observeGrammarTopics(level: CefrLevel? = null, category: String? = null): Flow<List<GrammarTopic>> =
        skillDao.observeGrammarTopics(level?.code, category).map { list -> list.map { it.toDomain() } }
    fun observeGrammarCategories(): Flow<List<String>> = skillDao.observeGrammarCategories()
    suspend fun getGrammarTopic(id: String): GrammarTopic? = skillDao.getGrammarTopic(id)?.toDomain()
    fun observeGrammarTopic(id: String): Flow<GrammarTopic?> = skillDao.observeGrammarTopic(id).map { it?.toDomain() }
    suspend fun getGrammarTopics(ids: List<String>): List<GrammarTopic> =
        if (ids.isEmpty()) emptyList() else skillDao.getGrammarTopicsByIds(ids).map { it.toDomain() }

    // ---- Reading ----
    fun observeReadings(level: CefrLevel? = null, genre: ReadingGenre? = null): Flow<List<ReadingPassage>> =
        skillDao.observeReadingPassages(level?.code, genre?.name).map { list ->
            list.sortedWith(compareBy({ CefrLevel.fromCode(it.levelCode).rank }, { it.wordCount }, { it.titleEn })).map { it.toDomain() }
        }
    suspend fun getReading(id: String): ReadingPassage? = skillDao.getReadingPassage(id)?.toDomain()
    fun observeReading(id: String): Flow<ReadingPassage?> = skillDao.observeReadingPassage(id).map { it?.toDomain() }

    // ---- Listening ----
    fun observeListenings(level: CefrLevel? = null, genre: String? = null, accent: String? = null): Flow<List<ListeningTrack>> =
        skillDao.observeListeningTracks(level?.code, genre, accent).map { list ->
            list.sortedWith(compareBy({ CefrLevel.fromCode(it.levelCode).rank }, { it.durationSeconds })).map { it.toDomain() }
        }
    suspend fun getListening(id: String): ListeningTrack? = skillDao.getListeningTrack(id)?.toDomain()
    fun observeListening(id: String): Flow<ListeningTrack?> = skillDao.observeListeningTrack(id).map { it?.toDomain() }

    // ---- Speaking ----
    fun observeSpeakings(level: CefrLevel? = null, category: SpeakingCategory? = null): Flow<List<SpeakingScenario>> =
        skillDao.observeSpeakingScenarios(level?.code, category?.name).map { list ->
            list.sortedWith(compareBy({ CefrLevel.fromCode(it.levelCode).rank }, { it.titleEn })).map { it.toDomain() }
        }
    suspend fun getSpeaking(id: String): SpeakingScenario? = skillDao.getSpeakingScenario(id)?.toDomain()
    suspend fun getSpeakingEntity(id: String) = skillDao.getSpeakingScenario(id)
    fun observeSpeaking(id: String): Flow<SpeakingScenario?> = skillDao.observeSpeakingScenario(id).map { it?.toDomain() }

    // ---- Pronunciation ----
    fun observePronunciation(kind: String? = null): Flow<List<PronunciationItem>> {
        val source = if (kind == null) lexiconDao.observeAllPronunciation() else lexiconDao.observePronunciationByKind(kind)
        return source.map { list ->
            val ordered = if (kind == null) list.sortedWith(compareBy({ PRON_KIND_ORDER.indexOf(it.kind).let { i -> if (i < 0) 99 else i } }, { it.id })) else list
            ordered.map { it.toDomain() }
        }
    }
    suspend fun getPronunciationItem(id: String): PronunciationItem? = lexiconDao.getPronunciationItem(id)?.toDomain()

    // ---- Phrases ----
    fun observePhrases(kind: PhraseKind, level: CefrLevel? = null): Flow<List<PhraseEntry>> =
        lexiconDao.observePhrases(kind.name, level?.code).map { list -> list.map { it.toDomain() } }
    suspend fun getPhrase(id: String): PhraseEntry? = lexiconDao.getPhrase(id)?.toDomain()
    suspend fun countPhrases(kind: PhraseKind): Int = lexiconDao.countPhrases(kind.name)

    // ---- Exams ----
    suspend fun getExam(id: String): Exam? = contentDao.getExam(id)?.toDomain()
    fun observeExam(id: String): Flow<Exam?> = contentDao.observeExam(id).map { it?.toDomain() }
    fun observeExams(kinds: List<ExamKind>): Flow<List<Exam>> =
        contentDao.observeExamsByKinds(kinds.map { it.name }).map { list ->
            list.sortedWith(compareBy({ kinds.indexOf(ExamKind.fromName(it.kind)) }, { CefrLevel.fromCode(it.levelCode).rank }, { it.id }))
                .map { it.toDomain() }
        }
    suspend fun getPlacementExam(): Exam? =
        contentDao.getAllExams().firstOrNull { it.kind == ExamKind.PLACEMENT.name }?.toDomain()
    suspend fun getAllExams(): List<Exam> = contentDao.getAllExams().map { it.toDomain() }

    fun observeAchievementCatalog(): Flow<List<Achievement>> =
        contentDao.observeAchievements().map { list -> list.map { it.toDomain() } }
    suspend fun getAchievementCatalog(): List<Achievement> = contentDao.getAchievements().map { it.toDomain() }

    companion object {
        val PRON_KIND_ORDER = listOf("ALPHABET", "VOWEL", "CONSONANT", "MINIMAL_PAIR", "PROSODY")
    }
}
