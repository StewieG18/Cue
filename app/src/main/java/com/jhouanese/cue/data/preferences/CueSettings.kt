package com.jhouanese.cue.data.preferences

import android.content.SharedPreferences
import androidx.core.content.edit
import com.jhouanese.cue.domain.util.ReminderTiming
import com.jhouanese.cue.domain.util.MAX_REMINDER_MINUTES
import com.jhouanese.cue.domain.util.presetReminderMinutes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

enum class CueThemeMode {
    SYSTEM, LIGHT, DARK,
}

internal data class CuePreferences(
    val theme: CueThemeMode,
    val defaultReminders: List<Long>,
    val customReminders: List<Long> = emptyList(),
)

internal class CueSettings(
    private val preferences: SharedPreferences,
    private val onThemeChanged: () -> Unit,
) {
    private val current = MutableStateFlow(read())
    val state = current.asStateFlow()
    val theme = state.map { it.theme }.distinctUntilChanged()

    fun setTheme(theme: CueThemeMode) {
        if (current.value.theme == theme) return
        preferences.edit { putString(THEME, theme.name) }
        current.update { it.copy(theme = theme) }
        onThemeChanged()
    }

    fun setDefaultReminder(minutes: Long, enabled: Boolean) {
        val state = current.value
        val choices = state.defaultReminders.toMutableSet()
        if (enabled) choices.add(minutes) else choices.remove(minutes)
        saveReminders(state.copy(defaultReminders = choices.sortedDescending()))
    }

    fun addCustomReminder(minutes: Long) {
        val state = current.value
        if (minutes !in 1..MAX_REMINDER_MINUTES ||
            minutes in presetReminderMinutes || minutes in state.customReminders
        ) return
        saveReminders(
            state.copy(
                defaultReminders = (state.defaultReminders + minutes).sortedDescending(),
                customReminders = (state.customReminders + minutes).sortedDescending(),
            ),
        )
    }

    private fun saveReminders(state: CuePreferences) {
        preferences.edit {
            putStringSet(REMINDERS, state.defaultReminders.map { minutes ->
                ReminderTiming.entries.firstOrNull { it.minutesBefore == minutes }?.name ?: minutes.toString()
            }.toSet())
            putStringSet(CUSTOM_REMINDERS, state.customReminders.map(Long::toString).toSet())
        }
        current.value = state
    }

    private fun read(): CuePreferences {
        val theme = preferences.getString(THEME, null)
        val reminders = preferences.getStringSet(REMINDERS, null)
        val custom = preferences.getStringSet(CUSTOM_REMINDERS, emptySet()).orEmpty()
            .mapNotNull(String::toLongOrNull)
            .filter { it in 1..MAX_REMINDER_MINUTES && it !in presetReminderMinutes }
            .sortedDescending()
        return CuePreferences(
            theme = CueThemeMode.entries.firstOrNull { it.name == theme } ?: CueThemeMode.SYSTEM,
            defaultReminders = reminders?.mapNotNull { key ->
                ReminderTiming.entries.firstOrNull { it.name == key }?.minutesBefore
                    ?: key.toLongOrNull()?.takeIf { it in custom }
            }?.distinct()?.sortedDescending() ?: presetReminderMinutes,
            customReminders = custom,
        )
    }

    private companion object {
        const val THEME = "theme"
        const val REMINDERS = "default_reminders"
        const val CUSTOM_REMINDERS = "custom_reminders"
    }
}
