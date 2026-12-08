package com.englishmaster.academy.ui

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.englishmaster.academy.RobolectricTestSupport
import com.englishmaster.academy.core.common.AppThemePalette
import com.englishmaster.academy.core.common.CefrLevel
import androidx.compose.ui.test.assertHasClickAction
import com.englishmaster.academy.core.common.ThemeMode
import com.englishmaster.academy.domain.engine.path.WordMatchPlanner
import com.englishmaster.academy.ui.components.ColorfulChunkyButton
import com.englishmaster.academy.ui.components.MarkerHeadline
import com.englishmaster.academy.ui.components.OutlineChunkyButton
import com.englishmaster.academy.ui.components.ScoreFeedbackPill
import com.englishmaster.academy.ui.components.StepArrowHeader
import com.englishmaster.academy.ui.components.TonePill
import com.englishmaster.academy.ui.components.VibrantIconBadge
import com.englishmaster.academy.ui.components.VibrantTone
import com.englishmaster.academy.ui.components.WaveformRoundButton
import com.englishmaster.academy.ui.components.WordMatchHighlight
import com.englishmaster.academy.ui.components.vibrantSpecFor
import com.englishmaster.academy.ui.components.AcademyBoldIcons
import com.englishmaster.academy.ui.more.SettingsScreen
import com.englishmaster.academy.ui.more.SettingsViewModel
import com.englishmaster.academy.ui.theme.AcademyBrandColors
import com.englishmaster.academy.ui.theme.AcademyTheme
import com.englishmaster.academy.ui.theme.AcademyUiConfig
import com.englishmaster.academy.ui.theme.academyColorScheme
import com.englishmaster.academy.ui.theme.badgeContentColor
import com.englishmaster.academy.ui.theme.brandColorsFor
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class ThemeDesignSystemTest {

    @get:Rule
    val compose = createComposeRule()

    private fun contrast(a: Color, b: Color): Double {
        val l1 = a.luminance().toDouble()
        val l2 = b.luminance().toDouble()
        val hi = maxOf(l1, l2)
        val lo = minOf(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun assertAa(label: String, fg: Color, bg: Color, min: Double = 4.5) {
        val ratio = contrast(fg, bg)
        assertWithMessage("$label contrast %.2f:1 must be >= %.2f:1".format(ratio, min))
            .that(ratio).isAtLeast(min)
    }

    private fun checkScheme(label: String, c: ColorScheme) {
        assertAa("$label primary/onPrimary", c.onPrimary, c.primary)
        assertAa("$label secondary/onSecondary", c.onSecondary, c.secondary)
        assertAa("$label tertiary/onTertiary", c.onTertiary, c.tertiary)
        assertAa("$label primaryContainer", c.onPrimaryContainer, c.primaryContainer)
        assertAa("$label secondaryContainer", c.onSecondaryContainer, c.secondaryContainer)
        assertAa("$label tertiaryContainer", c.onTertiaryContainer, c.tertiaryContainer)
        assertAa("$label background", c.onBackground, c.background)
        assertAa("$label surface", c.onSurface, c.surface)
        assertAa("$label surfaceVariant", c.onSurfaceVariant, c.surfaceVariant)
        assertAa("$label surfaceContainer muted text", c.onSurfaceVariant, c.surfaceContainer)
        assertAa("$label surfaceContainerHigh muted text", c.onSurfaceVariant, c.surfaceContainerHigh)
        assertAa("$label error/onError", c.onError, c.error)
        assertAa("$label errorContainer", c.onErrorContainer, c.errorContainer)
    }

    private fun checkBrand(label: String, b: AcademyBrandColors) {
        assertAa("$label heroStart text", b.onHero, b.heroStart)
        assertAa("$label heroEnd text", b.onHero, b.heroEnd)
        assertAa("$label heroStart muted", b.onHeroMuted, b.heroStart)
        assertAa("$label heroEnd muted", b.onHeroMuted, b.heroEnd)
        assertAa("$label hero highlight bar", b.heroHighlight, b.heroEnd, min = 3.0)
        assertAa("$label successContainer", b.onSuccessContainer, b.successContainer)
        assertAa("$label warningContainer", b.onWarningContainer, b.warningContainer)
        assertAa("$label infoContainer", b.onInfoContainer, b.infoContainer)
        assertAa("$label success/onSuccess", b.onSuccess, b.success)
        assertAa("$label sunny/onSunny", b.onSunny, b.sunny)
        assertAa("$label sunnyContainer", b.onSunnyContainer, b.sunnyContainer)
        assertAa("$label tangerine/onTangerine", b.onTangerine, b.tangerine)
        assertAa("$label tangerineContainer", b.onTangerineContainer, b.tangerineContainer)
        assertAa("$label danger/onDanger", b.onDanger, b.danger)
        assertAa("$label dangerContainer", b.onDangerContainer, b.dangerContainer)
        assertAa("$label pastelBlue", b.onPastelBlue, b.pastelBlue)
        assertAa("$label pastelMint", b.onPastelMint, b.pastelMint)
        assertAa("$label pastelPeach", b.onPastelPeach, b.pastelPeach)
        assertAa("$label pastelLemon", b.onPastelLemon, b.pastelLemon)
        assertAa("$label pastelLavender", b.onPastelLavender, b.pastelLavender)
        assertAa("$label violet/onViolet", b.onViolet, b.violet)
        assertAa("$label violetContainer", b.onVioletContainer, b.violetContainer)
        assertAa("$label coral/onCoral", b.onCoral, b.coral)
        assertAa("$label coralContainer", b.onCoralContainer, b.coralContainer)
        assertAa("$label sky/onSky", b.onSky, b.sky)
        assertAa("$label vividGreen/onVividGreen", b.onVividGreen, b.vividGreen)
        assertAa("$label wordNeutral", b.wordNeutralInk, b.wordNeutralBg)
        assertAa("$label pageBlue headline", b.inkStrong, b.pageBlue)
        assertAa("$label pageMint headline", b.inkStrong, b.pageMint)
        assertAa("$label pagePeach headline", b.inkStrong, b.pagePeach)
        assertAa("$label pageLavender headline", b.inkStrong, b.pageLavender)
    }

    private fun checkVibrantTone(
        label: String,
        spec: com.englishmaster.academy.ui.components.VibrantToneSpec,
        scheme: ColorScheme,
        brand: AcademyBrandColors,
        dark: Boolean
    ) {
        assertAa("$label onFill/fill", spec.onFill, spec.fill)
        assertAa("$label onSoft/soft", spec.onSoft, spec.soft)
        // Text inks keep >= 5.0:1 on soft wells (margin above AA) and >= 4.5:1 on Material surfaces.
        assertAa("$label strongInk/soft", spec.strongInk, spec.soft, min = 5.0)
        assertAa("$label strongInk/surface", spec.strongInk, scheme.surface)
        assertAa("$label strongInk/surfaceContainerLow", spec.strongInk, scheme.surfaceContainerLow)
        assertAa("$label lightInk/white", spec.lightInk, Color.White)
        assertAa("$label inkStrong/page", brand.inkStrong, spec.page)
        assertAa("$label wordNeutralInk/surface", brand.wordNeutralInk, scheme.surface)
        val stepCircle = if (dark) Color(0xFFF8FAFC) else Color(0xFF111318)
        val stepOnCircle = if (dark) Color(0xFF111318) else Color.White
        assertAa("$label stepArrow circle", stepOnCircle, stepCircle)
    }

    @Test
    fun everyVibrantToneMeetsWcagAaAcrossAllPalettesLightAndDark() {
        AppThemePalette.entries.forEach { palette ->
            for (dark in listOf(false, true)) {
                val mode = if (dark) "DARK" else "LIGHT"
                val brand = brandColorsFor(palette, dark)
                val scheme = academyColorScheme(palette, dark)
                VibrantTone.entries.forEach { tone ->
                    checkVibrantTone(
                        "${palette.name} $mode ${tone.name}",
                        vibrantSpecFor(tone, brand, dark),
                        scheme, brand, dark
                    )
                }
            }
        }
    }

    @Test
    fun vibrantWordMatchMarkerWorksInLightAndDark() {
        val tokens = WordMatchPlanner.tokenize(
            target = "Me gustaría una hamburguesa",
            matchedWords = listOf("me", "una"),
            missedWords = listOf("gustaría")
        )
        // One composition, theme toggled by state: Compose forbids a second setContent() per test.
        val darkState = mutableStateOf(false)
        compose.setContent {
            AcademyTheme(
                themeMode = if (darkState.value) ThemeMode.DARK else ThemeMode.LIGHT,
                palette = if (darkState.value) AppThemePalette.VIOLET_NOVA else AppThemePalette.ROYAL_INDIGO,
                uiConfig = AcademyUiConfig(reduceMotion = true)
            ) {
                androidx.compose.foundation.layout.Column {
                    MarkerHeadline(
                        lead = "Master your", highlight = "speaking", tail = "skills",
                        tone = if (darkState.value) VibrantTone.VIOLET else VibrantTone.BLUE, testTag = "mode_marker"
                    )
                    WordMatchHighlight(tokens = tokens)
                }
            }
        }
        for (dark in listOf(false, true)) {
            compose.runOnIdle { darkState.value = dark }
            compose.awaitMatcher(hasTestTag("mode_marker"), wallTimeoutMs = 8_000L)
            compose.onNodeWithTag("mode_marker").assertIsDisplayed()
            tokens.forEachIndexed { index, token ->
                compose.onNodeWithTag("word_token_${index}_${token.state.name.lowercase()}").assertIsDisplayed()
            }
        }
    }

    @Test
    fun vibrantTactileControlsWorkWithReducedMotion() {
        var primaryClicks = 0
        var outlineClicks = 0
        var waveClicks = 0
        val tokens = WordMatchPlanner.tokenize(
            target = "Me gustaría una hamburguesa",
            matchedWords = listOf("me", "una"),
            missedWords = listOf("gustaría")
        )
        compose.setContent {
            AcademyTheme(themeMode = ThemeMode.LIGHT, uiConfig = AcademyUiConfig(reduceMotion = true)) {
                androidx.compose.foundation.layout.Column {
                    StepArrowHeader(step = 2, testTag = "vibrant_step")
                    MarkerHeadline(
                        lead = "Check your", highlight = "pronunciation", tail = "below",
                        tone = VibrantTone.GREEN, testTag = "vibrant_marker"
                    )
                    WordMatchHighlight(tokens = tokens, activeTone = VibrantTone.BLUE)
                    // Single-token row so the emphasized tag stays unique beside the full row above.
                    WordMatchHighlight(tokens = tokens.take(1), emphasizeIndex = 0)
                    ScoreFeedbackPill(percentLabel = WordMatchPlanner.formatPercent(50), positive = true)
                    TonePill("32.3%", VibrantTone.CORAL, icon = AcademyBoldIcons.Close, testTag = "vibrant_pill")
                    VibrantIconBadge(AcademyBoldIcons.Mic, VibrantTone.TANGERINE, filled = true)
                    ColorfulChunkyButton(
                        text = "Continue", onClick = { primaryClicks++ },
                        tone = VibrantTone.LIME, testTag = "vibrant_primary", minHeight = 44.dp
                    )
                    OutlineChunkyButton(
                        text = "Try again", onClick = { outlineClicks++ },
                        tone = VibrantTone.VIOLET, testTag = "vibrant_outline", minHeight = 44.dp
                    )
                    WaveformRoundButton(
                        onClick = { waveClicks++ }, contentDescription = "Record",
                        tone = VibrantTone.BLUE, size = 52.dp, testTag = "vibrant_wave"
                    )
                }
            }
        }
        compose.awaitMatcher(hasTestTag("vibrant_primary"), wallTimeoutMs = 8_000L)
        compose.onNodeWithTag("vibrant_step").assertIsDisplayed()
        compose.onNodeWithTag("vibrant_marker").assertIsDisplayed()
        tokens.forEachIndexed { index, token ->
            compose.onNodeWithTag("word_token_${index}_${token.state.name.lowercase()}").assertIsDisplayed()
        }
        compose.onNodeWithTag("word_token_0_active").assertIsDisplayed()
        compose.onNodeWithTag("score_feedback_pill").assertIsDisplayed()
        compose.onNodeWithTag("vibrant_primary").assertHasClickAction()
        compose.clickAtBoundsCenter("vibrant_primary")
        compose.clickAtBoundsCenter("vibrant_outline")
        compose.clickAtBoundsCenter("vibrant_wave")
        compose.runOnIdle {
            assertThat(primaryClicks).isEqualTo(1)
            assertThat(outlineClicks).isEqualTo(1)
            assertThat(waveClicks).isEqualTo(1)
        }
    }

    @Test
    fun everyPaletteMeetsWcagAaInLightAndDark() {
        AppThemePalette.entries.forEach { palette ->
            checkScheme("${palette.name} LIGHT", academyColorScheme(palette, dark = false))
            checkScheme("${palette.name} DARK", academyColorScheme(palette, dark = true))
            checkBrand("${palette.name} LIGHT", brandColorsFor(palette, dark = false))
            checkBrand("${palette.name} DARK", brandColorsFor(palette, dark = true))
        }
    }

    @Test
    fun everyCefrBadgeIsReadableOnLightAndDarkSurfaces() {
        val samples = mutableListOf<Triple<String, Color, Color>>()
        compose.setContent {
            for (dark in listOf(false, true)) {
                val scheme = academyColorScheme(AppThemePalette.ROYAL_INDIGO, dark)
                val mode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT
                AcademyTheme(themeMode = mode) {
                    CefrLevel.entries.forEach { level ->
                        samples += Triple("CEFR ${level.shortLabel} dark=$dark", level.badgeContentColor(), scheme.surface)
                    }
                }
            }
        }
        compose.runOnIdle {
            samples.forEach { (label, fg, bg) -> assertAa(label, fg, bg, min = 4.5) }
            assertThat(samples).hasSize(CefrLevel.entries.size * 2)
        }
    }

    @Test
    fun settingsScreenAppliesThemeModesAndNewPalettesLiveAndPersists() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = RobolectricTestSupport.inMemoryDb(app)
        val container = RobolectricTestSupport.container(app, db)
        var observedPrimary: Color? = null
        var observedSurface: Color? = null
        try {
            val initialPrefs = runBlocking { container.preferences.preferences.first() }
            val vm = SettingsViewModel(container)
            compose.setContent {
                val prefs by container.preferences.preferences.collectAsStateWithLifecycle(initialValue = initialPrefs)
                AcademyTheme(
                    themeMode = prefs.themeMode,
                    palette = prefs.themePalette,
                    dynamicColor = false
                ) {
                    observedPrimary = MaterialTheme.colorScheme.primary
                    observedSurface = MaterialTheme.colorScheme.surface
                    SettingsScreen(
                        vm = vm,
                        onBack = {}, onPlacement = {}, onProfiles = {}, onBackup = {}
                    )
                }
            }
            compose.mainClock.autoAdvance = false
            compose.awaitText("Appearance mode", wallTimeoutMs = 10_000L)

            fun clickSetting(tag: String) {
                compose.awaitDisplayedWithScroll("settings_root_list", tag)
                compose.onNodeWithTag(tag).performClick()
            }

            val royalDark = academyColorScheme(AppThemePalette.ROYAL_INDIGO, dark = true)
            clickSetting("theme_mode_DARK")
            compose.awaitCondition("dark theme applied", wallTimeoutMs = 8_000L) {
                observedSurface == royalDark.surface && observedPrimary == royalDark.primary
            }

            val expected = academyColorScheme(AppThemePalette.EMERALD_SCHOLAR, dark = true)
            clickSetting("palette_EMERALD_SCHOLAR")
            compose.awaitCondition(
                "Emerald dark palette applied (was primary=$observedPrimary surface=$observedSurface)",
                wallTimeoutMs = 8_000L
            ) {
                observedPrimary == expected.primary && observedSurface == expected.surface
            }
            for (palette in listOf(AppThemePalette.VIOLET_NOVA, AppThemePalette.CRIMSON_ROSE)) {
                val target = academyColorScheme(palette, dark = true)
                clickSetting("palette_${palette.name}")
                compose.awaitCondition(
                    "${palette.name} dark palette applied (was primary=$observedPrimary)",
                    wallTimeoutMs = 8_000L
                ) { observedPrimary == target.primary && observedSurface == target.surface }
            }

            val crimsonLight = academyColorScheme(AppThemePalette.CRIMSON_ROSE, dark = false)
            clickSetting("theme_mode_LIGHT")
            compose.awaitCondition(
                "Crimson Rose light mode applied (was primary=$observedPrimary surface=$observedSurface)",
                wallTimeoutMs = 8_000L
            ) { observedPrimary == crimsonLight.primary && observedSurface == crimsonLight.surface }

            clickSetting("reduce_motion_switch")
            compose.awaitCondition("reduce motion persisted", wallTimeoutMs = 8_000L) {
                runBlocking { container.preferences.preferences.first().reduceMotion }
            }

            val saved = runBlocking { container.preferences.preferences.first() }
            assertThat(saved.themeMode).isEqualTo(ThemeMode.LIGHT)
            assertThat(saved.themePalette).isEqualTo(AppThemePalette.CRIMSON_ROSE)
            assertThat(saved.reduceMotion).isTrue()
        } finally {
            container.shutdown()
            db.close()
        }
    }
}
