package com.meditrack.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.meditrack.app.ui.theme.AccentOption
import com.meditrack.app.ui.theme.DarkStyle
import com.meditrack.app.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Shown until the user changes it in Settings. */
const val DEFAULT_NAME = "Advik"

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class AppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val darkStyle: DarkStyle = DarkStyle.OLED,
    val accent: AccentOption = AccentOption.EMERALD,
    /** ARGB seed for [AccentOption.CUSTOM]. */
    val customAccent: Int = 0xFF5E5CE6.toInt(),
    val haptics: Boolean = true,
    val animations: Boolean = true,
    val reduceMotion: Boolean = false,
    val reduceTransparency: Boolean = false,
)

data class ReminderSettings(
    val snoozeMinutes: Int = 10,
    val repeatMinutes: Int = 10,
    val maxRepeats: Int = 3,
    val vibrate: Boolean = true,
)

data class AppSettings(
    val appearance: AppearanceSettings = AppearanceSettings(),
    val reminders: ReminderSettings = ReminderSettings(),
    val profileName: String = "",
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val themeMode = stringPreferencesKey("theme_mode")
        val darkStyle = stringPreferencesKey("dark_style")
        val accent = stringPreferencesKey("accent")
        val customAccent = intPreferencesKey("custom_accent")
        val haptics = booleanPreferencesKey("haptics")
        val animations = booleanPreferencesKey("animations")
        val reduceMotion = booleanPreferencesKey("reduce_motion")
        val reduceTransparency = booleanPreferencesKey("reduce_transparency")
        val snooze = intPreferencesKey("snooze_minutes")
        val repeat = intPreferencesKey("repeat_minutes")
        val maxRepeats = intPreferencesKey("max_repeats")
        val vibrate = booleanPreferencesKey("vibrate")
        val profileName = stringPreferencesKey("profile_name")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        val defaults = AppearanceSettings()
        val reminderDefaults = ReminderSettings()
        AppSettings(
            appearance = AppearanceSettings(
                themeMode = p[Keys.themeMode].toEnum(defaults.themeMode),
                darkStyle = p[Keys.darkStyle].toEnum(defaults.darkStyle),
                accent = p[Keys.accent].toEnum(defaults.accent),
                customAccent = p[Keys.customAccent] ?: defaults.customAccent,
                haptics = p[Keys.haptics] ?: defaults.haptics,
                animations = p[Keys.animations] ?: defaults.animations,
                reduceMotion = p[Keys.reduceMotion] ?: defaults.reduceMotion,
                reduceTransparency = p[Keys.reduceTransparency] ?: defaults.reduceTransparency,
            ),
            reminders = ReminderSettings(
                snoozeMinutes = p[Keys.snooze] ?: reminderDefaults.snoozeMinutes,
                repeatMinutes = p[Keys.repeat] ?: reminderDefaults.repeatMinutes,
                maxRepeats = p[Keys.maxRepeats] ?: reminderDefaults.maxRepeats,
                vibrate = p[Keys.vibrate] ?: reminderDefaults.vibrate,
            ),
            profileName = p[Keys.profileName] ?: DEFAULT_NAME,
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun updateAppearance(transform: (AppearanceSettings) -> AppearanceSettings) {
        context.dataStore.edit { p ->
            val currentDefaults = AppearanceSettings()
            val now = AppearanceSettings(
                themeMode = p[Keys.themeMode].toEnum(currentDefaults.themeMode),
                darkStyle = p[Keys.darkStyle].toEnum(currentDefaults.darkStyle),
                accent = p[Keys.accent].toEnum(currentDefaults.accent),
                customAccent = p[Keys.customAccent] ?: currentDefaults.customAccent,
                haptics = p[Keys.haptics] ?: currentDefaults.haptics,
                animations = p[Keys.animations] ?: currentDefaults.animations,
                reduceMotion = p[Keys.reduceMotion] ?: currentDefaults.reduceMotion,
                reduceTransparency = p[Keys.reduceTransparency] ?: currentDefaults.reduceTransparency,
            )
            val next = transform(now)
            p[Keys.themeMode] = next.themeMode.name
            p[Keys.darkStyle] = next.darkStyle.name
            p[Keys.accent] = next.accent.name
            p[Keys.customAccent] = next.customAccent
            p[Keys.haptics] = next.haptics
            p[Keys.animations] = next.animations
            p[Keys.reduceMotion] = next.reduceMotion
            p[Keys.reduceTransparency] = next.reduceTransparency
        }
    }

    suspend fun restoreDefaultAppearance() = updateAppearance { AppearanceSettings() }

    suspend fun updateReminders(transform: (ReminderSettings) -> ReminderSettings) {
        val next = transform(current().reminders)
        context.dataStore.edit { p ->
            p[Keys.snooze] = next.snoozeMinutes
            p[Keys.repeat] = next.repeatMinutes
            p[Keys.maxRepeats] = next.maxRepeats
            p[Keys.vibrate] = next.vibrate
        }
    }

    suspend fun setProfileName(name: String) {
        context.dataStore.edit { it[Keys.profileName] = name.trim() }
    }
}

private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
    this?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default
