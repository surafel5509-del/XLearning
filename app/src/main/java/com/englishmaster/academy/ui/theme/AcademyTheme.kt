package com.englishmaster.academy.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.englishmaster.academy.core.common.Accent
import com.englishmaster.academy.core.common.AppThemePalette
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.LearningMode
import com.englishmaster.academy.core.common.ThemeMode
import com.englishmaster.academy.core.common.UiLanguage
import androidx.compose.ui.graphics.Color

// Backward-compatible brand constants (default Academy Blue palette).
val Indigo900 = Color(0xFF0F2A5E)
val VioletPrimary = Color(0xFF2563EB)
val VioletContainer = Color(0xFFDBEAFE)
val TealSecondary = Color(0xFF15803D)
val TealContainer = Color(0xFFDCFCE7)
val GoldTertiary = Color(0xFFB45309)
val GoldContainer = Color(0xFFFEF3C7)
val SurfaceLight = Color(0xFFF5F8FD)
val SurfaceDark = Color(0xFF101A2E)
val ErrorRed = Color(0xFFDC2626)

@Immutable
data class AcademyUiConfig(
    val uiLanguage: UiLanguage = UiLanguage.ENGLISH,
    val learningMode: LearningMode = LearningMode.BILINGUAL,
    val accent: Accent = Accent.US,
    val textScale: Float = 1.0f,
    /** Honors the learner's reduced-motion preference: tactile depth stays instant and celebrations stay bounded. */
    val reduceMotion: Boolean = false
) {
    val isAmharicUi: Boolean get() = uiLanguage == UiLanguage.AMHARIC
    val showAmharic: Boolean get() = learningMode == LearningMode.BILINGUAL

    /** UI chrome string: uses Amharic UI when selected, otherwise English. */
    fun t(en: String, am: String): String = if (isAmharicUi) am else en

    /** Learning content string: English primary; Amharic UI falls back to EN when translation is absent. */
    fun primary(en: String, am: String): String = en
}

val LocalAcademyUi = staticCompositionLocalOf { AcademyUiConfig() }

@Composable
fun tr(en: String, am: String): String = LocalAcademyUi.current.t(en, am)

fun CefrLevel.accentColor(): Color = when (this) {
    CefrLevel.PRE_A1 -> Color(0xFF2563EB)
    CefrLevel.A1 -> Color(0xFF0D9488)
    CefrLevel.A2 -> Color(0xFF16A34A)
    CefrLevel.B1 -> Color(0xFFD97706)
    CefrLevel.B2 -> Color(0xFFEA580C)
    CefrLevel.C1 -> Color(0xFF7C3AED)
    CefrLevel.C2 -> Color(0xFFDB2777)
}

/** Brighter CEFR text tint on dark surfaces so tinted badges stay readable in dark mode. */
@Composable
fun CefrLevel.badgeContentColor(): Color {
    if (MaterialTheme.colorScheme.surface.luminance() < 0.2f) {
        return when (this) {
            CefrLevel.PRE_A1 -> Color(0xFF93C5FD)
            CefrLevel.A1 -> Color(0xFF5EEAD4)
            CefrLevel.A2 -> Color(0xFF86EFAC)
            CefrLevel.B1 -> Color(0xFFFCD34D)
            CefrLevel.B2 -> Color(0xFFFDBA74)
            CefrLevel.C1 -> Color(0xFFC4B5FD)
            CefrLevel.C2 -> Color(0xFFF9A8D4)
        }
    }
    return when (this) {
        CefrLevel.PRE_A1 -> Color(0xFF1D4ED8)
        CefrLevel.A1 -> Color(0xFF0F766E)
        CefrLevel.A2 -> Color(0xFF15803D)
        CefrLevel.B1 -> Color(0xFFB45309)
        CefrLevel.B2 -> Color(0xFFC2410C)
        CefrLevel.C1 -> Color(0xFF6D28D9)
        CefrLevel.C2 -> Color(0xFFBE185D)
    }
}

val AcademyShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

/** 4dp-grid spacing scale shared by dashboards, hubs, cards and bottom action bars. */
@Immutable
object AcademySpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
    val screenHorizontal = 16.dp
    val cardPadding = 16.dp
    val touchTarget = 48.dp
}

internal fun academyTypography(scale: Float): Typography {
    val s = scale.coerceIn(0.85f, 1.4f)
    fun style(size: Int, line: Int, weight: FontWeight, tracking: Float = 0f) = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = weight,
        fontSize = size.sp * s,
        lineHeight = line.sp * s,
        letterSpacing = tracking.sp
    )
    return Typography(
        displayLarge = style(40, 46, FontWeight.Black, -0.7f),
        displayMedium = style(33, 39, FontWeight.Black, -0.5f),
        displaySmall = style(29, 35, FontWeight.ExtraBold, -0.35f),
        headlineLarge = style(28, 34, FontWeight.ExtraBold, -0.3f),
        headlineMedium = style(24, 30, FontWeight.ExtraBold, -0.2f),
        headlineSmall = style(21, 27, FontWeight.ExtraBold, -0.1f),
        titleLarge = style(19, 25, FontWeight.ExtraBold),
        titleMedium = style(16, 22, FontWeight.ExtraBold),
        titleSmall = style(14, 20, FontWeight.Bold),
        bodyLarge = style(16, 24, FontWeight.Medium),
        bodyMedium = style(14, 21, FontWeight.Normal),
        bodySmall = style(12, 17, FontWeight.Normal),
        labelLarge = style(14, 19, FontWeight.ExtraBold, 0.1f),
        labelMedium = style(12, 16, FontWeight.Bold),
        labelSmall = style(11, 15, FontWeight.Bold, 0.2f)
    )
}

@Composable
fun AcademyTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    palette: AppThemePalette = AppThemePalette.ROYAL_INDIGO,
    dynamicColor: Boolean = false,
    uiConfig: AcademyUiConfig = AcademyUiConfig(),
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colors = when {
        useDynamic && dark -> dynamicDarkColorScheme(context)
        useDynamic -> dynamicLightColorScheme(context)
        else -> academyColorScheme(palette, dark)
    }
    val brand = if (useDynamic) {
        defaultBrandColors(dark).copy(heroStart = colors.primaryContainer, heroEnd = colors.primary)
    } else {
        brandColorsFor(palette, dark)
    }
    val typography = academyTypography(uiConfig.textScale)
    CompositionLocalProvider(
        LocalAcademyUi provides uiConfig,
        LocalAcademyBrand provides brand
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = typography,
            shapes = AcademyShapes,
            content = content
        )
    }
}
