package com.englishmaster.academy.data.repository

import androidx.room.withTransaction
import com.englishmaster.academy.core.common.ClockProvider
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.core.database.AcademyDatabase
import com.englishmaster.academy.core.database.entity.WritingEntryEntity
import com.englishmaster.academy.data.mapper.SeedCodecs
import com.englishmaster.academy.domain.engine.writing.IssueCategory
import com.englishmaster.academy.domain.engine.writing.IssueSeverity
import com.englishmaster.academy.domain.engine.writing.RubricScores
import com.englishmaster.academy.domain.engine.writing.WritingIssue
import com.englishmaster.academy.domain.engine.writing.WritingReport
import com.englishmaster.academy.domain.model.WritingEntry
import com.englishmaster.academy.domain.model.WritingGenre
import com.englishmaster.academy.domain.model.WritingTask
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

@Serializable
data class SavedIssueDto(
    val startOffset: Int, val endOffset: Int, val severity: String, val category: String,
    val original: String, val suggestion: String, val explanationEn: String, val explanationAm: String, val ruleId: String
)

@Serializable
data class SavedWritingReportDto(
    val correctedText: String,
    val wordCount: Int,
    val sentenceCount: Int,
    val paragraphCount: Int,
    val averageSentenceLength: Float,
    val estimatedCefrLevel: String,
    val grammarAccuracy: Int,
    val mechanicsAndSpelling: Int,
    val vocabularyRange: Int,
    val coherenceAndCohesion: Int,
    val taskCompletion: Int,
    val overall: Int,
    val issues: List<SavedIssueDto>,
    val strengths: List<String>,
    val linkingWordsFound: List<String>,
    val limitations: List<String>
)

fun WritingReport.toSavedDto() = SavedWritingReportDto(
    correctedText = correctedText, wordCount = wordCount, sentenceCount = sentenceCount, paragraphCount = paragraphCount,
    averageSentenceLength = averageSentenceLength, estimatedCefrLevel = estimatedCefrLevel.code,
    grammarAccuracy = scores.grammarAccuracy, mechanicsAndSpelling = scores.mechanicsAndSpelling,
    vocabularyRange = scores.vocabularyRange, coherenceAndCohesion = scores.coherenceAndCohesion,
    taskCompletion = scores.taskCompletion, overall = scores.overall,
    issues = issues.map {
        SavedIssueDto(it.startOffset, it.endOffset, it.severity.name, it.category.name, it.original, it.suggestion,
            it.explanationEn, it.explanationAm, it.ruleId)
    },
    strengths = strengths, linkingWordsFound = linkingWordsFound, limitations = limitations
)

fun SavedWritingReportDto.toDomain(originalText: String) = WritingReport(
    originalText = originalText, correctedText = correctedText, wordCount = wordCount, sentenceCount = sentenceCount,
    paragraphCount = paragraphCount, averageSentenceLength = averageSentenceLength,
    estimatedCefrLevel = com.englishmaster.academy.core.common.CefrLevel.fromCode(estimatedCefrLevel),
    scores = RubricScores(grammarAccuracy, mechanicsAndSpelling, vocabularyRange, coherenceAndCohesion, taskCompletion),
    issues = issues.map {
        WritingIssue(
            it.startOffset, it.endOffset,
            runCatching { IssueSeverity.valueOf(it.severity) }.getOrDefault(IssueSeverity.WARNING),
            runCatching { IssueCategory.valueOf(it.category) }.getOrDefault(IssueCategory.GRAMMAR),
            it.original, it.suggestion, it.explanationEn, it.explanationAm, it.ruleId
        )
    },
    strengths = strengths, linkingWordsFound = linkingWordsFound, limitations = limitations
)

class WritingRepository(
    private val db: AcademyDatabase,
    private val vocabularyRepository: VocabularyRepository,
    private val learnerRepository: LearnerRepository,
    private val clock: ClockProvider
) {
    private val dao get() = db.notebookDao()

    fun observeEntries(profileId: String): Flow<List<WritingEntry>> =
        dao.observeWritingEntries(profileId).map { list -> list.map { it.toDomain() } }
    fun observeEntry(id: Long): Flow<WritingEntry?> = dao.observeWritingEntry(id).map { it?.toDomain() }
    suspend fun getEntry(id: Long): WritingEntry? = dao.getWritingEntry(id)?.toDomain()
    suspend fun getReport(entry: WritingEntry): WritingReport? {
        val entity = dao.getWritingEntry(entry.id) ?: return null
        val dto = SeedCodecs.decode<SavedWritingReportDto?>(entity.feedbackJson, null) ?: return null
        return dto.toDomain(entity.contentText)
    }

    suspend fun analyze(text: String, task: WritingTask?): WritingReport {
        val engine = vocabularyRepository.writingEngine()
        return engine.analyze(
            text = text,
            genre = task?.genre ?: WritingGenre.PARAGRAPH,
            minWords = task?.minWords ?: 30,
            targetWords = task?.targetWords ?: 80,
            prompt = task?.promptEn ?: ""
        )
    }

    suspend fun saveSubmission(
        profileId: String,
        task: WritingTask?,
        title: String,
        genre: WritingGenre,
        promptText: String,
        contentText: String,
        report: WritingReport,
        entryId: Long = 0,
        elapsedSeconds: Int = 180
    ): WritingEntry = db.withTransaction {
        val now = clock.nowMillis()
        val prev = if (entryId > 0) dao.getWritingEntry(entryId) else null
        val entity = WritingEntryEntity(
            id = entryId, profileId = profileId, assignmentId = task?.id,
            title = title.trim().ifBlank { task?.titleEn ?: "Free Writing" }.take(100),
            genre = genre.name, promptText = promptText.ifBlank { task?.promptEn.orEmpty() },
            contentText = contentText, wordCount = report.wordCount,
            feedbackJson = SeedCodecs.encode(report.toSavedDto()), overallScore = report.scores.overall,
            createdAt = prev?.createdAt ?: now, updatedAt = now
        )
        val id = dao.upsertWritingEntry(entity)
        if (report.wordCount >= 10) {
            val xp = if (prev == null) (12 + report.wordCount / 10).coerceAtMost(40) else 5
            learnerRepository.recordActivity(
                profileId, "WRITING", Skill.WRITING, task?.id ?: "entry_$id", entity.title, xp,
                elapsedSeconds.coerceAtLeast(30), report.scores.overall, 100,
                mapOf("words" to report.wordCount.toString(), "errors" to report.errorCount.toString())
            )
            learnerRepository.evaluateAchievements(profileId)
        }
        entity.copy(id = id).toDomain()
    }

    suspend fun deleteEntry(profileId: String, id: Long) = dao.deleteWritingEntry(id, profileId)

    fun WritingEntryEntity.toDomain() = WritingEntry(
        id = id, profileId = profileId, assignmentId = assignmentId, title = title,
        genre = WritingGenre.fromName(genre), promptText = promptText, contentText = contentText,
        wordCount = wordCount, overallScore = overallScore, createdAt = createdAt, updatedAt = updatedAt
    )
}
