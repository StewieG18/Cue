package com.jhouanese.cue.ui.screens

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhouanese.cue.data.preferences.CueSettings
import com.jhouanese.cue.data.preferences.CueThemeMode
import com.jhouanese.cue.data.repository.TaskRepository
import java.time.LocalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal class SettingsViewModel(
    private val settings: CueSettings,
    private val repository: TaskRepository,
) : ViewModel() {
    val preferences = settings.state
    val categories = repository.categories.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), null,
    )
    private val mutableSaveFailed = MutableStateFlow(false)
    val saveFailed = mutableSaveFailed.asStateFlow()

    fun setTheme(mode: CueThemeMode) = settings.setTheme(mode)

    fun setDefaultReminder(minutes: Long, enabled: Boolean) = settings.setDefaultReminder(minutes, enabled)

    fun addCustomReminder(minutes: Long) = settings.addCustomReminder(minutes)

    fun setDefaultTime(categoryId: Long, time: LocalTime) {
        viewModelScope.launch {
            try {
                mutableSaveFailed.value = !repository.setCategoryDefaultTime(categoryId, time)
            } catch (exception: SQLiteException) {
                Log.e("CueSettings", "Could not save the default time", exception)
                mutableSaveFailed.value = true
            }
        }
    }

    fun clearSaveError() {
        mutableSaveFailed.value = false
    }
}
