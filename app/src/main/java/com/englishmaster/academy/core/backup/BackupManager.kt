package com.englishmaster.academy.core.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.englishmaster.academy.BuildConfig
import com.englishmaster.academy.core.common.AppResult
import com.englishmaster.academy.core.common.ClockProvider
import com.englishmaster.academy.core.common.DispatcherProvider
import com.englishmaster.academy.core.database.AcademyDatabase
import com.englishmaster.academy.core.database.entity.*
import com.englishmaster.academy.core.datastore.AppPreferences
import com.englishmaster.academy.core.datastore.PreferencesManager
import java.io.File
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class BackupImportMode(val labelEn: String, val descriptionEn: String) {
    MERGE("Merge", "Add or update matching profiles while keeping existing local progress."),
    REPLACE_ALL("Replace all learner data", "Erase current local profiles & progress first, then restore this backup.")
}

@Serializable
data class LearnerBackupPayload(
    val activeProfileId: String? = null,
    val preferences: SerializablePreferences = SerializablePreferences(),
    val profiles: List<ProfileEntity> = emptyList(),
    val lessonProgress: List<LessonProgressEntity> = emptyList(),
    val examAttempts: List<ExamAttemptEntity> = emptyList(),
    val readingProgress: List<ReadingProgressEntity> = emptyList(),
    val listeningProgress: List<ListeningProgressEntity> = emptyList(),
    val speakingProgress: List<SpeakingProgressEntity> = emptyList(),
    val activities: List<ActivityLogEntity> = emptyList(),
    val gameSessions: List<GameSessionEntity> = emptyList(),
    val tutorMessages: List<TutorMessageEntity> = emptyList(),
    val vocabProgress: List<VocabProgressEntity> = emptyList(),
    val flashcardDecks: List<FlashcardDeckEntity> = emptyList(),
    val customFlashcards: List<CustomFlashcardEntity> = emptyList(),
    val mistakes: List<MistakeEntity> = emptyList(),
    val studyPlans: List<StudyPlanEntity> = emptyList(),
    val userAchievements: List<UserAchievementEntity> = emptyList(),
    val writingEntries: List<WritingEntryEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val bookmarks: List<BookmarkEntity> = emptyList()
) {
    val totalRecords: Int get() = profiles.size + lessonProgress.size + examAttempts.size + readingProgress.size +
        listeningProgress.size + speakingProgress.size + activities.size + gameSessions.size + tutorMessages.size +
        vocabProgress.size + flashcardDecks.size + customFlashcards.size + mistakes.size + studyPlans.size +
        userAchievements.size + writingEntries.size + notes.size + bookmarks.size
}

@Serializable
data class SerializablePreferences(
    val themeMode: String = "SYSTEM",
    val themePalette: String = "ROYAL_INDIGO",
    val dynamicColor: Boolean = false,
    val reduceMotion: Boolean = false,
    val uiLanguage: String = "ENGLISH",
    val learningMode: String = "BILINGUAL",
    val accent: String = "US",
    val soundEffectsEnabled: Boolean = true,
    val autoPlayAudio: Boolean = false,
    val textScale: Float = 1.0f,
    val ttsSpeechRate: Float = 1.0f,
    val remindersEnabled: Boolean = false,
    val reminderHour: Int = 19,
    val reminderMinute: Int = 0,
    val studyDaysMask: Int = 0b0111110
)

@Serializable
data class BackupEnvelope(
    val format: String = BackupManager.FORMAT,
    val version: Int = BackupManager.BACKUP_VERSION,
    val exportedAt: Long,
    val appVersionName: String = BuildConfig.VERSION_NAME,
    val payloadSha256: String,
    val payload: LearnerBackupPayload
)

data class BackupSummary(
    val exportedAt: Long,
    val profileCount: Int,
    val totalRecords: Int,
    val profileNames: List<String>
)

data class RestoreOutcome(
    val profileCount: Int,
    val totalRecords: Int,
    val activeProfileId: String?,
    val mode: BackupImportMode
)

/**
 * User-controlled, offline JSON backup/restore of ALL learner-owned tables.
 * Bundled curriculum tables are never overwritten. Payloads carry a canonical SHA-256 checksum so
 * corrupted or truncated files are rejected before any database write occurs.
 */
class BackupManager(
    private val context: Context,
    private val db: AcademyDatabase,
    private val preferences: PreferencesManager,
    private val clock: ClockProvider,
    private val dispatchers: DispatcherProvider
) {
    companion object {
        const val FORMAT = "ENGLISH_MASTER_ACADEMY_BACKUP"
        const val BACKUP_VERSION = 1
        const val MIME_TYPE = "application/json"
        const val MAX_BACKUP_CHARS = 64 * 1024 * 1024
    }

    private val json = Json {
        prettyPrint = false
        encodeDefaults = true
        ignoreUnknownKeys = true
        explicitNulls = false
    }
    private val canonicalJson = Json { encodeDefaults = true; explicitNulls = false; prettyPrint = false }

    suspend fun collectPayload(): LearnerBackupPayload = withContext(dispatchers.io) {
        val prefs = preferences.preferences.first()
        val profiles = db.learnerDao().getProfiles()
        val lDao = db.learnerDao()
        val sDao = db.studyDao()
        val nDao = db.notebookDao()

        val lessonProgress = mutableListOf<LessonProgressEntity>()
        val examAttempts = mutableListOf<ExamAttemptEntity>()
        val readingProgress = mutableListOf<ReadingProgressEntity>()
        val listeningProgress = mutableListOf<ListeningProgressEntity>()
        val speakingProgress = mutableListOf<SpeakingProgressEntity>()
        val activities = mutableListOf<ActivityLogEntity>()
        val gameSessions = mutableListOf<GameSessionEntity>()
        val tutorMessages = mutableListOf<TutorMessageEntity>()
        val vocabProgress = mutableListOf<VocabProgressEntity>()
        val decks = mutableListOf<FlashcardDeckEntity>()
        val cards = mutableListOf<CustomFlashcardEntity>()
        val mistakes = mutableListOf<MistakeEntity>()
        val plans = mutableListOf<StudyPlanEntity>()
        val achievements = mutableListOf<UserAchievementEntity>()
        val writings = mutableListOf<WritingEntryEntity>()
        val notes = mutableListOf<NoteEntity>()
        val bookmarks = mutableListOf<BookmarkEntity>()

        for (p in profiles) {
            val pid = p.id
            lessonProgress += lDao.observeAllLessonProgress(pid).first()
            examAttempts += lDao.observeExamAttempts(pid).first()
            readingProgress += lDao.observeAllReadingProgress(pid).first()
            listeningProgress += lDao.observeAllListeningProgress(pid).first()
            speakingProgress += lDao.observeAllSpeakingProgress(pid).first()
            activities += lDao.getAllActivities(pid)
            gameSessions += lDao.observeGameSessions(pid, 5000).first()
            tutorMessages += lDao.observeTutorMessages(pid, 1000).first()
            vocabProgress += sDao.getAllVocabProgress(pid)
            decks += sDao.observeDecks(pid).first()
            cards += sDao.getAllCustomCards(pid)
            mistakes += sDao.observeMistakes(pid).first()
            plans += sDao.getRecentStudyPlans(pid, 500)
            achievements += sDao.getUserAchievements(pid)
            writings += nDao.getWritingEntries(pid)
            notes += nDao.observeNotes(pid).first()
            bookmarks += nDao.observeBookmarks(pid).first()
        }

        LearnerBackupPayload(
            activeProfileId = prefs.activeProfileId,
            preferences = prefs.toSerializable(),
            profiles = profiles,
            lessonProgress = lessonProgress, examAttempts = examAttempts,
            readingProgress = readingProgress, listeningProgress = listeningProgress, speakingProgress = speakingProgress,
            activities = activities, gameSessions = gameSessions, tutorMessages = tutorMessages,
            vocabProgress = vocabProgress, flashcardDecks = decks, customFlashcards = cards,
            mistakes = mistakes, studyPlans = plans, userAchievements = achievements,
            writingEntries = writings, notes = notes, bookmarks = bookmarks
        )
    }

    fun serializeEnvelope(payload: LearnerBackupPayload): String {
        val canonicalPayload = canonicalJson.encodeToString(LearnerBackupPayload.serializer(), payload)
        val envelope = BackupEnvelope(
            exportedAt = clock.nowMillis(),
            payloadSha256 = sha256(canonicalPayload),
            payload = payload
        )
        return json.encodeToString(BackupEnvelope.serializer(), envelope)
    }

    fun parseAndVerify(raw: String): Pair<BackupEnvelope, BackupSummary> {
        val envelope = json.decodeFromString(BackupEnvelope.serializer(), raw)
        require(envelope.format == FORMAT) { "This file is not an English Master Academy backup." }
        require(envelope.version in 1..BACKUP_VERSION) {
            "Unsupported backup version ${envelope.version}. Please update the app to restore newer backups."
        }
        val canonical = canonicalJson.encodeToString(LearnerBackupPayload.serializer(), envelope.payload)
        require(sha256(canonical).equals(envelope.payloadSha256, ignoreCase = true)) {
            "Backup integrity check failed — the file appears modified or corrupted."
        }
        require(envelope.payload.profiles.size <= 200) { "Backup contains an unreasonable number of profiles." }
        return envelope to BackupSummary(
            exportedAt = envelope.exportedAt,
            profileCount = envelope.payload.profiles.size,
            totalRecords = envelope.payload.totalRecords,
            profileNames = envelope.payload.profiles.map { it.displayName }
        )
    }

    suspend fun exportToUri(uri: Uri): AppResult<BackupSummary> = withContext(dispatchers.io) {
        runCatching {
            val payload = collectPayload()
            val text = serializeEnvelope(payload)
            val resolver = context.contentResolver
            resolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { it.write(text) }
                ?: error("Could not open the selected destination for writing.")
            BackupSummary(clock.nowMillis(), payload.profiles.size, payload.totalRecords, payload.profiles.map { it.displayName })
        }.fold({ AppResult.Success(it) }, { AppResult.Error(it.message ?: "Export failed", it) })
    }

    /** Writes a timestamped JSON file to cache/exports and returns a FileProvider share intent. */
    suspend fun createShareIntent(): AppResult<Intent> = withContext(dispatchers.io) {
        runCatching {
            val payload = collectPayload()
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(3)?.forEach { it.delete() }
            val stamp = LocalDateTime.now(clock.zoneId()).format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"))
            val file = File(dir, "english_master_backup_$stamp.json")
            file.writeText(serializeEnvelope(payload), Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            Intent(Intent.ACTION_SEND).apply {
                type = MIME_TYPE
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "English Master Academy backup ($stamp)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }.fold({ AppResult.Success(it) }, { AppResult.Error(it.message ?: "Share export failed", it) })
    }

    /** Saves an internal rolling safety snapshot (filesDir/backups/) used before REPLACE_ALL restores. */
    suspend fun saveSafetySnapshot(): File? = withContext(dispatchers.io) {
        runCatching {
            val payload = collectPayload()
            if (payload.profiles.isEmpty()) return@runCatching null
            val dir = File(context.filesDir, "backups").apply { mkdirs() }
            dir.listFiles()?.filter { it.name.startsWith("auto_pre_restore_") }
                ?.sortedByDescending { it.lastModified() }?.drop(2)?.forEach { it.delete() }
            val stamp = LocalDateTime.now(clock.zoneId()).format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
            File(dir, "auto_pre_restore_$stamp.json").apply { writeText(serializeEnvelope(payload), Charsets.UTF_8) }
        }.getOrNull()
    }

    suspend fun inspectUri(uri: Uri): AppResult<BackupSummary> = withContext(dispatchers.io) {
        runCatching { parseAndVerify(readBounded(uri)).second }
            .fold({ AppResult.Success(it) }, { AppResult.Error(it.message ?: "Invalid backup file", it) })
    }

    suspend fun importFromUri(uri: Uri, mode: BackupImportMode): AppResult<RestoreOutcome> = withContext(dispatchers.io) {
        try {
            restoreFromText(readBounded(uri), mode)
        } catch (t: Throwable) {
            AppResult.Error(t.message ?: "Restore failed", t)
        }
    }

    /** Streams at most 64 MB of text so inspecting/importing an untrusted file cannot exhaust heap first. */
    private fun readBounded(uri: Uri): String {
        val reader = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
            ?: error("Could not read the selected backup file.")
        return reader.use { r ->
            val sb = StringBuilder()
            val buf = CharArray(16_384)
            var total = 0
            while (true) {
                val n = r.read(buf)
                if (n < 0) break
                total += n
                require(total <= MAX_BACKUP_CHARS) { "Backup file exceeds the 64 MB safety limit." }
                sb.append(buf, 0, n)
            }
            sb.toString()
        }
    }

    suspend fun restoreFromText(raw: String, mode: BackupImportMode): AppResult<RestoreOutcome> {
        return try {
            require(raw.length <= MAX_BACKUP_CHARS) { "Backup file exceeds the 64 MB safety limit." }
            if (mode == BackupImportMode.REPLACE_ALL) saveSafetySnapshot()
            val (envelope, _) = parseAndVerify(raw)
            val p = envelope.payload
            val validProfileIds = p.profiles.map { it.id }.toSet()
            val active = p.activeProfileId?.takeIf { it in validProfileIds } ?: p.profiles.firstOrNull()?.id

            // Each SQLite table has an INDEPENDENT auto-increment sequence (activity #1 and note #1 coexist).
            // Track used/owned/incoming IDs per table so same-profile re-imports stay idempotent and only
            // same-table cross-profile collisions are re-inserted as id = 0 for fresh allocation.
            // Snapshot BEFORE opening the write transaction: collecting Room invalidation Flows inside
            // withTransaction can hop dispatchers outside the transaction context.
            val examAttemptIds = AutoIdSpace()
            val activityIds = AutoIdSpace()
            val gameSessionIds = AutoIdSpace()
            val tutorMessageIds = AutoIdSpace()
            val customCardIds = AutoIdSpace()
            val mistakeIds = AutoIdSpace()
            val writingEntryIds = AutoIdSpace()
            val noteIds = AutoIdSpace()
            if (mode == BackupImportMode.MERGE) {
                val lDao = db.learnerDao()
                val sDao = db.studyDao()
                val nDao = db.notebookDao()
                for (prof in lDao.getProfiles()) {
                    val pid = prof.id
                    lDao.observeExamAttempts(pid).first().forEach { examAttemptIds.register(pid, it.id) }
                    lDao.getAllActivities(pid).forEach { activityIds.register(pid, it.id) }
                    lDao.observeGameSessions(pid, 5000).first().forEach { gameSessionIds.register(pid, it.id) }
                    lDao.observeTutorMessages(pid, 5000).first().forEach { tutorMessageIds.register(pid, it.id) }
                    sDao.getAllCustomCards(pid).forEach { customCardIds.register(pid, it.id) }
                    sDao.observeMistakes(pid).first().forEach { mistakeIds.register(pid, it.id) }
                    nDao.getWritingEntries(pid).forEach { writingEntryIds.register(pid, it.id) }
                    nDao.observeNotes(pid).first().forEach { noteIds.register(pid, it.id) }
                }
            }

            db.withTransaction {
                val lDao = db.learnerDao()
                val sDao = db.studyDao()
                val nDao = db.notebookDao()

                if (mode == BackupImportMode.REPLACE_ALL) {
                    for (existing in lDao.getProfiles()) {
                        wipeProfileRows(existing.id)
                    }
                    lDao.getProfiles().forEach { lDao.deleteProfile(it.id) }
                }
                p.profiles.forEach { lDao.upsertProfile(it) }
                p.lessonProgress.filter { it.profileId in validProfileIds }.forEach { lDao.upsertLessonProgress(it) }
                p.examAttempts.filter { it.profileId in validProfileIds }
                    .forEach { lDao.insertExamAttempt(it.copy(id = examAttemptIds.remap(it.profileId, it.id))) }
                p.readingProgress.filter { it.profileId in validProfileIds }.forEach { lDao.upsertReadingProgress(it) }
                p.listeningProgress.filter { it.profileId in validProfileIds }.forEach { lDao.upsertListeningProgress(it) }
                p.speakingProgress.filter { it.profileId in validProfileIds }.forEach { lDao.upsertSpeakingProgress(it) }
                p.activities.filter { it.profileId in validProfileIds }
                    .forEach { lDao.insertActivity(it.copy(id = activityIds.remap(it.profileId, it.id))) }
                p.gameSessions.filter { it.profileId in validProfileIds }
                    .forEach { lDao.insertGameSession(it.copy(id = gameSessionIds.remap(it.profileId, it.id))) }
                p.tutorMessages.filter { it.profileId in validProfileIds }
                    .forEach { lDao.insertTutorMessage(it.copy(id = tutorMessageIds.remap(it.profileId, it.id))) }
                sDao.upsertVocabProgressBatch(p.vocabProgress.filter { it.profileId in validProfileIds })
                val validDeckIds = p.flashcardDecks.map { it.id }.toSet()
                p.flashcardDecks.filter { it.profileId in validProfileIds }.forEach { sDao.upsertDeck(it) }
                p.customFlashcards.filter { it.profileId in validProfileIds && it.deckId in validDeckIds }
                    .forEach { sDao.upsertCustomCard(it.copy(id = customCardIds.remap(it.profileId, it.id))) }
                p.mistakes.filter { it.profileId in validProfileIds }
                    .forEach { sDao.insertMistake(it.copy(id = mistakeIds.remap(it.profileId, it.id))) }
                p.studyPlans.filter { it.profileId in validProfileIds }.forEach { sDao.upsertStudyPlan(it) }
                sDao.upsertUserAchievements(p.userAchievements.filter { it.profileId in validProfileIds })
                p.writingEntries.filter { it.profileId in validProfileIds }
                    .forEach { nDao.upsertWritingEntry(it.copy(id = writingEntryIds.remap(it.profileId, it.id))) }
                p.notes.filter { it.profileId in validProfileIds }
                    .forEach { nDao.upsertNote(it.copy(id = noteIds.remap(it.profileId, it.id))) }
                p.bookmarks.filter { it.profileId in validProfileIds }.forEach { nDao.upsertBookmark(it) }
            }

            applySerializablePreferences(p.preferences)
            preferences.setActiveProfileId(active)
            AppResult.Success(RestoreOutcome(p.profiles.size, p.totalRecords, active, mode))
        } catch (t: Throwable) {
            AppResult.Error(t.message ?: "Restore failed", t)
        }
    }

    private suspend fun wipeProfileRows(id: String) {
        val lDao = db.learnerDao(); val sDao = db.studyDao(); val nDao = db.notebookDao()
        lDao.deleteLessonProgressFor(id); lDao.deleteExamAttemptsFor(id)
        lDao.deleteReadingProgressFor(id); lDao.deleteListeningProgressFor(id); lDao.deleteSpeakingProgressFor(id)
        lDao.deleteActivitiesFor(id); lDao.deleteGameSessionsFor(id); lDao.deleteTutorMessagesFor(id)
        sDao.deleteVocabProgressFor(id); sDao.deleteCustomCardsFor(id); sDao.deleteDecksFor(id)
        sDao.deleteMistakesFor(id); sDao.deleteStudyPlansFor(id); sDao.deleteUserAchievementsFor(id)
        nDao.deleteWritingEntriesFor(id); nDao.deleteNotesFor(id); nDao.deleteBookmarksFor(id)
    }

    private suspend fun applySerializablePreferences(sp: SerializablePreferences) {
        runCatching { com.englishmaster.academy.core.common.ThemeMode.valueOf(sp.themeMode) }.getOrNull()
            ?.let { preferences.setThemeMode(it) }
        preferences.setThemePalette(com.englishmaster.academy.core.common.AppThemePalette.fromName(sp.themePalette))
        preferences.setDynamicColor(sp.dynamicColor)
        preferences.setReduceMotion(sp.reduceMotion)
        runCatching { com.englishmaster.academy.core.common.UiLanguage.valueOf(sp.uiLanguage) }.getOrNull()
            ?.let { preferences.setUiLanguage(it) }
        runCatching { com.englishmaster.academy.core.common.LearningMode.valueOf(sp.learningMode) }.getOrNull()
            ?.let { preferences.setLearningMode(it) }
        runCatching { com.englishmaster.academy.core.common.Accent.valueOf(sp.accent) }.getOrNull()
            ?.let { preferences.setAccent(it) }
        preferences.setSoundEffectsEnabled(sp.soundEffectsEnabled)
        preferences.setAutoPlayAudio(sp.autoPlayAudio)
        preferences.setTextScale(sp.textScale)
        preferences.setTtsSpeechRate(sp.ttsSpeechRate)
        preferences.setReminder(sp.remindersEnabled, sp.reminderHour, sp.reminderMinute, sp.studyDaysMask)
    }

    private fun AppPreferences.toSerializable() = SerializablePreferences(
        themeMode = themeMode.name, themePalette = themePalette.name, dynamicColor = dynamicColor, reduceMotion = reduceMotion,
        uiLanguage = uiLanguage.name, learningMode = learningMode.name, accent = accent.name,
        soundEffectsEnabled = soundEffectsEnabled, autoPlayAudio = autoPlayAudio, textScale = textScale,
        ttsSpeechRate = ttsSpeechRate, remindersEnabled = remindersEnabled,
        reminderHour = reminderHour, reminderMinute = reminderMinute, studyDaysMask = studyDaysMask
    )

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    /** Auto-increment ID ownership & dedup state for ONE table during a single MERGE restore. */
    private class AutoIdSpace {
        private val used = mutableSetOf<Long>()
        private val owned = mutableSetOf<Pair<String, Long>>()
        private val seenIncoming = mutableSetOf<Pair<String, Long>>()

        fun register(profileId: String, id: Long) {
            if (id > 0L) {
                used.add(id)
                owned.add(profileId to id)
            }
        }

        fun remap(profileId: String, id: Long): Long {
            if (id <= 0L || !seenIncoming.add(profileId to id)) return 0L
            if ((profileId to id) in owned) return id
            return if (used.add(id)) id else 0L
        }
    }
}
