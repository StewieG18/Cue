package com.jhouanese.cue.ui.screens

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhouanese.cue.data.local.Category
import com.jhouanese.cue.data.local.TaskListItem
import com.jhouanese.cue.data.repository.TaskRepository
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

data class HomeUiState(
    val overdue: List<TaskListItem> = emptyList(),
    val today: List<TaskListItem> = emptyList(),
    val upcoming: List<TaskListItem> = emptyList(),
    val categories: List<Category> = emptyList(),
    val selectedCategoryId: Long? = null,
    val localDate: LocalDate = LocalDate.now(),
    val zoneId: ZoneId = ZoneId.systemDefault(),
    val isLoading: Boolean = true,
    internal val nextUpdateMillis: Long = Long.MAX_VALUE,
) {
    val isEmpty: Boolean
        get() = overdue.isEmpty() && today.isEmpty() && upcoming.isEmpty()
}

enum class HomeNoticeKind {
    COMPLETED,
    DELETED,
    SAVE_FAILED,
}

class HomeNotice internal constructor(
    val kind: HomeNoticeKind,
    internal val onExpired: (() -> Unit)? = null,
    internal val undo: (suspend () -> Unit)? = null,
) {
    val canUndo: Boolean get() = undo != null
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(private val repository: TaskRepository, timeChanges: Flow<Unit>) : ViewModel() {
    private val notices = MutableStateFlow<List<HomeNotice>>(emptyList())
    val notice = notices.map { it.firstOrNull() }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val categoryFilter = MutableStateFlow<Long?>(null)
    private val mutableCompletions = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val completions = mutableCompletions.asSharedFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        repository.openItems, repository.categories, categoryFilter,
    ) { tasks, categories, requestedCategoryId ->
        val selectedCategoryId = requestedCategoryId?.takeIf { id -> categories.any { it.id == id } }
        val visible = if (selectedCategoryId == null) tasks else tasks.filter { it.categoryId == selectedCategoryId }
        HomeItems(visible, categories, selectedCategoryId)
    }.combine(timeChanges) { items, _ -> items }
        .transformLatest { items ->
            while (true) {
                val state = items.sections(ZonedDateTime.now())
                emit(state)
                delay((state.nextUpdateMillis - System.currentTimeMillis()).coerceAtLeast(1L))
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), HomeUiState())

    fun selectCategory(categoryId: Long?) {
        categoryFilter.value = categoryId
    }

    fun completeTask(taskId: Long) = editTasks {
        val completedAt = System.currentTimeMillis()
        if (repository.completeTask(taskId, completedAt)) {
            mutableCompletions.tryEmit(Unit)
            enqueue(HomeNotice(HomeNoticeKind.COMPLETED) {
                repository.undoCompletion(taskId, completedAt)
            })
        }
    }

    fun deleteTask(taskId: Long) = editTasks {
        val snapshot = repository.deleteTaskWithUndo(taskId) ?: return@editTasks
        enqueue(HomeNotice(
            kind = HomeNoticeKind.DELETED,
            onExpired = { repository.images.discard(snapshot.task.imageName) },
            undo = { repository.restoreTask(snapshot) },
        ))
    }

    fun finishNotice(notice: HomeNotice, undoRequested: Boolean) {
        if (notices.value.firstOrNull() !== notice) return
        notices.value = notices.value.drop(1)
        if (undoRequested) {
            editTasks { notice.undo?.invoke() }
        } else {
            notice.onExpired?.invoke()
        }
    }

    private fun enqueue(notice: HomeNotice) {
        notices.value = notices.value + notice
    }

    private fun editTasks(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (exception: SQLiteException) {
                Log.e("CueHome", "A task change failed", exception)
                enqueue(HomeNotice(HomeNoticeKind.SAVE_FAILED))
            }
        }
    }
}

internal class HomeItems(
    private val tasks: List<TaskListItem>,
    private val categories: List<Category>,
    private val selectedCategoryId: Long?,
) {
    // Room puts undated tasks last. Find both section boundaries without
    // copying the list, including when several tasks share a deadline.
    private fun firstDueAtOrAfter(millis: Long): Int {
        var low = 0
        var high = tasks.size
        while (low < high) {
            val mid = (low + high) ushr 1
            val due = tasks[mid].deadlineMillis
            if (due != null && due < millis) low = mid + 1 else high = mid
        }
        return low
    }

    fun sections(now: ZonedDateTime): HomeUiState {
        val date = now.toLocalDate()
        val tomorrow = date.plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli()
        val start = firstDueAtOrAfter(now.toInstant().toEpochMilli())
        val end = firstDueAtOrAfter(tomorrow)
        return HomeUiState(
            overdue = tasks.subList(0, start),
            today = tasks.subList(start, end),
            upcoming = tasks.subList(end, tasks.size),
            categories = categories,
            selectedCategoryId = selectedCategoryId,
            localDate = date,
            zoneId = now.zone,
            isLoading = false,
            nextUpdateMillis = if (start < end) checkNotNull(tasks[start].deadlineMillis) + 1 else tomorrow,
        )
    }
}
