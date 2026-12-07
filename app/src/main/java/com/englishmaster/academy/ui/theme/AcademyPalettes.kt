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
 * Brand-level tokens that intentionally sit outside Material's tonal roles (hero gradients, XP highlight,
 * success/warning accents). Unlike hard-coded dark-indigo gradients, these adapt to the selected palette
 * and keep white text at WCAG AA contrast in both light and dark mode.
 */
@Immutable
data class AcademyBrandColors(
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
    val onHeroMuted: Color,
    val heroHighlight: Color,
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color = Color(0xFFFEF3C7),
    val onWarningContainer: Color = Color(0xFF78350F),
    val info: Color = Color(0xFF0369A1),
    val infoContainer: Color = Color(0xFFE0F2FE),
    val onInfoContainer: Color = Color(0xFF0C4A6E)
)

val LocalAcademyBrand = staticCompositionLocalOf { defaultBrandColors(dark = false) }

val academyBrand: AcademyBrandColors @Composable get() = LocalAcademyBrand.current

internal fun defaultBrandColors(dark: Boolean): AcademyBrandColors = AcademyBrandColors(
    heroStart = Color(0xFF1E1B4B),
    heroEnd = Color(0xFF4338CA),
    onHero = Color.White,
    onHeroMuted = Color(0xFFD6D9F2),
    heroHighlight = Color(0xFFFCD34D),
    success = if (dark) Color(0xFF4ADE80) else Color(0xFF15803D),
    successContainer = if (dark) Color(0xFF14532D) else Color(0xFFDCFCE7),
    onSuccessContainer = if (dark) Color(0xFFDCFCE7) else Color(0xFF14532D),
    warning = if (dark) Color(0xFFFBBF24) else Color(0xFFB45309),
    warningContainer = if (dark) Color(0xFF451A03) else Color(0xFFFEF3C7),
    onWarningContainer = if (dark) Color(0xFFFEF3C7) else Color(0xFF78350F),
    info = if (dark) Color(0xFF7DD3FC) else Color(0xFF0369A1),
    infoContainer = if (dark) Color(0xFF0C4A6E) else Color(0xFFE0F2FE),
    onInfoContainer = if (dark) Color(0xFFE0F2FE) else Color(0xFF0C4A6E)
)

internal fun brandColorsFor(palette: AppThemePalette, dark: Boolean): AcademyBrandColors {
    val base = defaultBrandColors(dark)
    val (start, end) = when (palette) {
        AppThemePalette.ROYAL_INDIGO -> Color(0xFF1E1B4B) to Color(0xFF4338CA)
        AppThemePalette.EMERALD_SCHOLAR -> Color(0xFF042F2E) to Color(0xFF0F766E)
        AppThemePalette.OCEAN_BLUE -> Color(0xFF082F49) to Color(0xFF0369A1)
        AppThemePalette.TERRACOTTA -> Color(0xFF431407) to Color(0xFF9A3412)
        AppThemePalette.VIOLET_NOVA -> Color(0xFF2E1065) to Color(0xFF6D28D9)
        AppThemePalette.CRIMSON_ROSE -> Color(0xFF4C0519) to Color(0xFF9F1239)
    }
    return base.copy(
        heroStart = start,
        heroEnd = end,
        onHeroMuted = when (palette) {
            AppThemePalette.ROYAL_INDIGO -> Color(0xFFE0E7FF)
            AppThemePalette.EMERALD_SCHOLAR -> Color(0xFFCCFBF1)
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
    AppThemePalette.ROYAL_INDIGO -> listOf(Color(0xFF4F46E5), Color(0xFF0F766E), Color(0xFFB45309))
    AppThemePalette.EMERALD_SCHOLAR -> listOf(Color(0xFF0F766E), Color(0xFF4F46E5), Color(0xFFB45309))
    AppThemePalette.OCEAN_BLUE -> listOf(Color(0xFF0369A1), Color(0xFF0F766E), Color(0xFFB45309))
    AppThemePalette.TERRACOTTA -> listOf(Color(0xFFC2410C), Color(0xFF0F766E), Color(0xFF9D174D))
    AppThemePalette.VIOLET_NOVA -> listOf(Color(0xFF6D28D9), Color(0xFF0F766E), Color(0xFFBE185D))
    AppThemePalette.CRIMSON_ROSE -> listOf(Color(0xFFBE123C), Color(0xFF4338CA), Color(0xFFB45309))
}

private fun lightSchemeFor(palette: AppThemePalette): ColorScheme {
    val (primary, primaryContainer, onPrimaryContainer) = when (palette) {
        AppThemePalette.ROYAL_INDIGO -> Triple(Color(0xFF4F46E5), Color(0xFFE0E7FF), Color(0xFF1E1B4B))
        AppThemePalette.EMERALD_SCHOLAR -> Triple(Color(0xFF0F766E), Color(0xFFCCFBF1), Color(0xFF134E4A))
        AppThemePalette.OCEAN_BLUE -> Triple(Color(0xFF0369A1), Color(0xFFE0F2FE), Color(0xFF0C4A6E))
        AppThemePalette.TERRACOTTA -> Triple(Color(0xFFC2410C), Color(0xFFFFEDD5), Color(0xFF7C2D12))
        AppThemePalette.VIOLET_NOVA -> Triple(Color(0xFF6D28D9), Color(0xFFEDE9FE), Color(0xFF2E1065))
        AppThemePalette.CRIMSON_ROSE -> Triple(Color(0xFFBE123C), Color(0xFFFFE4E6), Color(0xFF4C0519))
    }
    val (secondary, secondaryContainer, onSecondaryContainer) = when (palette) {
        AppThemePalette.ROYAL_INDIGO -> Triple(Color(0xFF0F766E), Color(0xFFCCFBF1), Color(0xFF134E4A))
        AppThemePalette.EMERALD_SCHOLAR -> Triple(Color(0xFF4F46E5), Color(0xFFE0E7FF), Color(0xFF1E1B4B))
        AppThemePalette.OCEAN_BLUE -> Triple(Color(0xFF0F766E), Color(0xFFCCFBF1), Color(0xFF134E4A))
        AppThemePalette.TERRACOTTA -> Triple(Color(0xFF0F766E), Color(0xFFCCFBF1), Color(0xFF134E4A))
        AppThemePalette.VIOLET_NOVA -> Triple(Color(0xFF0F766E), Color(0xFFCCFBF1), Color(0xFF134E4A))
        AppThemePalette.CRIMSON_ROSE -> Triple(Color(0xFF4338CA), Color(0xFFE0E7FF), Color(0xFF1E1B4B))
    }
    val (tertiary, tertiaryContainer, onTertiaryContainer) = when (palette) {
        AppThemePalette.TERRACOTTA -> Triple(Color(0xFF9D174D), Color(0xFFFCE7F3), Color(0xFF831843))
        AppThemePalette.VIOLET_NOVA -> Triple(Color(0xFFBE185D), Color(0xFFFCE7F3), Color(0xFF831843))
        else -> Triple(Color(0xFFB45309), Color(0xFFFEF3C7), Color(0xFF78350F))
    }
    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = when (palette) {
            AppThemePalette.ROYAL_INDIGO -> Color(0xFFA5B4FC)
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
        onTertiary = Color.White,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = Color(0xFFF8FAFC),
        onBackground = Color(0xFF0F172A),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFE2E8F0),
        onSurfaceVariant = Color(0xFF475569),
        surfaceTint = primary,
        inverseSurface = Color(0xFF1E293B),
        inverseOnSurface = Color(0xFFF1F5F9),
        error = Color(0xFFBA1A1A),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF93000A),
        outline = Color(0xFF94A3B8),
        outlineVariant = Color(0xFFCBD5E1),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFFFFFFF),
        surfaceDim = Color(0xFFD8DFE9),
        surfaceContainer = Color(0xFFF1F5F9),
        surfaceContainerHigh = Color(0xFFE9EEF5),
        surfaceContainerHighest = Color(0xFFE2E8F0),
        surfaceContainerLow = Color(0xFFF8FAFC),
        surfaceContainerLowest = Color(0xFFFFFFFF)
    )
}

private fun darkSchemeFor(palette: AppThemePalette): ColorScheme {
    val (primary, onPrimary, primaryContainer, onPrimaryContainer) = when (palette) {
        AppThemePalette.ROYAL_INDIGO -> listOf(Color(0xFFA5B4FC), Color(0xFF1E1B4B), Color(0xFF312E81), Color(0xFFE0E7FF))
        AppThemePalette.EMERALD_SCHOLAR -> listOf(Color(0xFF5EEAD4), Color(0xFF042F2E), Color(0xFF134E4A), Color(0xFFCCFBF1))
        AppThemePalette.OCEAN_BLUE -> listOf(Color(0xFF7DD3FC), Color(0xFF082F49), Color(0xFF0C4A6E), Color(0xFFE0F2FE))
        AppThemePalette.TERRACOTTA -> listOf(Color(0xFFFDBA74), Color(0xFF431407), Color(0xFF7C2D12), Color(0xFFFFEDD5))
        AppThemePalette.VIOLET_NOVA -> listOf(Color(0xFFC4B5FD), Color(0xFF2E1065), Color(0xFF4C1D95), Color(0xFFEDE9FE))
        AppThemePalette.CRIMSON_ROSE -> listOf(Color(0xFFFDA4AF), Color(0xFF4C0519), Color(0xFF881337), Color(0xFFFFE4E6))
    }
    val (secondary, onSecondary, secondaryContainer, onSecondaryContainer) = when (palette) {
        AppThemePalette.EMERALD_SCHOLAR -> listOf(Color(0xFFA5B4FC), Color(0xFF1E1B4B), Color(0xFF312E81), Color(0xFFE0E7FF))
        AppThemePalette.CRIMSON_ROSE -> listOf(Color(0xFFA5B4FC), Color(0xFF1E1B4B), Color(0xFF312E81), Color(0xFFE0E7FF))
        else -> listOf(Color(0xFF5EEAD4), Color(0xFF042F2E), Color(0xFF134E4A), Color(0xFFCCFBF1))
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
            AppThemePalette.ROYAL_INDIGO -> Color(0xFF4F46E5)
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
        background = Color(0xFF0B1020),
        onBackground = Color(0xFFE2E8F0),
        surface = Color(0xFF0F1629),
        onSurface = Color(0xFFE2E8F0),
        surfaceVariant = Color(0xFF263252),
        onSurfaceVariant = Color(0xFFA5B0C4),
        surfaceTint = primary,
        inverseSurface = Color(0xFFE2E8F0),
        inverseOnSurface = Color(0xFF1E293B),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF7C8AA5),
        outlineVariant = Color(0xFF2A3654),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF2B3755),
        surfaceDim = Color(0xFF0B1020),
        surfaceContainer = Color(0xFF17203A),
        surfaceContainerHigh = Color(0xFF1E2947),
        surfaceContainerHighest = Color(0xFF263252),
        surfaceContainerLow = Color(0xFF121A30),
        surfaceContainerLowest = Color(0xFF070B16)
    )
}
