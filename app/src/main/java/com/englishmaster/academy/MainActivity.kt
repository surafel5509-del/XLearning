package com.englishmaster.academy

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalView
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import com.englishmaster.academy.core.common.ThemeMode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.ui.entry.*
import com.englishmaster.academy.ui.navigation.AcademyAppShell
import com.englishmaster.academy.ui.theme.AcademyTheme
import com.englishmaster.academy.ui.theme.AcademyUiConfig
import com.englishmaster.academy.ui.util.AcademyViewModelKeys
import com.englishmaster.academy.ui.util.academyFactory

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
class MainActivity : ComponentActivity() {

    private val container: AppContainer
        get() = (application as EnglishMasterApp).container

    private val openDailyPlanSignal = mutableIntStateOf(0)

    override val defaultViewModelCreationExtras: MutableCreationExtras
        get() = MutableCreationExtras(super.defaultViewModelCreationExtras).apply {
            set(AcademyViewModelKeys.CONTAINER, container)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        val entryFactory = academyFactory(container) { c -> AppEntryViewModel(c) }
        val entryVm = viewModels<AppEntryViewModel> { entryFactory }.value

        // Hold the splash only until the fast up-to-date check starts; long first imports show live progress UI.
        splash.setKeepOnScreenCondition {
            val s = entryVm.state.value
            !s.resolved && !s.seed.inProgress
        }

        setContent {
            val entry by entryVm.state.collectAsStateWithLifecycle()
            val prefs = entry.preferences
            val windowSizeClass = calculateWindowSizeClass(this)
            val signal by remember { openDailyPlanSignal }
            val systemDark = isSystemInDarkTheme()
            val effectiveDark = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val view = LocalView.current
            if (!view.isInEditMode) {
                // Run only when effectiveDark changes and only mutate flags that differ: unconditional writes
                // redispatch window insets and can keep Choreographer/Recomposer perpetually non-idle.
                DisposableEffect(effectiveDark, view) {
                    val controller = WindowCompat.getInsetsController(window, view)
                    val lightBars = !effectiveDark
                    if (controller.isAppearanceLightStatusBars != lightBars) {
                        controller.isAppearanceLightStatusBars = lightBars
                    }
                    if (controller.isAppearanceLightNavigationBars != lightBars) {
                        controller.isAppearanceLightNavigationBars = lightBars
                    }
                    onDispose { }
                }
            }

            AcademyTheme(
                themeMode = prefs.themeMode,
                palette = prefs.themePalette,
                dynamicColor = prefs.dynamicColor,
                uiConfig = AcademyUiConfig(
                    uiLanguage = prefs.uiLanguage,
                    learningMode = prefs.learningMode,
                    accent = prefs.accent,
                    textScale = prefs.textScale,
                    reduceMotion = prefs.reduceMotion
                )
            ) {
                when {
                    !entry.resolved || entry.seed.inProgress || entry.seed.error != null -> {
                        SeedLoadingScreen(
                            seed = entry.seed,
                            progressLabel = entry.progressLabel,
                            onRetry = entryVm::startImport
                        )
                    }
                    entry.needsOnboarding -> {
                        OnboardingFlow()
                    }
                    else -> {
                        AcademyAppShell(
                            container = container,
                            entry = entry,
                            windowSizeClass = windowSizeClass,
                            openDailyPlanSignal = signal
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun OnboardingFlow() {
        val onboardingVm: OnboardingViewModel = viewModel(
            factory = remember(container) { academyFactory(container) { c -> OnboardingViewModel(c) } }
        )
        var takingPlacement by rememberSaveable { mutableStateOf(false) }
        val placementVm: PlacementViewModel = viewModel(
            key = "onboarding_placement",
            factory = remember(container) { academyFactory(container) { c -> PlacementViewModel(c) } }
        )
        val onboardingState by onboardingVm.state.collectAsStateWithLifecycle()

        if (takingPlacement) {
            BackHandler { if (!onboardingState.saving) takingPlacement = false }
            PlacementScreen(
                vm = placementVm,
                activeProfileId = null,
                fromSettings = false,
                onFinished = { takingPlacement = false },
                onBack = { takingPlacement = false },
                onboardingApplying = onboardingState.saving,
                onApplyOnboarding = { result ->
                    onboardingVm.finishWithPlacement(result, placementVm.state.value) {
                        takingPlacement = false
                    }
                }
            )
        } else {
            OnboardingScreen(
                vm = onboardingVm,
                onFinished = { /* active profile flow exits onboarding automatically */ },
                onTakePlacement = { takingPlacement = true }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == ACTION_OPEN_DAILY_PLAN) {
            openDailyPlanSignal.intValue += 1
        }
    }

    companion object {
        const val ACTION_OPEN_DAILY_PLAN = "com.englishmaster.academy.action.OPEN_DAILY_PLAN"
    }
}
