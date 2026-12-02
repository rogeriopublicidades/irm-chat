package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ircSettingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "irc_ui_settings")

enum class IrcThemeOption(val displayName: String) {
    TERMINAL_DARK("Terminal Dark"),
    MIRC_CLASSIC("Clássico Claro 90s"),
    GREEN_CRT("Fósforo Verde (CRT)"),
}

enum class IrcFontScale(val label: String, val multiplier: Float) {
    SMALL("Pequena", 0.88f),
    MEDIUM("Média", 1.0f),
    LARGE("Grande", 1.16f),
}

enum class RetroSoundPreset(val displayName: String, val rawResId: Int) {
    BEEP_90S("Bip Terminal 90s", R.raw.retro_beep),
    CHIME_90S("Mensageiro Clássico", R.raw.retro_chime),
    PING_DIGITAL("Ping Digital", R.raw.retro_ping),
}

data class IrcUiSettings(
    val theme: IrcThemeOption = IrcThemeOption.TERMINAL_DARK,
    val fontScale: IrcFontScale = IrcFontScale.MEDIUM,
    val showSeconds: Boolean = false,
    val soundEnabled: Boolean = true,
    val soundPreset: RetroSoundPreset = RetroSoundPreset.BEEP_90S,
)

class PreferencesDataStore(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("irc_theme")
        val FONT_SCALE = stringPreferencesKey("irc_font_scale")
        val SHOW_SECONDS = booleanPreferencesKey("irc_show_seconds")
        val SOUND_ENABLED = booleanPreferencesKey("irm_sound_enabled")
        val SOUND_PRESET = stringPreferencesKey("irm_sound_preset")
    }

    val settingsFlow: Flow<IrcUiSettings> = context.ircSettingsDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME]?.let { name ->
            IrcThemeOption.entries.firstOrNull { it.name == name }
        } ?: IrcThemeOption.TERMINAL_DARK

        val fontScale = prefs[Keys.FONT_SCALE]?.let { name ->
            IrcFontScale.entries.firstOrNull { it.name == name }
        } ?: IrcFontScale.MEDIUM

        val showSeconds = prefs[Keys.SHOW_SECONDS] ?: false
        val soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true
        val soundPreset = prefs[Keys.SOUND_PRESET]?.let { name ->
            RetroSoundPreset.entries.firstOrNull { it.name == name }
        } ?: RetroSoundPreset.BEEP_90S

        IrcUiSettings(
            theme = theme,
            fontScale = fontScale,
            showSeconds = showSeconds,
            soundEnabled = soundEnabled,
            soundPreset = soundPreset,
        )
    }

    suspend fun setTheme(theme: IrcThemeOption) {
        context.ircSettingsDataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setFontScale(scale: IrcFontScale) {
        context.ircSettingsDataStore.edit { it[Keys.FONT_SCALE] = scale.name }
    }

    suspend fun setShowSeconds(show: Boolean) {
        context.ircSettingsDataStore.edit { it[Keys.SHOW_SECONDS] = show }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.ircSettingsDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setSoundPreset(preset: RetroSoundPreset) {
        context.ircSettingsDataStore.edit { it[Keys.SOUND_PRESET] = preset.name }
    }
}
