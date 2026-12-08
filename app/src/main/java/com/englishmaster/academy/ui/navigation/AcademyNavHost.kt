package com.englishmaster.academy.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.englishmaster.academy.core.common.*
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.domain.engine.search.GlobalSearchResult
import com.englishmaster.academy.domain.engine.search.SearchResultType
import com.englishmaster.academy.domain.model.*
import com.englishmaster.academy.ui.assistant.*
import com.englishmaster.academy.ui.components.AcademyBoldIcons
import com.englishmaster.academy.ui.components.VibrantIconBadge
import com.englishmaster.academy.ui.components.VibrantTone
import com.englishmaster.academy.ui.components.vibrantSpec
import com.englishmaster.academy.ui.curriculum.*
import com.englishmaster.academy.ui.entry.*
import com.englishmaster.academy.ui.games.*
import com.englishmaster.academy.ui.home.*
import com.englishmaster.academy.ui.illustrations.IllustrationUiServices
import com.englishmaster.academy.ui.illustrations.LocalIllustrationServices
import com.englishmaster.academy.ui.lexicon.*
import com.englishmaster.academy.ui.more.*
import com.englishmaster.academy.ui.pictures.*
import com.englishmaster.academy.ui.practice.*
import com.englishmaster.academy.ui.skills.*
import com.englishmaster.academy.ui.study.*
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.ui.util.academyFactory
import kotlinx.coroutines.launch

data class TopDestination(
    val route: String,
    val labelEn: String,
    val labelAm: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
    val tone: VibrantTone = VibrantTone.BLUE
)

val TOP_DESTINATIONS = listOf(
    TopDestination(Routes.HOME, "Home", "መነሻ", AcademyBoldIcons.Home, tone = VibrantTone.BLUE),
    TopDestination(Routes.LEARN, "Learn", "ተማር", AcademyBoldIcons.BookOpen, tone = VibrantTone.GREEN),
    TopDestination(Routes.SKILLS, "Skills", "ክህሎቶች", AcademyBoldIcons.Mic, tone = VibrantTone.TANGERINE),
    TopDestination(Routes.PRACTICE, "Practice", "ልምምድ", AcademyBoldIcons.Target, tone = VibrantTone.CORAL),
    TopDestination(Routes.MORE, "More", "ተጨማሪ", AcademyBoldIcons.Grid, tone = VibrantTone.VIOLET)
)

@Composable
fun AcademyAppShell(
    container: AppContainer,
    entry: AppEntryState,
    windowSizeClass: WindowSizeClass,
    openDailyPlanSignal: Int
) {
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showTopNav = currentRoute in TOP_DESTINATIONS.map { it.route }
    val useRail = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

    LaunchedEffect(openDailyPlanSignal, entry.activeProfile?.id) {
        if (openDailyPlanSignal > 0 && entry.activeProfile != null) {
            nav.navigate(Routes.quiz("daily")) { launchSingleTop = true }
        }
    }

    val navigateTop: (String) -> Unit = { route ->
        val startId = runCatching { nav.graph.findStartDestination().id }.getOrNull()
        nav.navigate(route) {
            if (startId != null) popUpTo(startId) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val open: (String) -> Unit = { r -> nav.navigate(r) { launchSingleTop = true } }
    val back: () -> Unit = {
        if (!nav.popBackStack()) navigateTop(Routes.HOME)
    }

    fun openPlanTask(task: PlanTask) {
        when (task.type) {
            PlanTaskType.LESSON -> if (task.refId.isNotBlank()) open(Routes.lesson(task.refId)) else open(Routes.LEARN)
            PlanTaskType.SRS_REVIEW, PlanTaskType.NEW_WORDS -> open(Routes.flashcards())
            PlanTaskType.GRAMMAR_FIX -> open(Routes.quiz("weakness", task.refId.takeIf { it != "GRAMMAR" }))
            PlanTaskType.READING -> if (task.refId.isNotBlank()) open(Routes.readingPassage(task.refId)) else open(Routes.READING)
            PlanTaskType.LISTENING -> if (task.refId.isNotBlank()) open(Routes.listeningTrack(task.refId)) else open(Routes.LISTENING)
            PlanTaskType.SPEAKING -> if (task.refId.startsWith("spk_") || task.refId.startsWith("speaking")) open(Routes.speakingScenario(task.refId)) else open(Routes.SPEAKING)
            PlanTaskType.WRITING -> open(Routes.writing(task.refId.takeIf { it.startsWith("wt_") || it.startsWith("writing") }))
            PlanTaskType.GAME -> runCatching { GameType.valueOf(task.refId) }.getOrNull()?.let { open(Routes.game(it)) } ?: open(Routes.GAMES)
        }
    }

    fun openBookmark(b: Bookmark) {
        when (b.itemType) {
            BookmarkType.WORD -> b.itemId.toLongOrNull()?.let { open(Routes.word(it)) }
            BookmarkType.GRAMMAR -> open(Routes.grammarTopic(b.itemId))
            BookmarkType.LESSON -> open(Routes.lesson(b.itemId))
            BookmarkType.READING -> open(Routes.readingPassage(b.itemId))
            BookmarkType.LISTENING -> open(Routes.listeningTrack(b.itemId))
            BookmarkType.SPEAKING -> open(Routes.speakingScenario(b.itemId))
            BookmarkType.PHRASE -> scope.launch {
                val kind = container.contentRepository.getPhrase(b.itemId)?.kind ?: PhraseKind.PHRASAL_VERB
                open(Routes.phrases(kind))
            }
            BookmarkType.NOTE -> open(Routes.notebook("notes"))
        }
    }

    fun openSearchResult(r: GlobalSearchResult) {
        when (r.type) {
            SearchResultType.WORD -> r.id.toLongOrNull()?.let { open(Routes.word(it)) }
            SearchResultType.GRAMMAR -> open(Routes.grammarTopic(r.id))
            SearchResultType.LESSON -> open(Routes.lesson(r.id))
            SearchResultType.READING -> open(Routes.readingPassage(r.id))
            SearchResultType.PHRASE -> scope.launch {
                val kind = container.contentRepository.getPhrase(r.id)?.kind ?: PhraseKind.PHRASAL_VERB
                open(Routes.phrases(kind))
            }
            SearchResultType.NOTE -> open(Routes.notebook("notes"))
        }
    }

    fun openTutorRef(ref: TutorRef) {
        when (ref.type) {
            "WORD" -> ref.id.toLongOrNull()?.let { open(Routes.word(it)) }
            "GRAMMAR" -> open(Routes.grammarTopic(ref.id))
            "TRANSLATOR" -> open(Routes.TRANSLATOR)
            "WRITING" -> open(Routes.writing())
            "SRS" -> open(Routes.flashcards())
            "PRACTICE" -> open(Routes.quiz("weakness", ref.id))
            "LESSON" -> open(Routes.lesson(ref.id))
            "PLANNER" -> open(Routes.STATS)
            "SPEAKING" -> open(Routes.SPEAKING)
            "PHRASE" -> open(Routes.phrases(PhraseKind.IDIOM))
            else -> open(Routes.SEARCH)
        }
    }

    val illustrationServices = remember(container) {
        IllustrationUiServices(container.illustrationCatalog, container.illustrationBitmaps)
    }
    LaunchedEffect(container) { container.illustrationCatalog.preload() }

    val navContent: @Composable (Modifier) -> Unit = { mod ->
        CompositionLocalProvider(LocalIllustrationServices provides illustrationServices) {
            AcademyNavGraph(
                nav = nav, container = container, entry = entry, modifier = mod,
                navigateTop = navigateTop, open = open, back = back,
                openPlanTask = ::openPlanTask, openBookmark = ::openBookmark,
                openSearchResult = ::openSearchResult, openTutorRef = ::openTutorRef
            )
        }
    }

    if (useRail) {
        Row(Modifier.fillMaxSize()) {
            if (showTopNav) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        header = {
                            VibrantIconBadge(
                                AcademyBoldIcons.GradCap, VibrantTone.BLUE, size = 46.dp, filled = true,
                                modifier = Modifier.padding(top = 12.dp, bottom = 14.dp)
                            )
                        }
                    ) {
                        TOP_DESTINATIONS.forEach { d ->
                            val selected = currentRoute == d.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTop(d.route) },
                                icon = {
                                    Icon(
                                        if (selected) d.selectedIcon else d.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(25.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        tr(d.labelEn, d.labelAm),
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold
                                    )
                                },
                                colors = academyNavRailColors(d.tone),
                                modifier = Modifier.padding(vertical = 4.dp).testTag("top_nav_${d.route}")
                            )
                        }
                    }
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
            navContent(Modifier.weight(1f))
        }
    } else {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showTopNav) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = 0.dp
                        ) {
                            TOP_DESTINATIONS.forEach { d ->
                                val selected = currentRoute == d.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTop(d.route) },
                                    icon = {
                                        Icon(
                                            if (selected) d.selectedIcon else d.icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(25.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            tr(d.labelEn, d.labelAm),
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    },
                                    colors = academyNavBarColors(d.tone),
                                    modifier = Modifier.testTag("top_nav_${d.route}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            // Each screen owns its own Scaffold; only consume system bottom bar space when top nav is hidden.
            navContent(Modifier.fillMaxSize().padding(bottom = if (showTopNav) innerPadding.calculateBottomPadding() else 0.dp))
        }
    }
}

@Composable
private fun academyNavBarColors(tone: VibrantTone): NavigationBarItemColors {
    val spec = vibrantSpec(tone)
    return NavigationBarItemDefaults.colors(
        selectedIconColor = spec.strongInk,
        selectedTextColor = spec.strongInk,
        indicatorColor = spec.soft,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun academyNavRailColors(tone: VibrantTone): NavigationRailItemColors {
    val spec = vibrantSpec(tone)
    return NavigationRailItemDefaults.colors(
        selectedIconColor = spec.strongInk,
        selectedTextColor = spec.strongInk,
        indicatorColor = spec.soft,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private inline fun <reified VM : androidx.lifecycle.ViewModel> containerVm(
    container: AppContainer,
    key: String? = null,
    noinline create: (AppContainer) -> VM
): VM {
    val factory = remember(container) { academyFactory(container, create) }
    return if (key == null) viewModel(factory = factory) else viewModel(key = key, factory = factory)
}

@Composable
private fun OnResumeRefresh(onResume: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val latest by rememberUpdatedState(onResume)
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) latest() }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
}

@Composable
internal fun AcademyNavGraph(
    nav: NavHostController,
    container: AppContainer,
    entry: AppEntryState,
    modifier: Modifier,
    navigateTop: (String) -> Unit,
    open: (String) -> Unit,
    back: () -> Unit,
    openPlanTask: (PlanTask) -> Unit,
    openBookmark: (Bookmark) -> Unit,
    openSearchResult: (GlobalSearchResult) -> Unit,
    openTutorRef: (TutorRef) -> Unit
) {
    val scope = rememberCoroutineScope()
    val popOrTop: () -> Unit = { if (!nav.popBackStack()) navigateTop(Routes.HOME) }

    NavHost(navController = nav, startDestination = Routes.HOME, modifier = modifier) {
        // ---- Top-level destinations ----
        composable(Routes.HOME) {
            val vm = containerVm(container) { c -> HomeViewModel(c) }
            OnResumeRefresh { vm.refresh() }
            HomeScreen(
                vm = vm,
                onOpenLesson = { open(Routes.lesson(it)) },
                onOpenWord = { open(Routes.word(it)) },
                onOpenFlashcards = { open(Routes.flashcards()) },
                onOpenDaily = { open(Routes.quiz("daily")) },
                onOpenPlanTask = openPlanTask,
                onOpenLevel = { open(Routes.level(it)) },
                onOpenStats = { open(Routes.STATS) },
                onOpenSearch = { open(Routes.SEARCH) },
                onOpenTutor = { open(Routes.TUTOR) },
                onOpenSettings = { open(Routes.PROFILES) },
                onStartFocus = { open(Routes.FOCUS) },
                onOpenWeaknessQuiz = { open(Routes.quiz("weakness")) },
                onOpenReading = { open(Routes.READING) },
                onOpenListening = { open(Routes.LISTENING) },
                onOpenSpeaking = { open(Routes.SPEAKING) },
                onOpenGames = { open(Routes.GAMES) },
                onOpenPictures = { open(Routes.PICTURES) }
            )
        }
        composable(Routes.PICTURES) {
            val vm = containerVm(container) { c -> PictureBrowseViewModel(c) }
            PictureStudioHomeScreen(
                vm = vm,
                onBack = popOrTop,
                onOpenCategory = { open(Routes.pictureCategory(it)) },
                onPlay = { open(Routes.pictureQuiz(it)) }
            )
        }
        composable("pictures/{category}") { e ->
            val category = e.arguments?.getString("category") ?: "animals"
            val vm = containerVm(container) { c -> PictureBrowseViewModel(c) }
            PictureCategoryScreen(
                categoryKey = category,
                vm = vm,
                onBack = popOrTop,
                onPlay = { open(Routes.pictureQuiz(it)) },
                onOpenWord = { open(Routes.word(it)) }
            )
        }
        composable(
            route = "picture_quiz?category={category}",
            arguments = listOf(navArgument("category") { type = NavType.StringType; defaultValue = "mixed" })
        ) { e ->
            val category = e.arguments?.getString("category") ?: "mixed"
            val vm = containerVm(container, key = "picture_quiz_$category") { c -> PictureQuizViewModel(c, category) }
            PictureQuizScreen(
                vm = vm,
                onBack = popOrTop,
                onExploreCategory = { key -> if (key == "mixed") open(Routes.PICTURES) else open(Routes.pictureCategory(key)) }
            )
        }
        composable(Routes.FOCUS) {
            val vm = containerVm(container) { c -> FocusSessionViewModel(c) }
            OnResumeRefresh { vm.refresh() }
            FocusSessionScreen(
                vm = vm,
                onBack = popOrTop,
                onOpenTask = openPlanTask,
                onOpenDaily = { open(Routes.quiz("daily")) },
                onOpenStats = { open(Routes.STATS) }
            )
        }
        composable(Routes.LEARN) {
            val vm = containerVm(container) { c -> LearnHubViewModel(c) }
            LearnHubScreen(
                vm = vm,
                onOpenLevel = { open(Routes.level(it)) },
                onOpenTrack = { open(Routes.track(it)) },
                onOpenGrammar = { open(Routes.GRAMMAR) },
                onOpenPronunciation = { open(Routes.PRONUNCIATION) },
                onOpenExams = { open(Routes.EXAMS) },
                onOpenDictionary = { open(Routes.DICTIONARY) },
                onOpenSearch = { open(Routes.SEARCH) },
                onOpenLesson = { open(Routes.lesson(it)) },
                onOpenPictures = { open(Routes.PICTURES) }
            )
        }
        composable(Routes.SKILLS) {
            val vm = containerVm(container) { c -> SkillsHubViewModel(c) }
            SkillsHubScreen(
                vm = vm,
                onOpenReading = { open(Routes.READING) },
                onOpenListening = { open(Routes.LISTENING) },
                onOpenSpeaking = { open(Routes.SPEAKING) },
                onOpenWriting = { open(Routes.writing()) },
                onOpenPhrases = { open(Routes.phrases(it)) },
                onOpenPronunciation = { open(Routes.PRONUNCIATION) },
                onOpenReadingItem = { open(Routes.readingPassage(it)) },
                onOpenListeningItem = { open(Routes.listeningTrack(it)) },
                onOpenSpeakingItem = { open(Routes.speakingScenario(it)) }
            )
        }
        composable(Routes.PRACTICE) {
            val srsVm = containerVm(container, key = "srs_practice") { c -> SrsHomeViewModel(c) }
            val overviewVm = containerVm(container) { c -> PracticeHubViewModel(c) }
            val overview by overviewVm.state.collectAsStateWithLifecycle()
            OnResumeRefresh { overviewVm.refresh() }
            PracticeHubScreen(
                srsVm = srsVm,
                onDaily = { open(Routes.quiz("daily")) },
                onCustom = { open(Routes.quiz("custom")) },
                onWeakness = { open(Routes.quiz("weakness")) },
                onFlashcards = { open(Routes.flashcards()) },
                onGames = { open(Routes.GAMES) },
                onExams = { open(Routes.EXAMS) },
                onPlacement = { open(Routes.placement(fromSettings = true)) },
                onSearch = { open(Routes.SEARCH) },
                overview = overview,
                onOpenExam = { open(Routes.exam(it)) },
                onPlayGame = { open(Routes.game(it)) },
                onPictures = { open(Routes.PICTURES) }
            )
        }
        composable(Routes.MORE) {
            val srsVm = containerVm(container, key = "srs_more") { c -> SrsHomeViewModel(c) }
            val due by srsVm.state.collectAsStateWithLifecycle()
            MoreScreen(
                profile = entry.activeProfile, dueCount = due.dueCount, onNavigate = open,
                routes = MoreRoutes(
                    flashcards = Routes.flashcards(), decks = Routes.DECKS, notebook = Routes.notebook("mistakes"), writing = Routes.writing(),
                    exams = Routes.EXAMS, customQuiz = Routes.quiz("custom"), dailyQuiz = Routes.quiz("daily"), games = Routes.GAMES,
                    translator = Routes.TRANSLATOR, tutor = Routes.TUTOR, search = Routes.SEARCH,
                    stats = Routes.STATS, achievements = Routes.ACHIEVEMENTS, profiles = Routes.PROFILES,
                    backup = Routes.BACKUP, settings = Routes.SETTINGS, about = Routes.ABOUT, focus = Routes.FOCUS,
                    pictures = Routes.PICTURES
                )
            )
        }

        // ---- Curriculum ----
        composable("level/{code}") { e ->
            val code = e.arguments?.getString("code") ?: "A1"
            val vm = containerVm(container, key = "level_$code") { c -> LevelMapViewModel(c, code) }
            LevelMapScreen(vm, onBack = popOrTop, onOpenLesson = { open(Routes.lesson(it)) }, onOpenExam = { open(Routes.exam(it)) })
        }
        composable("track/{track}") { e ->
            val track = e.arguments?.getString("track") ?: "BUSINESS"
            val vm = containerVm(container, key = "track_$track") { c -> TrackViewModel(c, track) }
            TrackScreen(vm, onBack = popOrTop, onOpenLesson = { open(Routes.lesson(it)) }, onOpenExam = { open(Routes.exam(it)) })
        }
        composable("lesson/{id}") { e ->
            val id = e.arguments?.getString("id").orEmpty()
            val vm = containerVm(container, key = "lesson_$id") { c -> LessonDetailViewModel(c, id) }
            LessonDetailScreen(
                vm = vm, onBack = popOrTop,
                onOpenGrammar = { open(Routes.grammarTopic(it)) },
                onOpenWord = { open(Routes.word(it)) },
                onOpenReading = { open(Routes.readingPassage(it)) },
                onOpenListening = { open(Routes.listeningTrack(it)) },
                onOpenSpeaking = { open(Routes.speakingScenario(it)) },
                onOpenWriting = { open(Routes.writing(it)) }
            )
        }

        // ---- Lexicon ----
        composable(Routes.DICTIONARY) {
            val vm = containerVm(container) { c -> DictionaryViewModel(c) }
            DictionaryScreen(vm, onBack = popOrTop, onOpenWord = { open(Routes.word(it)) })
        }
        composable("word/{id}") { e ->
            val id = e.arguments?.getString("id")?.toLongOrNull() ?: 0L
            val vm = containerVm(container, key = "word_$id") { c -> WordDetailViewModel(c, id) }
            WordDetailScreen(
                vm = vm, onBack = popOrTop,
                onLookupWord = { text ->
                    scope.launch {
                        val found = container.vocabularyRepository.findExactWord(text)
                            ?: container.vocabularyRepository.searchWords(text, limit = 1).firstOrNull()
                        if (found != null) open(Routes.word(found.id)) else vm.notifyUser("'$text' is not a headword in this dictionary.")
                    }
                },
                onOpenDecks = { open(Routes.DECKS) }
            )
        }
        composable(Routes.GRAMMAR) {
            val vm = containerVm(container) { c -> GrammarViewModel(c) }
            GrammarListScreen(vm, onBack = popOrTop, onOpenTopic = { open(Routes.grammarTopic(it)) })
        }
        composable("grammar/{id}") { e ->
            val id = e.arguments?.getString("id").orEmpty()
            val vm = containerVm(container, key = "grammar_$id") { c -> GrammarDetailViewModel(c, id) }
            GrammarDetailScreen(vm, onBack = popOrTop)
        }
        composable(
            route = "phrases?kind={kind}",
            arguments = listOf(navArgument("kind") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) { e ->
            val kind = e.arguments?.getString("kind")
            val vm = containerVm(container, key = "phrases_$kind") { c -> PhrasesViewModel(c, kind) }
            PhrasesScreen(vm, onBack = popOrTop)
        }
        composable(Routes.PRONUNCIATION) {
            val vm = containerVm(container) { c -> PronunciationViewModel(c) }
            PronunciationScreen(vm, onBack = popOrTop)
        }

        // ---- Skills ----
        composable(Routes.READING) {
            val vm = containerVm(container) { c -> ReadingListViewModel(c) }
            ReadingListScreen(vm, onBack = popOrTop, onOpen = { open(Routes.readingPassage(it)) })
        }
        composable("reading/{id}") { e ->
            val id = e.arguments?.getString("id").orEmpty()
            val vm = containerVm(container, key = "reading_$id") { c -> ReadingDetailViewModel(c, id) }
            ReadingDetailScreen(vm, onBack = popOrTop, onOpenWord = { open(Routes.word(it)) })
        }
        composable(Routes.LISTENING) {
            val vm = containerVm(container) { c -> ListeningListViewModel(c) }
            ListeningListScreen(vm, onBack = popOrTop, onOpen = { open(Routes.listeningTrack(it)) })
        }
        composable("listening/{id}") { e ->
            val id = e.arguments?.getString("id").orEmpty()
            val vm = containerVm(container, key = "listening_$id") { c -> ListeningDetailViewModel(c, id) }
            ListeningDetailScreen(vm, onBack = popOrTop)
        }
        composable(Routes.SPEAKING) {
            val vm = containerVm(container) { c -> SpeakingListViewModel(c) }
            SpeakingListScreen(vm, onBack = popOrTop, onOpen = { open(Routes.speakingScenario(it)) })
        }
        composable("speaking/{id}") { e ->
            val id = e.arguments?.getString("id").orEmpty()
            val vm = containerVm(container, key = "speaking_$id") { c -> SpeakingDetailViewModel(c, id) }
            SpeakingDetailScreen(vm, onBack = popOrTop)
        }
        composable(
            route = "writing?taskId={taskId}",
            arguments = listOf(navArgument("taskId") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) { e ->
            val taskId = e.arguments?.getString("taskId")
            val vm = containerVm(container, key = "writing_$taskId") { c -> WritingViewModel(c, taskId) }
            WritingStudioScreen(vm, onBack = popOrTop, onOpenEntry = { open(Routes.writingEntry(it)) })
        }
        composable("writing_entry/{id}") { e ->
            val id = e.arguments?.getString("id")?.toLongOrNull() ?: 0L
            val vm = containerVm(container, key = "wentry_$id") { c -> WritingEntryViewModel(c, id) }
            WritingEntryDetailScreen(vm, onBack = popOrTop)
        }

        // ---- Assistants ----
        composable(Routes.TRANSLATOR) {
            val vm = containerVm(container) { c -> TranslatorViewModel(c) }
            TranslatorScreen(vm, onBack = popOrTop)
        }
        composable(Routes.TUTOR) {
            val vm = containerVm(container) { c -> TutorViewModel(c) }
            TutorScreen(vm, onBack = popOrTop, onOpenRef = openTutorRef)
        }

        // ---- Practice, exams & games ----
        composable(Routes.EXAMS) {
            val vm = containerVm(container) { c -> ExamListViewModel(c) }
            ExamListScreen(vm, onBack = popOrTop, onOpenExam = { open(Routes.exam(it)) }, onPlacement = { open(Routes.placement(fromSettings = true)) })
        }
        composable("exam/{id}") { e ->
            val id = e.arguments?.getString("id").orEmpty()
            val vm = containerVm(container, key = "exam_$id") { c -> ExamRunnerViewModel(c, id) }
            ExamRunnerScreen(vm, onBack = popOrTop)
        }
        composable(
            route = "quiz?mode={mode}&topic={topic}",
            arguments = listOf(
                navArgument("mode") { type = NavType.StringType; defaultValue = "custom" },
                navArgument("topic") { type = NavType.StringType; nullable = true; defaultValue = null }
            )
        ) { e ->
            val mode = e.arguments?.getString("mode") ?: "custom"
            val kind = when (mode) {
                "daily" -> QuizSessionKind.DAILY
                "weakness" -> QuizSessionKind.WEAKNESS
                else -> QuizSessionKind.CUSTOM
            }
            val vm = containerVm(container, key = "quiz_$mode") { c -> PracticeQuizViewModel(c, kind) }
            PracticeQuizScreen(vm, onBack = popOrTop)
        }
        composable(
            route = "placement?fromSettings={fromSettings}",
            arguments = listOf(navArgument("fromSettings") { type = NavType.BoolType; defaultValue = true })
        ) { e ->
            val fromSettings = e.arguments?.getBoolean("fromSettings") ?: true
            val vm = containerVm(container, key = "placement_main") { c -> PlacementViewModel(c) }
            PlacementScreen(
                vm = vm, activeProfileId = entry.activeProfile?.id, fromSettings = fromSettings,
                onFinished = popOrTop, onBack = popOrTop
            )
        }
        composable(Routes.GAMES) {
            val vm = containerVm(container) { c -> GamesHubViewModel(c) }
            GamesHubScreen(
                vm = vm, onBack = popOrTop,
                onPlay = { open(Routes.game(it)) },
                onDaily = { open(Routes.quiz("daily")) },
                onPictures = { open(Routes.PICTURES) }
            )
        }
        composable("game/{type}") { e ->
            val name = e.arguments?.getString("type") ?: GameType.WORD_MATCHING.name
            val type = GameType.fromName(name)
            val vm = containerVm(container, key = "game_$name") { c -> GamePlayViewModel(c, type) }
            GamePlayScreen(vm, onBack = popOrTop)
        }

        // ---- Study, SRS & Notebook ----
        composable(
            route = "flashcards?deckId={deckId}",
            arguments = listOf(navArgument("deckId") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) { e ->
            val deckId = e.arguments?.getString("deckId")
            val homeVm = containerVm(container, key = "srs_home") { c -> SrsHomeViewModel(c) }
            var activeDeck by remember { mutableStateOf(deckId) }
            var sessionMaxNew by remember { mutableStateOf<Int?>(null) }
            if (sessionMaxNew != null || activeDeck != null) {
                val sessionKey = "${activeDeck}_${sessionMaxNew}"
                val sessionVm = containerVm(container, key = "srs_session_$sessionKey") { c -> SrsSessionViewModel(c, activeDeck, sessionMaxNew ?: 8) }
                SrsSessionScreen(sessionVm, onBack = { activeDeck = null; sessionMaxNew = null })
            } else {
                SrsHomeScreen(
                    vm = homeVm, onBack = popOrTop,
                    onStartSession = { dId, maxNew ->
                        if (dId == null) sessionMaxNew = maxNew else { activeDeck = dId; sessionMaxNew = 0 }
                    },
                    onManageDecks = { open(Routes.DECKS) },
                    onOpenNotebook = { open(Routes.notebook("words")) }
                )
            }
        }
        composable(Routes.DECKS) {
            val vm = containerVm(container) { c -> DecksViewModel(c) }
            DecksScreen(vm, onBack = popOrTop, onStudyDeck = { open(Routes.flashcards(it)) })
        }
        composable(
            route = "notebook?tab={tab}",
            arguments = listOf(navArgument("tab") { type = NavType.StringType; defaultValue = "mistakes" })
        ) { e ->
            val tabName = e.arguments?.getString("tab") ?: "mistakes"
            val tabIdx = when (tabName) { "words" -> 1; "notes" -> 2; "bookmarks" -> 3; else -> 0 }
            val vm = containerVm(container) { c -> NotebookViewModel(c) }
            NotebookScreen(
                vm = vm, initialTab = tabIdx, onBack = popOrTop,
                onOpenBookmark = openBookmark,
                onOpenWord = { open(Routes.word(it)) },
                onWeaknessQuiz = { open(Routes.quiz("weakness")) },
                onOpenWriting = { open(Routes.writing()) }
            )
        }
        composable("note/{id}") { e ->
            val noteId = e.arguments?.getString("id")?.toLongOrNull() ?: 0L
            val vm = containerVm(container, key = "notebook_for_note_$noteId") { c -> NotebookViewModel(c) }
            val nb by vm.state.collectAsStateWithLifecycle()
            LaunchedEffect(nb.notes, noteId) {
                nb.notes.firstOrNull { it.id == noteId }?.let { vm.setQuery(it.title) }
            }
            NotebookScreen(
                vm = vm, initialTab = 2, onBack = popOrTop,
                onOpenBookmark = openBookmark,
                onOpenWord = { open(Routes.word(it)) },
                onWeaknessQuiz = { open(Routes.quiz("weakness")) },
                onOpenWriting = { open(Routes.writing()) }
            )
        }
        composable(Routes.SEARCH) {
            val vm = containerVm(container) { c -> GlobalSearchViewModel(c) }
            GlobalSearchScreen(vm, onBack = popOrTop, onOpenResult = openSearchResult)
        }

        // ---- Stats, Achievements, Settings, Profiles, Backup, About ----
        composable(Routes.STATS) {
            val vm = containerVm(container) { c -> StatsViewModel(c) }
            StatsScreen(
                vm = vm, onBack = popOrTop,
                onOpenAchievements = { open(Routes.ACHIEVEMENTS) },
                onPlanTask = openPlanTask,
                onWeaknessQuiz = { open(Routes.quiz("weakness")) },
                onStartFocus = { open(Routes.FOCUS) }
            )
        }
        composable(Routes.ACHIEVEMENTS) {
            val vm = containerVm(container) { c -> StatsViewModel(c) }
            AchievementsScreen(vm, onBack = popOrTop)
        }
        composable(Routes.SETTINGS) {
            val vm = containerVm(container) { c -> SettingsViewModel(c) }
            SettingsScreen(
                vm = vm, onBack = popOrTop,
                onPlacement = { open(Routes.placement(fromSettings = true)) },
                onProfiles = { open(Routes.PROFILES) },
                onBackup = { open(Routes.BACKUP) }
            )
        }
        composable(Routes.PROFILES) {
            val vm = containerVm(container) { c -> ProfilesViewModel(c) }
            ProfilesScreen(vm, onBack = popOrTop, onNoProfiles = popOrTop)
        }
        composable(Routes.BACKUP) {
            val vm = containerVm(container) { c -> BackupViewModel(c) }
            BackupScreen(vm, onBack = popOrTop, onRestored = { })
        }
        composable(Routes.ABOUT) {
            AboutScreen(onBack = popOrTop)
        }
    }
}
