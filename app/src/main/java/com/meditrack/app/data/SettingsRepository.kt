package com.meditrack.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.meditrack.app.ui.theme.AccentOption
import com.meditrack.app.ui.theme.DarkStyle
import com.meditrack.app.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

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
    /** Master switch. Off: no alarm ever rings; doses still show on Today. */
    val alarmsEnabled: Boolean = true,
    val snoozeMinutes: Int = 10,
    val repeatMinutes: Int = 10,
    val maxRepeats: Int = 3,
    val vibrate: Boolean = true,
)

enum class Gender(val label: String) {
    FEMALE("Female"), MALE("Male"), NON_BINARY("Non-binary"), UNDISCLOSED("Prefer not to say")
}

/** Personal details. Everything except the name is optional and stays on the device. */
data class UserProfile(
    val name: String = "",
    val gender: Gender? = null,
    val birthYear: Int? = null,
    val heightCm: Int? = null,
    val weightKg: Float? = null,
) {
    val age: Int? get() = birthYear?.let { java.time.LocalDate.now().year - it }
    private val answered get() = listOf(name.isNotBlank(), gender != null, birthYear != null, heightCm != null, weightKg != null)
    val completedFields: Int get() = answered.count { it }
    val totalFields: Int get() = answered.size
    val isComplete: Boolean get() = completedFields == totalFields
    /** What's still missing, in plain words: "age, height and weight". */
    val missingSummary: String get() {
        val missing = buildList {
            if (name.isBlank()) add("name")
            if (gender == null) add("gender")
            if (birthYear == null) add("age")
            if (heightCm == null) add("height")
            if (weightKg == null) add("weight")
        }
        return when (missing.size) {
            0 -> ""
            1 -> missing[0]
            else -> missing.dropLast(1).joinToString(", ") + " and " + missing.last()
        }
    }
}

data class AppSettings(
    val appearance: AppearanceSettings = AppearanceSettings(),
    val reminders: ReminderSettings = ReminderSettings(),
    val profile: UserProfile = UserProfile(),
    /** False until the first-launch intro and name step are done. */
    val onboarded: Boolean = false,
) {
    val profileName: String get() = profile.name
}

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
        val alarmsEnabled = booleanPreferencesKey("alarms_enabled")
        val snooze = intPreferencesKey("snooze_minutes")
        val repeat = intPreferencesKey("repeat_minutes")
        val maxRepeats = intPreferencesKey("max_repeats")
        val vibrate = booleanPreferencesKey("vibrate")
        val profileName = stringPreferencesKey("profile_name")
        val gender = stringPreferencesKey("profile_gender")
        val birthYear = intPreferencesKey("profile_birth_year")
        val height = intPreferencesKey("profile_height_cm")
        val weight = floatPreferencesKey("profile_weight_kg")
        val onboarded = booleanPreferencesKey("onboarded")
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
                alarmsEnabled = p[Keys.alarmsEnabled] ?: reminderDefaults.alarmsEnabled,
                snoozeMinutes = p[Keys.snooze] ?: reminderDefaults.snoozeMinutes,
                repeatMinutes = p[Keys.repeat] ?: reminderDefaults.repeatMinutes,
                maxRepeats = p[Keys.maxRepeats] ?: reminderDefaults.maxRepeats,
                vibrate = p[Keys.vibrate] ?: reminderDefaults.vibrate,
            ),
            profile = UserProfile(
                name = p[Keys.profileName].orEmpty(),
                gender = p[Keys.gender]?.let { runCatching { enumValueOf<Gender>(it) }.getOrNull() },
                birthYear = p[Keys.birthYear],
                heightCm = p[Keys.height],
                weightKg = p[Keys.weight],
            ),
            // Anyone who already saved a name before onboarding existed skips the intro.
            onboarded = p[Keys.onboarded] ?: !p[Keys.profileName].isNullOrBlank(),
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
            p[Keys.alarmsEnabled] = next.alarmsEnabled
            p[Keys.snooze] = next.snoozeMinutes
            p[Keys.repeat] = next.repeatMinutes
            p[Keys.maxRepeats] = next.maxRepeats
            p[Keys.vibrate] = next.vibrate
        }
    }

    suspend fun setProfileName(name: String) {
        context.dataStore.edit { it[Keys.profileName] = name.trim() }
    }

    suspend fun saveProfile(profile: UserProfile) {
        context.dataStore.edit { p ->
            p[Keys.profileName] = profile.name.trim()
            profile.gender?.let { p[Keys.gender] = it.name } ?: p.remove(Keys.gender)
            profile.birthYear?.let { p[Keys.birthYear] = it } ?: p.remove(Keys.birthYear)
            profile.heightCm?.let { p[Keys.height] = it } ?: p.remove(Keys.height)
            profile.weightKg?.let { p[Keys.weight] = it } ?: p.remove(Keys.weight)
        }
    }

    /** Clears the profile and shows the first-launch intro again. */
    suspend fun resetOnboarding() {
        context.dataStore.edit { p ->
            listOf(Keys.profileName, Keys.gender, Keys.birthYear, Keys.height, Keys.weight).forEach { p.remove(it) }
            p[Keys.onboarded] = false
        }
    }

    suspend fun finishOnboarding(profile: UserProfile) {
        saveProfile(profile)
        context.dataStore.edit { it[Keys.onboarded] = true }
    }
}

private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
    this?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default
