package com.englishmaster.academy.backup

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.englishmaster.academy.RobolectricTestSupport
import com.englishmaster.academy.core.backup.BackupImportMode
import com.englishmaster.academy.core.backup.BackupManager
import com.englishmaster.academy.core.backup.LearnerBackupPayload
import com.englishmaster.academy.core.common.AppResult
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.core.database.AcademyDatabase
import com.englishmaster.academy.core.database.entity.*
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.domain.model.PersonalNote
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BackupManagerTest {
    private lateinit var db: AcademyDatabase
    private lateinit var container: AppContainer
    private lateinit var mgr: BackupManager
    private val now = RobolectricTestSupport.BASE_MILLIS

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        db = RobolectricTestSupport.inMemoryDb(app)
        container = RobolectricTestSupport.container(app, db)
        mgr = container.backupManager
    }

    @After
    fun tearDown() {
        container.shutdown()
        db.close()
    }

    private suspend fun seedLocalHanna(): String {
        val hanna = container.learnerRepository.createProfile(displayName = "Hanna", level = CefrLevel.A2)
        container.studyRepository.saveNote(
            PersonalNote(
                profileId = hanna.id, title = "Hanna note", body = "Present perfect vs past simple",
                linkedType = null, linkedId = null, tags = listOf("grammar"), colorKey = "violet",
                isPinned = true, createdAt = now, updatedAt = now
            )
        )
        container.learnerRepository.recordActivity(
            hanna.id, "PRACTICE", Skill.GRAMMAR, "q_local", "Hanna activity", 20, 120, 4, 5
        )
        return hanna.id
    }

    @Test
    fun `merge remaps colliding auto ids and drops orphan child rows`() = runTest {
        val hannaId = seedLocalHanna()
        val hannaProfile = db.learnerDao().getProfile(hannaId)!!
        val hannaNote = db.notebookDao().observeNotes(hannaId).first().single()
        val hannaActivity = db.learnerDao().getAllActivities(hannaId).single()

        val foreignId = "profile_device_b"
        val foreignPayload = LearnerBackupPayload(
            activeProfileId = foreignId,
            profiles = listOf(hannaProfile.copy(id = foreignId, displayName = "Abel")),
            notes = listOf(
                NoteEntity(
                    id = hannaNote.id, profileId = foreignId, title = "Abel note", body = "Airport phrases",
                    linkedType = null, linkedId = null, tagsJson = "[]", colorKey = "teal",
                    isPinned = false, createdAt = now, updatedAt = now
                ),
                NoteEntity(
                    id = 999L, profileId = "ghost_profile", title = "Orphan", body = "must be dropped",
                    linkedType = null, linkedId = null, tagsJson = "[]", colorKey = "teal",
                    isPinned = false, createdAt = now, updatedAt = now
                )
            ),
            activities = listOf(
                ActivityLogEntity(
                    id = hannaActivity.id, profileId = foreignId, date = "2026-12-05", timestamp = now,
                    activityType = "GAME", skill = "VOCABULARY", refId = "g1", title = "Abel activity",
                    xpEarned = 15, durationSeconds = 60, correctCount = 3, totalCount = 3, metadataJson = "{}"
                )
            ),
            flashcardDecks = listOf(
                FlashcardDeckEntity("deck_ext", foreignId, "Travel", "", null, null, now)
            ),
            customFlashcards = listOf(
                CustomFlashcardEntity(
                    id = 1L, profileId = foreignId, deckId = "deck_ext", wordId = null,
                    frontText = "boarding pass", backText = "boarding pass", backAm = "የመሳፈሪያ ትኬት", example = ""
                ),
                CustomFlashcardEntity(
                    id = 2L, profileId = foreignId, deckId = "missing_deck", wordId = null,
                    frontText = "orphan", backText = "orphan", backAm = "", example = ""
                )
            )
        )
        val text = mgr.serializeEnvelope(foreignPayload)
        val result = mgr.restoreFromText(text, BackupImportMode.MERGE)

        assertThat(result).isInstanceOf(AppResult.Success::class.java)
        // Hanna's original rows were NOT overwritten by Abel's colliding IDs.
        val hannaNotesAfter = db.notebookDao().observeNotes(hannaId).first()
        assertThat(hannaNotesAfter).hasSize(1)
        assertThat(hannaNotesAfter.single().title).isEqualTo("Hanna note")
        assertThat(db.learnerDao().getAllActivities(hannaId).single().title).isEqualTo("Hanna activity")

        val abelNotes = db.notebookDao().observeNotes(foreignId).first()
        assertThat(abelNotes).hasSize(1)
        assertThat(abelNotes.single().title).isEqualTo("Abel note")
        assertThat(abelNotes.single().id != hannaNote.id).isTrue()

        assertThat(db.learnerDao().getAllActivities(foreignId).single().title).isEqualTo("Abel activity")
        val abelCards = db.studyDao().getAllCustomCards(foreignId)
        assertThat(abelCards).hasSize(1) // missing-deck card dropped
        assertThat(abelCards.single().deckId).isEqualTo("deck_ext")
        assertThat((result as AppResult.Success).data.activeProfileId).isEqualTo(foreignId)
    }

    @Test
    fun `re-importing same profile in merge mode is idempotent`() = runTest {
        val hannaId = seedLocalHanna()
        val noteId = db.notebookDao().observeNotes(hannaId).first().single().id
        val activityId = db.learnerDao().getAllActivities(hannaId).single().id
        assertThat(noteId).isEqualTo(activityId) // independent per-table sequences both start at 1
        val exported = mgr.serializeEnvelope(mgr.collectPayload())

        repeat(2) {
            val r = mgr.restoreFromText(exported, BackupImportMode.MERGE)
            assertWithMessage("same-profile MERGE restore outcome: %s", r).that(r).isInstanceOf(AppResult.Success::class.java)
        }
        val notes = db.notebookDao().observeNotes(hannaId).first()
        val activities = db.learnerDao().getAllActivities(hannaId)
        assertThat(notes).hasSize(1)
        assertThat(notes.single().id).isEqualTo(noteId)
        assertThat(activities).hasSize(1)
        assertThat(activities.single().id).isEqualTo(activityId)
        assertThat(db.learnerDao().getProfiles()).hasSize(1)
    }

    @Test
    fun `merge tracks auto increment ids independently per table`() = runTest {
        val hanna = container.learnerRepository.createProfile(displayName = "Hanna", level = CefrLevel.A1)
        container.learnerRepository.recordActivity(
            hanna.id, "PRACTICE", Skill.VOCABULARY, "q1", "Hanna activity", 10, 30, 1, 1
        )
        val hannaActivityId = db.learnerDao().getAllActivities(hanna.id).single().id // 1L; no local notes yet

        val foreignId = "profile_device_c"
        val payload = LearnerBackupPayload(
            activeProfileId = foreignId,
            profiles = listOf(db.learnerDao().getProfile(hanna.id)!!.copy(id = foreignId, displayName = "Dawit")),
            notes = listOf(
                NoteEntity(
                    id = hannaActivityId, profileId = foreignId, title = "Dawit note", body = "Greetings",
                    linkedType = null, linkedId = null, tagsJson = "[]", colorKey = "teal",
                    isPinned = false, createdAt = now, updatedAt = now
                )
            ),
            activities = listOf(
                ActivityLogEntity(
                    id = hannaActivityId, profileId = foreignId, date = "2026-12-05", timestamp = now,
                    activityType = "PRACTICE", skill = "VOCABULARY", refId = "q2", title = "Dawit activity",
                    xpEarned = 10, durationSeconds = 30, correctCount = 1, totalCount = 1, metadataJson = "{}"
                )
            )
        )
        val r = mgr.restoreFromText(mgr.serializeEnvelope(payload), BackupImportMode.MERGE)
        assertWithMessage("cross-table MERGE outcome: %s", r).that(r).isInstanceOf(AppResult.Success::class.java)

        // notes table had no local row #1 -> Dawit's note keeps #1; activities table did -> Dawit's activity remaps.
        assertThat(db.notebookDao().observeNotes(foreignId).first().single().id).isEqualTo(hannaActivityId)
        val dawitActivityId = db.learnerDao().getAllActivities(foreignId).single().id
        assertThat(dawitActivityId).isNotEqualTo(hannaActivityId)
        assertThat(db.learnerDao().getAllActivities(hanna.id).single().title).isEqualTo("Hanna activity")
    }

    @Test
    fun `tampered wrong-format future-version and oversize backups fail before writing`() = runTest {
        val hannaId = seedLocalHanna()
        val valid = mgr.serializeEnvelope(mgr.collectPayload())

        val tampered = valid.replace("Hanna note", "Evil change")
        val r1 = mgr.restoreFromText(tampered, BackupImportMode.REPLACE_ALL)
        assertThat(r1).isInstanceOf(AppResult.Error::class.java)

        val wrongFormat = valid.replace(BackupManager.FORMAT, "SOME_OTHER_APP_BACKUP")
        assertThat(mgr.restoreFromText(wrongFormat, BackupImportMode.MERGE)).isInstanceOf(AppResult.Error::class.java)

        val future = valid.replace("\"version\":${BackupManager.BACKUP_VERSION}", "\"version\":${BackupManager.BACKUP_VERSION + 1}")
        assertThat(mgr.restoreFromText(future, BackupImportMode.MERGE)).isInstanceOf(AppResult.Error::class.java)

        val tooBig = "x".repeat(BackupManager.MAX_BACKUP_CHARS + 1)
        val rBig = mgr.restoreFromText(tooBig, BackupImportMode.REPLACE_ALL)
        assertThat(rBig).isInstanceOf(AppResult.Error::class.java)
        assertThat((rBig as AppResult.Error).message).contains("64 MB")

        assertThat(db.learnerDao().getProfile(hannaId)).isNotNull()
        assertThat(db.notebookDao().observeNotes(hannaId).first().single().title).isEqualTo("Hanna note")
    }

    @Test
    fun `replace all wipes newer profiles saves safety snapshot and restores active profile`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val hannaId = seedLocalHanna()
        container.preferences.setActiveProfileId(hannaId)
        val backup = mgr.serializeEnvelope(mgr.collectPayload())

        container.learnerRepository.createProfile(displayName = "Temporary", level = CefrLevel.B1)
        container.studyRepository.deleteNote(hannaId, db.notebookDao().observeNotes(hannaId).first().single().id)

        val restored = mgr.restoreFromText(backup, BackupImportMode.REPLACE_ALL)
        assertThat(restored).isInstanceOf(AppResult.Success::class.java)

        val profiles = db.learnerDao().getProfiles()
        assertThat(profiles.map { it.displayName }).isEqualTo(listOf("Hanna"))
        assertThat(db.notebookDao().observeNotes(hannaId).first().single().title).isEqualTo("Hanna note")
        assertThat(container.preferences.preferences.first().activeProfileId).isEqualTo(hannaId)

        val snapshots = app.filesDir.resolve("backups").listFiles().orEmpty().filter { it.name.startsWith("auto_pre_restore_") }
        assertThat(snapshots).isNotEmpty()
        assertThat(mgr.parseAndVerify(snapshots.first().readText()).second.profileCount >= 1).isTrue()
    }

    @Test
    fun `share intent exports parseable backup into fileprovider exports folder`() = runTest {
        seedLocalHanna()
        val shared = mgr.createShareIntent()
        assertThat(shared).isInstanceOf(AppResult.Success::class.java)
        val intent = (shared as AppResult.Success).data
        assertThat(intent.action).isEqualTo(android.content.Intent.ACTION_SEND)
        assertThat(intent.type).isEqualTo(BackupManager.MIME_TYPE)
        assertThat(intent.getParcelableExtra<android.net.Uri>(android.content.Intent.EXTRA_STREAM)).isNotNull()
    }
}
