package com.englishmaster.academy.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.englishmaster.academy.core.common.Accent
import com.englishmaster.academy.core.common.AppThemePalette
import com.englishmaster.academy.core.common.LearningMode
import com.englishmaster.academy.core.common.ThemeMode
import com.englishmaster.academy.core.common.UiLanguage
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "academy_preferences")

data class AppPreferences(
    val activeProfileId: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePalette: AppThemePalette = AppThemePalette.ROYAL_INDIGO,
    val dynamicColor: Boolean = false,
    val reduceMotion: Boolean = false,
    val uiLanguage: UiLanguage = UiLanguage.ENGLISH,
    val learningMode: LearningMode = LearningMode.BILINGUAL,
    val accent: Accent = Accent.US,
    val soundEffectsEnabled: Boolean = true,
    val autoPlayAudio: Boolean = false,
    val textScale: Float = 1.0f,
    val remindersEnabled: Boolean = false,
    val reminderHour: Int = 19,
    val reminderMinute: Int = 0,
    val studyDaysMask: Int = 0b0111110, // Monday..Friday by default
    val ttsSpeechRate: Float = 1.0f,
    val lastSeedNoticeVersion: Int = 0
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val UI_LANGUAGE = stringPreferencesKey("ui_language")
        val LEARNING_MODE = stringPreferencesKey("learning_mode")
        val ACCENT = stringPreferencesKey("accent")
        val SOUND_EFFECTS = booleanPreferencesKey("sound_effects_enabled")
        val AUTO_PLAY_AUDIO = booleanPreferencesKey("auto_play_audio")
        val TEXT_SCALE = floatPreferencesKey("text_scale")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val STUDY_DAYS_MASK = intPreferencesKey("study_days_mask")
        val TTS_SPEECH_RATE = floatPreferencesKey("tts_speech_rate")
        val LAST_SEED_NOTICE = intPreferencesKey("last_seed_notice_version")
    }

    val preferences: Flow<AppPreferences> = context.dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            AppPreferences(
                activeProfileId = p[Keys.ACTIVE_PROFILE_ID]?.takeIf { it.isNotBlank() },
                themeMode = p[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
                themePalette = AppThemePalette.fromName(p[Keys.THEME_PALETTE]),
                dynamicColor = p[Keys.DYNAMIC_COLOR] ?: false,
                reduceMotion = p[Keys.REDUCE_MOTION] ?: false,
                uiLanguage = p[Keys.UI_LANGUAGE]?.let { runCatching { UiLanguage.valueOf(it) }.getOrNull() } ?: UiLanguage.ENGLISH,
                learningMode = p[Keys.LEARNING_MODE]?.let { runCatching { LearningMode.valueOf(it) }.getOrNull() } ?: LearningMode.BILINGUAL,
                accent = p[Keys.ACCENT]?.let { runCatching { Accent.valueOf(it) }.getOrNull() } ?: Accent.US,
                soundEffectsEnabled = p[Keys.SOUND_EFFECTS] ?: true,
                autoPlayAudio = p[Keys.AUTO_PLAY_AUDIO] ?: false,
                textScale = (p[Keys.TEXT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.4f),
                remindersEnabled = p[Keys.REMINDERS_ENABLED] ?: false,
                reminderHour = (p[Keys.REMINDER_HOUR] ?: 19).coerceIn(0, 23),
                reminderMinute = (p[Keys.REMINDER_MINUTE] ?: 0).coerceIn(0, 59),
                studyDaysMask = p[Keys.STUDY_DAYS_MASK] ?: 0b0111110,
                ttsSpeechRate = (p[Keys.TTS_SPEECH_RATE] ?: 1.0f).coerceIn(0.5f, 1.5f),
                lastSeedNoticeVersion = p[Keys.LAST_SEED_NOTICE] ?: 0
            )
        }

    suspend fun setActiveProfileId(id: String?) = update { prefs ->
        if (id == null) prefs.remove(Keys.ACTIVE_PROFILE_ID) else prefs[Keys.ACTIVE_PROFILE_ID] = id
    }
    suspend fun setThemeMode(mode: ThemeMode) = update { it[Keys.THEME_MODE] = mode.name }
    suspend fun setThemePalette(palette: AppThemePalette) = update { it[Keys.THEME_PALETTE] = palette.name }
    suspend fun setDynamicColor(enabled: Boolean) = update { it[Keys.DYNAMIC_COLOR] = enabled }
    suspend fun setReduceMotion(enabled: Boolean) = update { it[Keys.REDUCE_MOTION] = enabled }
    suspend fun setUiLanguage(lang: UiLanguage) = update { it[Keys.UI_LANGUAGE] = lang.name }
    suspend fun setLearningMode(mode: LearningMode) = update { it[Keys.LEARNING_MODE] = mode.name }
    suspend fun setAccent(accent: Accent) = update { it[Keys.ACCENT] = accent.name }
    suspend fun setSoundEffectsEnabled(enabled: Boolean) = update { it[Keys.SOUND_EFFECTS] = enabled }
    suspend fun setAutoPlayAudio(enabled: Boolean) = update { it[Keys.AUTO_PLAY_AUDIO] = enabled }
    suspend fun setTextScale(scale: Float) = update { it[Keys.TEXT_SCALE] = scale.coerceIn(0.85f, 1.4f) }
    suspend fun setTtsSpeechRate(rate: Float) = update { it[Keys.TTS_SPEECH_RATE] = rate.coerceIn(0.5f, 1.5f) }
    suspend fun setLastSeedNoticeVersion(version: Int) = update { it[Keys.LAST_SEED_NOTICE] = version }

    suspend fun setReminder(enabled: Boolean, hour: Int, minute: Int, daysMask: Int) = update {
        it[Keys.REMINDERS_ENABLED] = enabled
        it[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
        it[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        it[Keys.STUDY_DAYS_MASK] = daysMask
    }

    suspend fun clearAll() {
        context.dataStore.edit { it.clear() }
    }

    private suspend fun update(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }
}
