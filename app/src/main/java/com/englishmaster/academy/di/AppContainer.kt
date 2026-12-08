package com.englishmaster.academy.di

import android.content.Context
import com.englishmaster.academy.core.audio.AcademySpeaker
import com.englishmaster.academy.core.audio.AudioPlaybackController
import com.englishmaster.academy.core.audio.SpeechPracticeManager
import com.englishmaster.academy.core.audio.TtsManager
import com.englishmaster.academy.core.backup.BackupManager
import com.englishmaster.academy.core.common.Accent
import com.englishmaster.academy.core.common.ClockProvider
import com.englishmaster.academy.core.common.DefaultDispatcherProvider
import com.englishmaster.academy.core.common.DispatcherProvider
import com.englishmaster.academy.core.common.SystemClockProvider
import com.englishmaster.academy.core.database.AcademyDatabase
import com.englishmaster.academy.core.datastore.PreferencesManager
import com.englishmaster.academy.core.illustrations.IllustrationBitmapCache
import com.englishmaster.academy.data.illustrations.IllustrationCatalog
import com.englishmaster.academy.data.repository.*
import com.englishmaster.academy.data.seed.SeedImporter
import com.englishmaster.academy.domain.engine.tutor.MasterTutorEngine
import kotlinx.coroutines.CoroutineScope

/** Manual dependency graph — no reflection/DI framework, fully constructible in JVM & Robolectric tests. */
class AppContainer(
    appContext: Context,
    val clock: ClockProvider = SystemClockProvider(),
    val dispatchers: DispatcherProvider = DefaultDispatcherProvider,
    database: AcademyDatabase? = null
) {
    private val context: Context = appContext.applicationContext
    val appContext: Context get() = context

    val db: AcademyDatabase = database ?: AcademyDatabase.getInstance(context)
    val preferences: PreferencesManager = PreferencesManager(context)

    val contentRepository = ContentRepository(db)
    val vocabularyRepository = VocabularyRepository(context, db)
    val learnerRepository = LearnerRepository(db, preferences, clock)
    val studyRepository = StudyRepository(db, clock)
    val writingRepository = WritingRepository(db, vocabularyRepository, learnerRepository, clock)
    val searchRepository = SearchRepository(db, vocabularyRepository, studyRepository)
    val assessmentRepository = AssessmentRepository(contentRepository, studyRepository, clock)
    val analyticsRepository = AnalyticsRepository(
        db, contentRepository, learnerRepository, vocabularyRepository, studyRepository, clock
    )
    val gameRepository = GameRepository(contentRepository, vocabularyRepository, assessmentRepository, clock)

    val seedImporter = SeedImporter(context, db, preferences, clock, dispatchers)
    val backupManager = BackupManager(context, db, preferences, clock, dispatchers)

    private val ttsDelegate = lazy { TtsManager(context) }
    val ttsManager: TtsManager by ttsDelegate
    private val speechDelegate = lazy { SpeechPracticeManager(context) }
    val speechPracticeManager: SpeechPracticeManager by speechDelegate

    val illustrationCatalog = IllustrationCatalog(context, dispatchers)
    val illustrationBitmaps = IllustrationBitmapCache(context, dispatchers)

    fun createAudioController(scope: CoroutineScope): AudioPlaybackController =
        AudioPlaybackController(context, scope, dispatchers)

    fun createSpeaker(
        scope: CoroutineScope,
        accentProvider: () -> Accent = { Accent.US },
        rateProvider: () -> Float = { 1.0f }
    ): AcademySpeaker = AcademySpeaker(
        player = createAudioController(scope),
        tts = ttsManager,
        accentProvider = accentProvider,
        rateProvider = rateProvider
    )

    suspend fun createTutorEngine(): MasterTutorEngine = MasterTutorEngine(
        knowledgeBase = vocabularyRepository,
        writingEngine = vocabularyRepository.writingEngine(),
        translator = vocabularyRepository.translator()
    )

    fun shutdown() {
        illustrationCatalog.close()
        illustrationBitmaps.clear()
        if (ttsDelegate.isInitialized()) runCatching { ttsDelegate.value.shutdown() }
    }
}
