package com.nonogram.logicpuzzle.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nonogram.logicpuzzle.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nonogramSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nonogram_settings",
)

data class NonogramSettings(
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val mistakesModeEnabled: Boolean = true,
    val autoCrossCompletedLines: Boolean = true,
    val themePreference: ThemePreference = ThemePreference.LIGHT,
    val freeHintsRemaining: Int = 2,
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val SOUND = booleanPreferencesKey("sound_enabled")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val MISTAKES_MODE = booleanPreferencesKey("mistakes_mode_enabled")
        val AUTO_CROSS = booleanPreferencesKey("auto_cross_completed_lines")
        val THEME = intPreferencesKey("theme_preference")
        val FREE_HINTS = intPreferencesKey("free_hints_remaining")
    }

    val settingsFlow: Flow<NonogramSettings> = context.nonogramSettingsDataStore.data.map { prefs ->
        NonogramSettings(
            soundEnabled = prefs[Keys.SOUND] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            mistakesModeEnabled = prefs[Keys.MISTAKES_MODE] ?: true,
            autoCrossCompletedLines = prefs[Keys.AUTO_CROSS] ?: true,
            themePreference = ThemePreference.fromInt(prefs[Keys.THEME] ?: ThemePreference.LIGHT.value),
            freeHintsRemaining = (prefs[Keys.FREE_HINTS] ?: 2).coerceAtLeast(0),
        )
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.nonogramSettingsDataStore.edit { it[Keys.SOUND] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.nonogramSettingsDataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setMistakesModeEnabled(enabled: Boolean) {
        context.nonogramSettingsDataStore.edit { it[Keys.MISTAKES_MODE] = enabled }
    }

    suspend fun setAutoCrossCompletedLines(enabled: Boolean) {
        context.nonogramSettingsDataStore.edit { it[Keys.AUTO_CROSS] = enabled }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.nonogramSettingsDataStore.edit { it[Keys.THEME] = theme.value }
    }

    suspend fun adjustFreeHints(delta: Int, maxCap: Int = 5) {
        context.nonogramSettingsDataStore.edit { prefs ->
            val current = prefs[Keys.FREE_HINTS] ?: 2
            prefs[Keys.FREE_HINTS] = (current + delta).coerceIn(0, maxCap)
        }
    }
}
