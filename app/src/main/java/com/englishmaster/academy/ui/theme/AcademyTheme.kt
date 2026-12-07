package com.englishmaster.academy.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.englishmaster.academy.core.common.Accent
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.LearningMode
import com.englishmaster.academy.core.common.ThemeMode
import com.englishmaster.academy.core.common.UiLanguage

val Indigo900 = Color(0xFF1B1446)
val VioletPrimary = Color(0xFF5B3FD6)
val VioletContainer = Color(0xFFE9E2FF)
val TealSecondary = Color(0xFF00796B)
val TealContainer = Color(0xFFD2F5EE)
val GoldTertiary = Color(0xFF8A5A00)
val GoldContainer = Color(0xFFFFE7B3)
val SurfaceLight = Color(0xFFFBF9FF)
val SurfaceDark = Color(0xFF121124)
val ErrorRed = Color(0xFFBA1A1A)

private val LightColors = lightColorScheme(
    primary = VioletPrimary,
    onPrimary = Color.White,
    primaryContainer = VioletContainer,
    onPrimaryContainer = Color(0xFF1C0B59),
    secondary = TealSecondary,
    onSecondary = Color.White,
    secondaryContainer = TealContainer,
    onSecondaryContainer = Color(0xFF00332C),
    tertiary = GoldTertiary,
    onTertiary = Color.White,
    tertiaryContainer = GoldContainer,
    onTertiaryContainer = Color(0xFF2E1C00),
    background = SurfaceLight,
    onBackground = Color(0xFF1B1A26),
    surface = Color(0xFFFBF9FF),
    onSurface = Color(0xFF1B1A26),
    surfaceVariant = Color(0xFFE9E5F2),
    onSurfaceVariant = Color(0xFF4A4659),
    outline = Color(0xFF7B768B),
    error = ErrorRed
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFCABEFF),
    onPrimary = Color(0xFF2D0F86),
    primaryContainer = Color(0xFF4327BE),
    onPrimaryContainer = Color(0xFFE9E2FF),
    secondary = Color(0xFF7ED8C9),
    onSecondary = Color(0xFF00382F),
    secondaryContainer = Color(0xFF005147),
    onSecondaryContainer = Color(0xFFD2F5EE),
    tertiary = Color(0xFFFFC95C),
    onTertiary = Color(0xFF472D00),
    tertiaryContainer = Color(0xFF644200),
    onTertiaryContainer = Color(0xFFFFE7B3),
    background = SurfaceDark,
    onBackground = Color(0xFFE6E2F0),
    surface = Color(0xFF17162B),
    onSurface = Color(0xFFE6E2F0),
    surfaceVariant = Color(0xFF2B2940),
    onSurfaceVariant = Color(0xFFCBC4DA),
    outline = Color(0xFF958EA5),
    error = Color(0xFFFFB4AB)
)

@Immutable
data class AcademyUiConfig(
    val uiLanguage: UiLanguage = UiLanguage.ENGLISH,
    val learningMode: LearningMode = LearningMode.BILINGUAL,
    val accent: Accent = Accent.US,
    val textScale: Float = 1.0f
) {
    val isAmharicUi: Boolean get() = uiLanguage == UiLanguage.AMHARIC
    val showAmharic: Boolean get() = learningMode == LearningMode.BILINGUAL

    /** UI chrome string: uses Amharic UI when selected, otherwise English. */
    fun t(en: String, am: String): String = if (isAmharicUi) am else en

    /** Learning content string: bilingual mode shows English primary; Amharic UI without Amharic translation falls back to EN. */
    fun primary(en: String, am: String): String = en
}

val LocalAcademyUi = staticCompositionLocalOf { AcademyUiConfig() }

@Composable
fun tr(en: String, am: String): String = LocalAcademyUi.current.t(en, am)

fun CefrLevel.accentColor(): Color = when (this) {
    CefrLevel.PRE_A1 -> Color(0xFF5B8DEF)
    CefrLevel.A1 -> Color(0xFF3AAFA9)
    CefrLevel.A2 -> Color(0xFF38B000)
    CefrLevel.B1 -> Color(0xFFF59E0B)
    CefrLevel.B2 -> Color(0xFFF97316)
    CefrLevel.C1 -> Color(0xFF8B5CF6)
    CefrLevel.C2 -> Color(0xFFEC4899)
}

@Composable
fun AcademyTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    uiConfig: AcademyUiConfig = AcademyUiConfig(),
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val scale = uiConfig.textScale.coerceIn(0.85f, 1.4f)
    val base = Typography(
        displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp),
        headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
        headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
        titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 25.sp),
        titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
        titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp),
        bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
        bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
        labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp),
        labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
    )
    val scaled = base.copy(
        headlineMedium = base.headlineMedium.copy(fontSize = base.headlineMedium.fontSize * scale, lineHeight = base.headlineMedium.lineHeight * scale),
        headlineSmall = base.headlineSmall.copy(fontSize = base.headlineSmall.fontSize * scale, lineHeight = base.headlineSmall.lineHeight * scale),
        titleLarge = base.titleLarge.copy(fontSize = base.titleLarge.fontSize * scale, lineHeight = base.titleLarge.lineHeight * scale),
        titleMedium = base.titleMedium.copy(fontSize = base.titleMedium.fontSize * scale, lineHeight = base.titleMedium.lineHeight * scale),
        bodyLarge = base.bodyLarge.copy(fontSize = base.bodyLarge.fontSize * scale, lineHeight = base.bodyLarge.lineHeight * scale),
        bodyMedium = base.bodyMedium.copy(fontSize = base.bodyMedium.fontSize * scale, lineHeight = base.bodyMedium.lineHeight * scale),
        labelLarge = base.labelLarge.copy(fontSize = base.labelLarge.fontSize * scale)
    )
    CompositionLocalProvider(LocalAcademyUi provides uiConfig) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = scaled,
            content = content
        )
    }
}
