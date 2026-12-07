package com.englishmaster.academy.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import com.englishmaster.academy.core.database.dao.ContentDao
import com.englishmaster.academy.core.database.dao.LearnerDao
import com.englishmaster.academy.core.database.dao.LexiconDao
import com.englishmaster.academy.core.database.dao.NotebookDao
import com.englishmaster.academy.core.database.dao.SkillContentDao
import com.englishmaster.academy.core.database.dao.StudyDao
import com.englishmaster.academy.core.database.entity.AchievementEntity
import com.englishmaster.academy.core.database.entity.ActivityLogEntity
import com.englishmaster.academy.core.database.entity.BookmarkEntity
import com.englishmaster.academy.core.database.entity.CustomFlashcardEntity
import com.englishmaster.academy.core.database.entity.ExamAttemptEntity
import com.englishmaster.academy.core.database.entity.ExamEntity
import com.englishmaster.academy.core.database.entity.FlashcardDeckEntity
import com.englishmaster.academy.core.database.entity.GameSessionEntity
import com.englishmaster.academy.core.database.entity.GrammarFtsEntity
import com.englishmaster.academy.core.database.entity.GrammarTopicEntity
import com.englishmaster.academy.core.database.entity.LessonEntity
import com.englishmaster.academy.core.database.entity.LessonProgressEntity
import com.englishmaster.academy.core.database.entity.LevelEntity
import com.englishmaster.academy.core.database.entity.ListeningProgressEntity
import com.englishmaster.academy.core.database.entity.ListeningTrackEntity
import com.englishmaster.academy.core.database.entity.MistakeEntity
import com.englishmaster.academy.core.database.entity.NoteEntity
import com.englishmaster.academy.core.database.entity.PhraseEntity
import com.englishmaster.academy.core.database.entity.PhraseFtsEntity
import com.englishmaster.academy.core.database.entity.ProfileEntity
import com.englishmaster.academy.core.database.entity.PronunciationEntity
import com.englishmaster.academy.core.database.entity.QuestionEntity
import com.englishmaster.academy.core.database.entity.ReadingFtsEntity
import com.englishmaster.academy.core.database.entity.ReadingPassageEntity
import com.englishmaster.academy.core.database.entity.ReadingProgressEntity
import com.englishmaster.academy.core.database.entity.SeedMetadataEntity
import com.englishmaster.academy.core.database.entity.SpeakingProgressEntity
import com.englishmaster.academy.core.database.entity.SpeakingScenarioEntity
import com.englishmaster.academy.core.database.entity.StudyPlanEntity
import com.englishmaster.academy.core.database.entity.TutorMessageEntity
import com.englishmaster.academy.core.database.entity.UnitEntity
import com.englishmaster.academy.core.database.entity.UserAchievementEntity
import com.englishmaster.academy.core.database.entity.VocabFtsEntity
import com.englishmaster.academy.core.database.entity.VocabProgressEntity
import com.englishmaster.academy.core.database.entity.VocabWordEntity
import com.englishmaster.academy.core.database.entity.WritingEntryEntity

@Database(
    entities = [
        LevelEntity::class,
        UnitEntity::class,
        LessonEntity::class,
        GrammarTopicEntity::class,
        GrammarFtsEntity::class,
        ReadingPassageEntity::class,
        ReadingFtsEntity::class,
        ListeningTrackEntity::class,
        SpeakingScenarioEntity::class,
        PronunciationEntity::class,
        ExamEntity::class,
        AchievementEntity::class,
        SeedMetadataEntity::class,
        VocabWordEntity::class,
        VocabFtsEntity::class,
        PhraseEntity::class,
        PhraseFtsEntity::class,
        QuestionEntity::class,
        ProfileEntity::class,
        LessonProgressEntity::class,
        ExamAttemptEntity::class,
        ReadingProgressEntity::class,
        ListeningProgressEntity::class,
        SpeakingProgressEntity::class,
        ActivityLogEntity::class,
        GameSessionEntity::class,
        TutorMessageEntity::class,
        VocabProgressEntity::class,
        FlashcardDeckEntity::class,
        CustomFlashcardEntity::class,
        MistakeEntity::class,
        StudyPlanEntity::class,
        UserAchievementEntity::class,
        WritingEntryEntity::class,
        NoteEntity::class,
        BookmarkEntity::class
    ],
    version = AcademyDatabase.VERSION,
    exportSchema = true
)
abstract class AcademyDatabase : RoomDatabase() {
    abstract fun contentDao(): ContentDao
    abstract fun lexiconDao(): LexiconDao
    abstract fun skillContentDao(): SkillContentDao
    abstract fun learnerDao(): LearnerDao
    abstract fun studyDao(): StudyDao
    abstract fun notebookDao(): NotebookDao

    companion object {
        const val VERSION = 1
        const val DATABASE_NAME = "english_master_academy.db"

        /**
         * Registered forward migrations. Never use destructive fallback for learner tables:
         * every schema bump must add an explicit Migration(from, to) here and a MigrationTest
         * in androidTest to verify learner progress survives app upgrades.
         */
        val ALL_MIGRATIONS: Array<Migration> = emptyArray()

        @Volatile
        private var instance: AcademyDatabase? = null

        fun getInstance(context: Context): AcademyDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AcademyDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                    .apply {
                        // Pre-release v1 debug builds may have changed entity columns without a version bump.
                        // Reset only debug installs (SeedImporter re-imports automatically); release builds stay strict.
                        if (com.englishmaster.academy.BuildConfig.DEBUG) fallbackToDestructiveMigration()
                    }
                    .build()
                    .also { instance = it }
            }
    }
}
