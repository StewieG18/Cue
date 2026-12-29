package com.jhouanese.cue.ui.screens

import android.content.SharedPreferences
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhouanese.cue.data.local.Priority
import com.jhouanese.cue.data.local.Task
import com.jhouanese.cue.data.preferences.CueSettings
import com.jhouanese.cue.data.repository.TaskRepository
import com.jhouanese.cue.domain.util.reminderTriggerMillis
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class AddTaskSaveState {
    IDLE,
    SAVING,
    SAVED,
    DEADLINE_PASSED,
    FAILED,
}

class AddTaskViewModel internal constructor(
    private val repository: TaskRepository,
    private val preferences: SharedPreferences,
    settings: CueSettings,
) : ViewModel() {
    internal val defaults = settings.state

    private val mutableSaveState = MutableStateFlow(AddTaskSaveState.IDLE)
    val saveState = mutableSaveState.asStateFlow()

    val lastUsedCategoryId: Long
        get() = preferences.getLong(LAST_USED_CATEGORY, 0L)

    fun save(
        title: String,
        categoryId: Long,
        deadlineMillis: Long?,
        priority: Priority,
        reminderChoices: List<Long>,
        imageName: String?,
    ) {
        val currentState = mutableSaveState.value
        if (currentState == AddTaskSaveState.SAVING || currentState == AddTaskSaveState.SAVED) return

        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) return

        val nowMillis = System.currentTimeMillis()
        if (deadlineMillis != null && deadlineMillis < nowMillis) {
            mutableSaveState.value = AddTaskSaveState.DEADLINE_PASSED
            return
        }

        val triggers = if (deadlineMillis == null) emptyList() else reminderChoices
            .map { it.reminderTriggerMillis(deadlineMillis) }
            .filter { it > nowMillis }

        mutableSaveState.value = AddTaskSaveState.SAVING
        viewModelScope.launch {
            try {
                repository.addTaskWithReminders(
                    task = Task(
                        title = trimmedTitle,
                        imageName = imageName,
                        categoryId = categoryId,
                        deadlineMillis = deadlineMillis,
                        priority = priority,
                        createdAt = nowMillis,
                    ),
                    triggerTimesMillis = triggers,
                )
                preferences.edit { putLong(LAST_USED_CATEGORY, categoryId) }
                mutableSaveState.value = AddTaskSaveState.SAVED
            } catch (exception: SQLiteException) {
                Log.e("CueAddTask", "Saving the task failed", exception)
                mutableSaveState.value = AddTaskSaveState.FAILED
            }
        }
    }

    fun resetSaveResult() {
        if (mutableSaveState.value != AddTaskSaveState.SAVING) {
            mutableSaveState.value = AddTaskSaveState.IDLE
        }
    }

    private companion object {
        const val LAST_USED_CATEGORY = "last_used_category_id"
    }
}
