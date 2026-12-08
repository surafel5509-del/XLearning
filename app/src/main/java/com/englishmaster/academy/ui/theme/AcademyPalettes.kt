package com.englishmaster.academy.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.englishmaster.academy.core.common.AppThemePalette

/**
 * Brand-level tokens outside Material's tonal roles: hero gradients, XP/star highlights, fresh-green success,
 * warm yellow-orange reward/action accents, red error/try-again, and soft pastel study surfaces.
 * Every foreground/container pair is checked at >= 4.5:1 in `ThemeDesignSystemTest` across all palettes.
 */
@Immutable
data class AcademyBrandColors(
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
    val onHeroMuted: Color,
    val heroHighlight: Color,
    val success: Color,
    val onSuccess: Color = Color.White,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color = Color(0xFFFEF3C7),
    val onWarningContainer: Color = Color(0xFF78350F),
    val info: Color = Color(0xFF0369A1),
    val infoContainer: Color = Color(0xFFE0F2FE),
    val onInfoContainer: Color = Color(0xFF0C4A6E),
    /** Warm yellow primary-reward fill (stars, streak, XP) — pair with [onSunny] dark ink, never white. */
    val sunny: Color = Color(0xFFFBBF24),
    val onSunny: Color = Color(0xFF451A03),
    val sunnyContainer: Color = Color(0xFFFEF3C7),
    val onSunnyContainer: Color = Color(0xFF451A03),
    /** Warm orange action fill (speak, play, Continue accent) — >= 4.5:1 against [onTangerine]. */
    val tangerine: Color = Color(0xFFC2410C),
    val onTangerine: Color = Color.White,
    val tangerineContainer: Color = Color(0xFFFFEDD5),
    val onTangerineContainer: Color = Color(0xFF7C2D12),
    val danger: Color = Color(0xFFDC2626),
    val onDanger: Color = Color.White,
    val dangerContainer: Color = Color(0xFFFEE2E2),
    val onDangerContainer: Color = Color(0xFF7F1D1D),
    val pastelBlue: Color = Color(0xFFE8F1FF),
    val onPastelBlue: Color = Color(0xFF1E3A8A),
    val pastelMint: Color = Color(0xFFE6FAF0),
    val onPastelMint: Color = Color(0xFF14532D),
    val pastelPeach: Color = Color(0xFFFFF1E6),
    val onPastelPeach: Color = Color(0xFF7C2D12),
    val pastelLemon: Color = Color(0xFFFEF9C3),
    val onPastelLemon: Color = Color(0xFF713F12),
    val pastelLavender: Color = Color(0xFFF1ECFF),
    val onPastelLavender: Color = Color(0xFF4C1D95),
    /** v1.4 vibrant marker/button/word-feedback tokens — every fill/ink & soft/ink pair is >= 4.5:1 light & dark. */
    val violet: Color = Color(0xFF6D28D9),
    val onViolet: Color = Color.White,
    val violetContainer: Color = Color(0xFFEDE9FE),
    val onVioletContainer: Color = Color(0xFF4C1D95),
    val coral: Color = Color(0xFFE11D48),
    val onCoral: Color = Color.White,
    val coralContainer: Color = Color(0xFFFFE4E6),
    val onCoralContainer: Color = Color(0xFF9F1239),
    val sky: Color = Color(0xFF0369A1),
    val onSky: Color = Color.White,
    val vividGreen: Color = Color(0xFF22C55E),
    val onVividGreen: Color = Color(0xFF052E16),
    val inkStrong: Color = Color(0xFF0B1528),
    val pageBlue: Color = Color(0xFFEAF3FF),
    val pageMint: Color = Color(0xFFEDFBF1),
    val pagePeach: Color = Color(0xFFFFF4E8),
    val pageLavender: Color = Color(0xFFF4F0FF),
    val wordNeutralBg: Color = Color(0xFFF1F5F9),
    val wordNeutralInk: Color = Color(0xFF475569)
)

val LocalAcademyBrand = staticCompositionLocalOf { defaultBrandColors(dark = false) }

val academyBrand: AcademyBrandColors @Composable get() = LocalAcademyBrand.current

internal fun defaultBrandColors(dark: Boolean): AcademyBrandColors = AcademyBrandColors(
    heroStart = if (dark) Color(0xFF1E3A8A) else Color(0xFF1E40AF),
    heroEnd = Color(0xFF1D4ED8),
    onHero = Color.White,
    onHeroMuted = Color(0xFFE0ECFF),
    heroHighlight = Color(0xFFFDE047),
    success = if (dark) Color(0xFF4ADE80) else Color(0xFF15803D),
    onSuccess = if (dark) Color(0xFF052E16) else Color.White,
    successContainer = if (dark) Color(0xFF14532D) else Color(0xFFDCFCE7),
    onSuccessContainer = if (dark) Color(0xFFDCFCE7) else Color(0xFF14532D),
    warning = if (dark) Color(0xFFFBBF24) else Color(0xFFB45309),
    warningContainer = if (dark) Color(0xFF451A03) else Color(0xFFFEF3C7),
    onWarningContainer = if (dark) Color(0xFFFEF3C7) else Color(0xFF451A03),
    info = if (dark) Color(0xFF7DD3FC) else Color(0xFF0369A1),
    infoContainer = if (dark) Color(0xFF0C4A6E) else Color(0xFFE0F2FE),
    onInfoContainer = if (dark) Color(0xFFE0F2FE) else Color(0xFF0C4A6E),
    sunny = if (dark) Color(0xFFFCD34D) else Color(0xFFFBBF24),
    onSunny = Color(0xFF451A03),
    sunnyContainer = if (dark) Color(0xFF451A03) else Color(0xFFFEF3C7),
    onSunnyContainer = if (dark) Color(0xFFFEF3C7) else Color(0xFF451A03),
    tangerine = if (dark) Color(0xFFFB923C) else Color(0xFFC2410C),
    onTangerine = if (dark) Color(0xFF431407) else Color.White,
    tangerineContainer = if (dark) Color(0xFF7C2D12) else Color(0xFFFFEDD5),
    onTangerineContainer = if (dark) Color(0xFFFFEDD5) else Color(0xFF7C2D12),
    danger = if (dark) Color(0xFFF87171) else Color(0xFFDC2626),
    onDanger = if (dark) Color(0xFF450A0A) else Color.White,
    dangerContainer = if (dark) Color(0xFF7F1D1D) else Color(0xFFFEE2E2),
    onDangerContainer = if (dark) Color(0xFFFEE2E2) else Color(0xFF7F1D1D),
    pastelBlue = if (dark) Color(0xFF1A2B4C) else Color(0xFFE8F1FF),
    onPastelBlue = if (dark) Color(0xFFBFDBFE) else Color(0xFF1E3A8A),
    pastelMint = if (dark) Color(0xFF153527) else Color(0xFFE6FAF0),
    onPastelMint = if (dark) Color(0xFFBBF7D0) else Color(0xFF14532D),
    pastelPeach = if (dark) Color(0xFF3A2418) else Color(0xFFFFF1E6),
    onPastelPeach = if (dark) Color(0xFFFED7AA) else Color(0xFF7C2D12),
    pastelLemon = if (dark) Color(0xFF383014) else Color(0xFFFEF9C3),
    onPastelLemon = if (dark) Color(0xFFFEF08A) else Color(0xFF713F12),
    pastelLavender = if (dark) Color(0xFF2B2248) else Color(0xFFF1ECFF),
    onPastelLavender = if (dark) Color(0xFFDDD6FE) else Color(0xFF4C1D95),
    violet = if (dark) Color(0xFFC4B5FD) else Color(0xFF6D28D9),
    onViolet = if (dark) Color(0xFF2E1065) else Color.White,
    violetContainer = if (dark) Color(0xFF2E1065) else Color(0xFFEDE9FE),
    onVioletContainer = if (dark) Color(0xFFDDD6FE) else Color(0xFF4C1D95),
    coral = if (dark) Color(0xFFFDA4AF) else Color(0xFFE11D48),
    onCoral = if (dark) Color(0xFF4C0519) else Color.White,
    coralContainer = if (dark) Color(0xFF4C0519) else Color(0xFFFFE4E6),
    onCoralContainer = if (dark) Color(0xFFFECDD3) else Color(0xFF9F1239),
    sky = if (dark) Color(0xFF7DD3FC) else Color(0xFF0369A1),
    onSky = if (dark) Color(0xFF082F49) else Color.White,
    vividGreen = if (dark) Color(0xFF4ADE80) else Color(0xFF22C55E),
    onVividGreen = Color(0xFF052E16),
    inkStrong = if (dark) Color(0xFFF8FAFC) else Color(0xFF0B1528),
    pageBlue = if (dark) Color(0xFF0E1B33) else Color(0xFFEAF3FF),
    pageMint = if (dark) Color(0xFF0D2419) else Color(0xFFEDFBF1),
    pagePeach = if (dark) Color(0xFF2A1C10) else Color(0xFFFFF4E8),
    pageLavender = if (dark) Color(0xFF1C1633) else Color(0xFFF4F0FF),
    wordNeutralBg = if (dark) Color(0xFF1E293B) else Color(0xFFF1F5F9),
    wordNeutralInk = if (dark) Color(0xFFCBD5E1) else Color(0xFF475569)
)

internal fun brandColorsFor(palette: AppThemePalette, dark: Boolean): AcademyBrandColors {
    val base = defaultBrandColors(dark)
    val (start, end) = when (palette) {
        AppThemePalette.ROYAL_INDIGO -> (if (dark) Color(0xFF1E3A8A) else Color(0xFF1E40AF)) to Color(0xFF1D4ED8)
        AppThemePalette.EMERALD_SCHOLAR -> Color(0xFF064E3B) to Color(0xFF0F766E)
        AppThemePalette.OCEAN_BLUE -> Color(0xFF0C4A6E) to Color(0xFF0369A1)
        AppThemePalette.TERRACOTTA -> Color(0xFF7C2D12) to Color(0xFFC2410C)
        AppThemePalette.VIOLET_NOVA -> Color(0xFF4C1D95) to Color(0xFF6D28D9)
        AppThemePalette.CRIMSON_ROSE -> Color(0xFF881337) to Color(0xFFBE123C)
    }
    return base.copy(
        heroStart = start,
        heroEnd = end,
        onHeroMuted = when (palette) {
            AppThemePalette.ROYAL_INDIGO -> Color(0xFFE0ECFF)
            AppThemePalette.EMERALD_SCHOLAR -> Color(0xFFD1FAE5)
            AppThemePalette.OCEAN_BLUE -> Color(0xFFE0F2FE)
            AppThemePalette.TERRACOTTA -> Color(0xFFFFEDD5)
            AppThemePalette.VIOLET_NOVA -> Color(0xFFEDE9FE)
            AppThemePalette.CRIMSON_ROSE -> Color(0xFFFFE4E6)
        }
    )
}

internal fun academyColorScheme(palette: AppThemePalette, dark: Boolean): ColorScheme =
    if (dark) darkSchemeFor(palette) else lightSchemeFor(palette)

/** Three-swatch preview (primary, secondary, tertiary) used by the Settings theme picker. */
fun paletteSwatches(palette: AppThemePalette): List<Color> = when (palette) {
    AppThemePalette.ROYAL_INDIGO -> listOf(Color(0xFF2563EB), Color(0xFF16A34A), Color(0xFFFBBF24))
    AppThemePalette.EMERALD_SCHOLAR -> listOf(Color(0xFF0F766E), Color(0xFF2563EB), Color(0xFFFBBF24))
    AppThemePalette.OCEAN_BLUE -> listOf(Color(0xFF0369A1), Color(0xFF15803D), Color(0xFFFBBF24))
    AppThemePalette.TERRACOTTA -> listOf(Color(0xFFC2410C), Color(0xFF15803D), Color(0xFF9D174D))
    AppThemePalette.VIOLET_NOVA -> listOf(Color(0xFF6D28D9), Color(0xFF15803D), Color(0xFFFBBF24))
    AppThemePalette.CRIMSON_ROSE -> listOf(Color(0xFFBE123C), Color(0xFF2563EB), Color(0xFFFBBF24))
}

private fun lightSchemeFor(palette: AppThemePalette): ColorScheme {
    val (primary, primaryContainer, onPrimaryContainer) = when (palette) {
        AppThemePalette.ROYAL_INDIGO -> Triple(Color(0xFF2563EB), Color(0xFFDBEAFE), Color(0xFF0F2A5E))
        AppThemePalette.EMERALD_SCHOLAR -> Triple(Color(0xFF0F766E), Color(0xFFCCFBF1), Color(0xFF134E4A))
        AppThemePalette.OCEAN_BLUE -> Triple(Color(0xFF0369A1), Color(0xFFE0F2FE), Color(0xFF0C4A6E))
        AppThemePalette.TERRACOTTA -> Triple(Color(0xFFC2410C), Color(0xFFFFEDD5), Color(0xFF7C2D12))
        AppThemePalette.VIOLET_NOVA -> Triple(Color(0xFF6D28D9), Color(0xFFEDE9FE), Color(0xFF2E1065))
        AppThemePalette.CRIMSON_ROSE -> Triple(Color(0xFFBE123C), Color(0xFFFFE4E6), Color(0xFF4C0519))
    }
    val (secondary, secondaryContainer, onSecondaryContainer) = when (palette) {
        AppThemePalette.EMERALD_SCHOLAR -> Triple(Color(0xFF2563EB), Color(0xFFDBEAFE), Color(0xFF0F2A5E))
        AppThemePalette.CRIMSON_ROSE -> Triple(Color(0xFF2563EB), Color(0xFFDBEAFE), Color(0xFF0F2A5E))
        else -> Triple(Color(0xFF15803D), Color(0xFFDCFCE7), Color(0xFF14532D))
    }
    val (tertiary, onTertiary, tertiaryContainer, onTertiaryContainer) = when (palette) {
        AppThemePalette.TERRACOTTA -> listOf(Color(0xFF9D174D), Color.White, Color(0xFFFCE7F3), Color(0xFF831843))
        AppThemePalette.VIOLET_NOVA -> listOf(Color(0xFFBE185D), Color.White, Color(0xFFFCE7F3), Color(0xFF831843))
        else -> listOf(Color(0xFFB45309), Color.White, Color(0xFFFEF3C7), Color(0xFF78350F))
    }
    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = when (palette) {
            AppThemePalette.ROYAL_INDIGO -> Color(0xFF93C5FD)
            AppThemePalette.EMERALD_SCHOLAR -> Color(0xFF5EEAD4)
            AppThemePalette.OCEAN_BLUE -> Color(0xFF7DD3FC)
            AppThemePalette.TERRACOTTA -> Color(0xFFFDBA74)
            AppThemePalette.VIOLET_NOVA -> Color(0xFFC4B5FD)
            AppThemePalette.CRIMSON_ROSE -> Color(0xFFFDA4AF)
        },
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = Color(0xFFF5F8FD),
        onBackground = Color(0xFF0F1E3A),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF0F1E3A),
        surfaceVariant = Color(0xFFE6EDF7),
        onSurfaceVariant = Color(0xFF3D4A61),
        surfaceTint = primary,
        inverseSurface = Color(0xFF1E293B),
        inverseOnSurface = Color(0xFFF1F5F9),
        error = Color(0xFFDC2626),
        onError = Color.White,
        errorContainer = Color(0xFFFEE2E2),
        onErrorContainer = Color(0xFF7F1D1D),
        outline = Color(0xFF7C8CA6),
        outlineVariant = Color(0xFFC9D6EA),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFFFFFFF),
        surfaceDim = Color(0xFFDCE5F2),
        surfaceContainer = Color(0xFFEDF3FC),
        surfaceContainerHigh = Color(0xFFE5EDF9),
        surfaceContainerHighest = Color(0xFFDCE6F5),
        surfaceContainerLow = Color(0xFFF7FAFF),
        surfaceContainerLowest = Color(0xFFFFFFFF)
    )
}

private fun darkSchemeFor(palette: AppThemePalette): ColorScheme {
    val (primary, onPrimary, primaryContainer, onPrimaryContainer) = when (palette) {
        AppThemePalette.ROYAL_INDIGO -> listOf(Color(0xFF93C5FD), Color(0xFF0B2554), Color(0xFF1E3A8A), Color(0xFFDBEAFE))
        AppThemePalette.EMERALD_SCHOLAR -> listOf(Color(0xFF5EEAD4), Color(0xFF042F2E), Color(0xFF134E4A), Color(0xFFCCFBF1))
        AppThemePalette.OCEAN_BLUE -> listOf(Color(0xFF7DD3FC), Color(0xFF082F49), Color(0xFF0C4A6E), Color(0xFFE0F2FE))
        AppThemePalette.TERRACOTTA -> listOf(Color(0xFFFDBA74), Color(0xFF431407), Color(0xFF7C2D12), Color(0xFFFFEDD5))
        AppThemePalette.VIOLET_NOVA -> listOf(Color(0xFFC4B5FD), Color(0xFF2E1065), Color(0xFF4C1D95), Color(0xFFEDE9FE))
        AppThemePalette.CRIMSON_ROSE -> listOf(Color(0xFFFDA4AF), Color(0xFF4C0519), Color(0xFF881337), Color(0xFFFFE4E6))
    }
    val (secondary, onSecondary, secondaryContainer, onSecondaryContainer) = when (palette) {
        AppThemePalette.EMERALD_SCHOLAR -> listOf(Color(0xFF93C5FD), Color(0xFF0B2554), Color(0xFF1E3A8A), Color(0xFFDBEAFE))
        AppThemePalette.CRIMSON_ROSE -> listOf(Color(0xFF93C5FD), Color(0xFF0B2554), Color(0xFF1E3A8A), Color(0xFFDBEAFE))
        else -> listOf(Color(0xFF4ADE80), Color(0xFF052E16), Color(0xFF14532D), Color(0xFFDCFCE7))
    }
    val (tertiary, onTertiary, tertiaryContainer, onTertiaryContainer) = when (palette) {
        AppThemePalette.TERRACOTTA -> listOf(Color(0xFFF9A8D4), Color(0xFF500724), Color(0xFF831843), Color(0xFFFCE7F3))
        AppThemePalette.VIOLET_NOVA -> listOf(Color(0xFFF9A8D4), Color(0xFF500724), Color(0xFF831843), Color(0xFFFCE7F3))
        else -> listOf(Color(0xFFFCD34D), Color(0xFF451A03), Color(0xFF78350F), Color(0xFFFEF3C7))
    }
    return darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = when (palette) {
            AppThemePalette.ROYAL_INDIGO -> Color(0xFF2563EB)
            AppThemePalette.EMERALD_SCHOLAR -> Color(0xFF0F766E)
            AppThemePalette.OCEAN_BLUE -> Color(0xFF0369A1)
            AppThemePalette.TERRACOTTA -> Color(0xFFC2410C)
            AppThemePalette.VIOLET_NOVA -> Color(0xFF6D28D9)
            AppThemePalette.CRIMSON_ROSE -> Color(0xFFBE123C)
        },
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = Color(0xFF0B1220),
        onBackground = Color(0xFFE6EEF9),
        surface = Color(0xFF101A2E),
        onSurface = Color(0xFFE6EEF9),
        surfaceVariant = Color(0xFF243250),
        onSurfaceVariant = Color(0xFFB4C1D9),
        surfaceTint = primary,
        inverseSurface = Color(0xFFE6EEF9),
        inverseOnSurface = Color(0xFF1E293B),
        error = Color(0xFFF87171),
        onError = Color(0xFF450A0A),
        errorContainer = Color(0xFF7F1D1D),
        onErrorContainer = Color(0xFFFEE2E2),
        outline = Color(0xFF7C8EAC),
        outlineVariant = Color(0xFF2B3B5C),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF2A3A5A),
        surfaceDim = Color(0xFF0B1220),
        surfaceContainer = Color(0xFF16223A),
        surfaceContainerHigh = Color(0xFF1C2A47),
        surfaceContainerHighest = Color(0xFF243250),
        surfaceContainerLow = Color(0xFF121D33),
        surfaceContainerLowest = Color(0xFF080E1A)
    )
}
