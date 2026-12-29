package com.jhouanese.cue.ui.screens

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.Category
import com.jhouanese.cue.data.local.Reminder
import com.jhouanese.cue.data.local.Subtask
import com.jhouanese.cue.data.local.TaskWithCategory
import com.jhouanese.cue.data.preferences.CueSettings
import com.jhouanese.cue.data.repository.TaskEditResult
import com.jhouanese.cue.data.repository.TaskRepository
import com.jhouanese.cue.domain.model.DraftSubtask
import com.jhouanese.cue.domain.model.TaskDetailsDraft
import com.jhouanese.cue.domain.util.selectedReminderTimings
import java.io.Serializable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal data class TaskDetailsState(
    val task: TaskWithCategory?,
    val categories: List<Category>,
    val subtasks: List<Subtask>,
    val reminders: List<Reminder>,
    val isEditing: Boolean,
)

internal data class TaskEditSession(
    val original: TaskDetailsDraft,
    val draft: TaskDetailsDraft = original,
    val subtaskTitle: String = "",
) : Serializable {
    val hasChanges: Boolean get() = original != draft || subtaskTitle.isNotEmpty()
}

internal class TaskDetailsViewModel(
    private val repository: TaskRepository,
    private val taskId: Long,
    settings: CueSettings,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    val defaults = settings.state
    private val mutableCompletions = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val completions = mutableCompletions.asSharedFlow()
    val editSession = savedState.getStateFlow<TaskEditSession?>(EDIT_SESSION, null)

    val state = combine(
        repository.observeTask(taskId),
        repository.categories,
        repository.observeSubtasks(taskId),
        repository.observeReminders(taskId),
        editSession.map { it != null }.distinctUntilChanged(),
        ::TaskDetailsState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    private val mutableBusy = MutableStateFlow(false)
    val busy = mutableBusy.asStateFlow()

    private val mutableMessage = MutableStateFlow<Int?>(null)
    val message = mutableMessage.asStateFlow()

    private val mutableDeleted = MutableStateFlow(false)
    val deleted = mutableDeleted.asStateFlow()

    fun startEditing() {
        val details = state.value ?: return
        val task = details.task?.task ?: return
        if (mutableBusy.value || editSession.value != null) return
        val draft = TaskDetailsDraft(
            title = task.title,
            notes = task.notes,
            imageName = task.imageName,
            categoryId = task.categoryId,
            priority = task.priority,
            deadlineMillis = task.deadlineMillis,
            isDone = task.isDone,
            reminderMinutes = task.deadlineMillis?.let { selectedReminderTimings(it, details.reminders) }
                ?: defaults.value.defaultReminders,
            subtasks = details.subtasks.map { DraftSubtask(it.id, it.title, it.isDone) },
        )
        savedState[EDIT_SESSION] = TaskEditSession(draft)
    }

    fun changeDraft(change: TaskDetailsDraft.() -> TaskDetailsDraft) {
        val session = editSession.value ?: return
        if (!mutableBusy.value) savedState[EDIT_SESSION] = session.copy(draft = session.draft.change())
    }

    fun discardDraft() {
        if (mutableBusy.value) return
        val session = editSession.value ?: return
        if (session.draft.imageName != session.original.imageName) repository.images.discard(session.draft.imageName)
        savedState[EDIT_SESSION] = null
    }

    fun changeImage(name: String?) {
        val session = editSession.value
        if (session == null || mutableBusy.value) {
            // A delayed picker result can arrive after the editor was closed.
            if (name != session?.draft?.imageName) repository.images.discard(name)
            return
        }
        if (name == session.draft.imageName) return
        if (session.draft.imageName != session.original.imageName) repository.images.discard(session.draft.imageName)
        changeDraft { copy(imageName = name) }
    }

    fun save() {
        val session = editSession.value ?: return
        if (session.draft.title.isBlank() || mutableBusy.value) return
        addSubtask()
        persistDraft()
    }

    private fun persistDraft() = write {
        val session = editSession.value ?: return@write
        val result = if (session.original == session.draft) TaskEditResult.SAVED
            else repository.saveTaskDetails(taskId, session.original, session.draft)
        if (result == TaskEditResult.SAVED || result == TaskEditResult.COMPLETED) {
            savedState[EDIT_SESSION] = null
        }
        if (result == TaskEditResult.COMPLETED) mutableCompletions.tryEmit(Unit)
        mutableMessage.value = when (result) {
            TaskEditResult.SAVED -> R.string.details_saved
            TaskEditResult.COMPLETED -> R.string.home_task_completed
            TaskEditResult.DEADLINE_PASSED -> R.string.add_task_past_deadline
            TaskEditResult.MISSING -> R.string.reminder_task_unavailable
            TaskEditResult.CATEGORY_MISSING -> R.string.details_category_missing
        }
    }

    fun deleteTask() = write {
        repository.deletePermanently(taskId)
        mutableDeleted.value = true
    }

    fun changeSubtaskTitle(title: String) {
        val session = editSession.value ?: return
        if (!mutableBusy.value) savedState[EDIT_SESSION] = session.copy(subtaskTitle = title)
    }

    fun addSubtask() {
        val session = editSession.value ?: return
        val title = session.subtaskTitle.trim()
        if (title.isEmpty() || mutableBusy.value) return
        val id = minOf(0L, session.draft.subtasks.minOfOrNull { it.id } ?: 0L) - 1
        val draft = session.draft.copy(subtasks = session.draft.subtasks + DraftSubtask(id, title, false))
        savedState[EDIT_SESSION] = session.copy(draft = draft, subtaskTitle = "")
    }

    fun checkSubtask(subtask: Subtask, checked: Boolean) = write {
        repository.updateSubtask(subtask.copy(isDone = checked))
    }

    fun clearMessage() {
        mutableMessage.value = null
    }

    private fun write(action: suspend () -> Unit) {
        if (mutableBusy.value) return
        mutableBusy.value = true
        viewModelScope.launch {
            try {
                action()
            } catch (exception: SQLiteException) {
                Log.e("CueDetails", "Could not save the task change", exception)
                mutableMessage.value = R.string.home_save_failed
            } finally {
                mutableBusy.value = false
            }
        }
    }

    private companion object {
        const val EDIT_SESSION = "task_edit_session"
    }
}
