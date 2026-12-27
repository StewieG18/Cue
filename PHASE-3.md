# Cue · Phase 3 — Home

A **ViewModel** holds the data a screen needs while Android recreates that screen, such as when you rotate the phone. `HomeViewModel` observes Room through the repository, groups open tasks by deadline, and publishes a `StateFlow<HomeUiState>`. Compose reads the latest state to draw Home, and sends user actions back to the ViewModel. Navigation Compose opens Home as Cue’s first destination. [ViewModels with dependencies](https://developer.android.com/topic/libraries/architecture/viewmodel/viewmodel-factories), [Navigation with Compose](https://developer.android.com/develop/ui/compose/navigation)

## Files to add or edit

In Android Studio, switch the left panel to **Project** view. Each path below starts at the Cue project root.

| Path | Change |
| --- | --- |
| `app/src/main/java/com/jhouanese/cue/MainActivity.kt` | Open the navigation host inside the Cue theme. |
| `app/src/main/java/com/jhouanese/cue/data/local/TaskDao.kt` | Add the queries used to complete, undo completion, and save a copy of a task before deleting it. |
| `app/src/main/java/com/jhouanese/cue/data/repository/TaskRepository.kt` | Apply task changes and restore deleted rows in a Room transaction. |
| `app/src/main/java/com/jhouanese/cue/data/local/TaskSnapshot.kt` | Add the data class that holds a task and its related rows for Undo. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/HomeViewModel.kt` | Add Home state, time checks, and task actions. |
| `app/src/main/java/com/jhouanese/cue/ui/components/TaskRow.kt` | Add the checkbox, category chip, deadline, priority, and swipe gestures. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/HomeScreen.kt` | Add the task list, empty state, snackbar, and Add task sheet. |
| `app/src/main/java/com/jhouanese/cue/ui/navigation/CueNavHost.kt` | Add Home as the first destination and create its ViewModel with the repository. |
| `app/src/main/res/values/home_strings.xml` | Add the labels Home displays. |
| `app/src/debug/AndroidManifest.xml` | Make the database checker an internal screen so Run opens Cue Home. |
| `app/src/debug/java/com/jhouanese/cue/DatabaseCheckActivity.kt` | Add buttons for inserting deadline examples and opening Cue Home. |
| `app/src/debug/res/values/database_check_strings.xml` | Add the button labels. |
| `app/src/debug/java/com/jhouanese/cue/ui/components/DatabaseCheckButton.kt` | Open the checker from the debug Home toolbar. |
| `app/src/release/java/com/jhouanese/cue/ui/components/DatabaseCheckButton.kt` | Supply an empty toolbar slot in release builds. |

This phase uses the Compose, Navigation, Lifecycle, and Room dependencies already in the project. It needs no new Android permissions or database migration.

## How Home works

- **Overdue** shows unfinished tasks whose deadline has passed and uses a red accent. **Today** shows unfinished tasks due from now up to local midnight. **Upcoming** shows unfinished tasks due after that, with tasks that have no deadline at the end. The Home clock checks once per second while the UI observes it, so a task moves when its deadline passes even if Room has no new writes.
- A right swipe or a tap on the checkbox marks a task complete. A left swipe deletes it. Either action produces a snackbar with **Undo**. Room transactions let Cue restore a deleted task together with its reminders and subtasks in one operation.
- The task row uses the Material 3 `onDismiss` callback for swipes. The older `confirmValueChange` overload is deprecated. The Add task sheet uses the experimental Material 3 sheet API through `@OptIn`. The form fields and saving are the next phase. [Swipe-to-dismiss API](https://developer.android.com/reference/kotlin/androidx/compose/material3/SwipeToDismissBox.composable), [Material 3 bottom sheets](https://developer.android.com/develop/ui/compose/components/bottom-sheets)

## Edit the existing files

### `app/src/main/java/com/jhouanese/cue/MainActivity.kt`

Remove these imports that were used by the blank screen.

```kotlin
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
```

Add these imports.

```kotlin
import com.jhouanese.cue.data.local.AppDatabase
import com.jhouanese.cue.data.repository.TaskRepository
import com.jhouanese.cue.ui.navigation.CueNavHost
```

Add this property immediately inside `MainActivity`, before `onCreate`. It uses the application’s existing Room instance.

```kotlin
    private val repository by lazy { TaskRepository(AppDatabase.getInstance(applicationContext)) }
```

Inside `CueTheme` in `onCreate`, replace the empty `Surface` call with this line.

```kotlin
                CueNavHost(repository)
```

### `app/src/main/java/com/jhouanese/cue/data/local/TaskDao.kt`

Insert these three methods immediately before `@Insert` on `insert(task: Task)`. The annotation imports are already present.

```kotlin
    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :taskId")
    suspend fun findSnapshot(taskId: Long): TaskSnapshot?

    @Query("UPDATE tasks SET isDone = 1, completedAt = :completedAt WHERE id = :taskId AND isDone = 0")
    suspend fun markDone(taskId: Long, completedAt: Long): Int

    @Query(
        """
        UPDATE tasks SET isDone = 0, completedAt = NULL
        WHERE id = :taskId AND isDone = 1 AND completedAt = :completedAt
        """,
    )
    suspend fun undoCompletion(taskId: Long, completedAt: Long)

```

### `app/src/main/java/com/jhouanese/cue/data/repository/TaskRepository.kt`

Add the two imports below. Then change the constructor line to `class TaskRepository(private val database: AppDatabase) {` so the new methods can use Room transactions.

```kotlin
import androidx.room.withTransaction
import com.jhouanese.cue.data.local.TaskSnapshot
```

Add this method immediately after `addTask`. The debug screen uses it to save the four examples together.

```kotlin
    suspend fun addTasks(tasks: List<Task>) {
        database.withTransaction {
            tasks.forEach { taskDao.insert(it) }
        }
    }
```

Add these methods immediately after `deleteTask` and before `tomorrowStartMillis`.

```kotlin
    suspend fun completeTask(taskId: Long, completedAt: Long): Boolean {
        return taskDao.markDone(taskId, completedAt) > 0
    }

    suspend fun undoCompletion(taskId: Long, completedAt: Long) {
        taskDao.undoCompletion(taskId, completedAt)
    }

    suspend fun deleteTaskWithUndo(taskId: Long): TaskSnapshot? {
        return database.withTransaction {
            val snapshot = taskDao.findSnapshot(taskId) ?: return@withTransaction null
            taskDao.delete(snapshot.task)
            snapshot
        }
    }

    suspend fun restoreTask(snapshot: TaskSnapshot) {
        database.withTransaction {
            taskDao.insert(snapshot.task)
            val reminderDao = database.reminderDao()
            val subtaskDao = database.subtaskDao()
            snapshot.reminders.forEach { reminderDao.insert(it) }
            snapshot.subtasks.forEach { subtaskDao.insert(it) }
        }
    }
```

### `app/src/debug/res/values/database_check_strings.xml`

Add this line immediately after `database_check_label`.

```xml
    <string name="database_check_action">Database check</string>
```

Add these lines immediately after `database_check_add`.

```xml
    <string name="database_check_add_deadline_examples">Add deadline examples</string>
    <string name="database_check_open_home">Open Cue Home</string>
```

### `app/src/debug/AndroidManifest.xml`

Inside `<application>`, replace just the activity entry for `.DatabaseCheckActivity` with this one. The main manifest provides Cue’s launcher entry.

```xml
        <activity
            android:name=".DatabaseCheckActivity"
            android:exported="false"
            android:label="@string/database_check_label" />
```

### `app/src/debug/java/com/jhouanese/cue/DatabaseCheckActivity.kt`

Add these imports.

```kotlin
import android.content.Intent
import androidx.compose.material3.OutlinedButton
import com.jhouanese.cue.data.local.Priority
import java.time.ZonedDateTime
```

In `DatabaseCheckActivity.onCreate`, replace `DatabaseCheckScreen(repository)` inside the `Surface` with this call.

```kotlin
                    DatabaseCheckScreen(
                        repository = repository,
                        onOpenHome = {
                            startActivity(
                                Intent(this, MainActivity::class.java).addFlags(
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                                ),
                            )
                            finish()
                        },
                    )
```

Update the declaration directly after `@Composable` to accept the Home button's click handler.

```kotlin
private fun DatabaseCheckScreen(repository: TaskRepository, onOpenHome: () -> Unit) {
```

Inside `DatabaseCheckScreen`, insert the following local function after `var saveFailed` and before `LazyColumn`. Both debug buttons use it to save examples and report write errors.

```kotlin
    fun saveExamples(action: suspend (Long) -> Unit) {
        val categoryId = sampleCategory?.id ?: return
        if (saving) return
        saving = true
        saveFailed = false
        coroutineScope.launch {
            try {
                action(categoryId)
            } catch (exception: SQLiteException) {
                Log.e("CueDatabaseCheck", "Saving the sample tasks failed", exception)
                saveFailed = true
            } finally {
                saving = false
            }
        }
    }
```

In the existing **Add sample task** button, replace just its `onClick` argument with this block.

```kotlin
                onClick = {
                    saveExamples { categoryId ->
                        val nowMillis = System.currentTimeMillis()
                        repository.addTask(
                            Task(
                                title = sampleTitle,
                                categoryId = categoryId,
                                deadlineMillis = nowMillis + Duration.ofHours(1).toMillis(),
                                createdAt = nowMillis,
                            ),
                        )
                    }
                },
```

Inside `LazyColumn`, insert these two items immediately after the item containing **Add sample task** and before `if (saveFailed)`.

```kotlin
        item {
            Button(
                enabled = sampleCategory != null && !saving,
                onClick = {
                    saveExamples { generalId ->
                        val schoolId = categories.firstOrNull { it.name == "School" }?.id ?: generalId
                        val meetingId = categories.firstOrNull { it.name == "Meeting" }?.id ?: generalId
                        repository.addTasks(deadlineExamples(generalId, schoolId, meetingId))
                    }
                },
            ) {
                Text(stringResource(R.string.database_check_add_deadline_examples))
            }
        }
        item {
            OutlinedButton(onClick = onOpenHome, enabled = !saving) {
                Text(stringResource(R.string.database_check_open_home))
            }
        }
```

Append this function after the closing brace of `DatabaseCheckScreen`. It picks deadlines relative to when you press the button.

```kotlin
private fun deadlineExamples(generalId: Long, schoolId: Long, meetingId: Long): List<Task> {
    val now = ZonedDateTime.now()
    val nowMillis = now.toInstant().toEpochMilli()
    val tomorrow = now.toLocalDate().plusDays(1)
    val tomorrowStartMillis = tomorrow.atStartOfDay(now.zone).toInstant().toEpochMilli()
    val todayDeadline = nowMillis + (tomorrowStartMillis - nowMillis) / 2
    val tomorrowDeadline = tomorrow.atTime(9, 0).atZone(now.zone).toInstant().toEpochMilli()

    return listOf(
        Task(
            title = "Review lecture notes",
            categoryId = schoolId,
            deadlineMillis = now.minusHours(1).toInstant().toEpochMilli(),
            priority = Priority.HIGH,
            createdAt = nowMillis,
        ),
        Task(
            title = "Submit worksheet",
            categoryId = schoolId,
            deadlineMillis = todayDeadline,
            createdAt = nowMillis,
        ),
        Task(
            title = "Prepare for the meeting",
            categoryId = meetingId,
            deadlineMillis = tomorrowDeadline,
            createdAt = nowMillis,
        ),
        Task(
            title = "Outline a project",
            categoryId = generalId,
            priority = Priority.LOW,
            createdAt = nowMillis,
        ),
    )
}
```

## Complete source for the new files

### `app/src/main/java/com/jhouanese/cue/data/local/TaskSnapshot.kt`

```kotlin
package com.jhouanese.cue.data.local

import androidx.room.Embedded
import androidx.room.Relation

data class TaskSnapshot(
    @Embedded val task: Task,
    @Relation(parentColumn = "id", entityColumn = "taskId")
    val reminders: List<Reminder>,
    @Relation(parentColumn = "id", entityColumn = "taskId")
    val subtasks: List<Subtask>,
)
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/HomeViewModel.kt`

```kotlin
package com.jhouanese.cue.ui.screens

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhouanese.cue.data.local.TaskWithCategory
import com.jhouanese.cue.data.repository.TaskRepository
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val overdue: List<TaskWithCategory> = emptyList(),
    val today: List<TaskWithCategory> = emptyList(),
    val upcoming: List<TaskWithCategory> = emptyList(),
    val localDate: LocalDate = LocalDate.now(),
    val zoneId: ZoneId = ZoneId.systemDefault(),
    val isLoading: Boolean = true,
    val notice: HomeNotice? = null,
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
    internal val undo: (suspend () -> Unit)? = null,
) {
    val canUndo: Boolean get() = undo != null
}

class HomeViewModel(private val repository: TaskRepository) : ViewModel() {
    private val notices = MutableStateFlow<List<HomeNotice>>(emptyList())

    private val clock = flow {
        while (true) {
            emit(ZonedDateTime.now())
            delay(1_000L)
        }
    }

    val uiState: StateFlow<HomeUiState> = combine(repository.tasks, clock, notices) {
            tasks, now, queuedNotices ->
        val overdue = mutableListOf<TaskWithCategory>()
        val today = mutableListOf<TaskWithCategory>()
        val upcoming = mutableListOf<TaskWithCategory>()
        val localDate = now.toLocalDate()
        val nowMillis = now.toInstant().toEpochMilli()
        val tomorrowMillis = localDate.plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli()

        for (item in tasks) {
            if (item.task.isDone) continue
            val deadline = item.task.deadlineMillis
            when {
                deadline == null -> upcoming.add(item)
                deadline < nowMillis -> overdue.add(item)
                deadline < tomorrowMillis -> today.add(item)
                else -> upcoming.add(item)
            }
        }

        HomeUiState(
            overdue = overdue,
            today = today,
            upcoming = upcoming,
            localDate = localDate,
            zoneId = now.zone,
            isLoading = false,
            notice = queuedNotices.firstOrNull(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), HomeUiState())

    fun completeTask(taskId: Long) = editTasks {
        val completedAt = System.currentTimeMillis()
        if (repository.completeTask(taskId, completedAt)) {
            enqueue(HomeNotice(HomeNoticeKind.COMPLETED) {
                repository.undoCompletion(taskId, completedAt)
            })
        }
    }

    fun deleteTask(taskId: Long) = editTasks {
        val snapshot = repository.deleteTaskWithUndo(taskId) ?: return@editTasks
        enqueue(HomeNotice(HomeNoticeKind.DELETED) { repository.restoreTask(snapshot) })
    }

    fun finishNotice(notice: HomeNotice, undoRequested: Boolean) {
        if (notices.value.firstOrNull() !== notice) return
        notices.value = notices.value.drop(1)
        if (undoRequested) {
            editTasks { notice.undo?.invoke() }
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
```

### `app/src/main/java/com/jhouanese/cue/ui/components/TaskRow.kt`

```kotlin
package com.jhouanese.cue.ui.components

import android.graphics.Color as AndroidColor
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.Category
import com.jhouanese.cue.data.local.Priority
import com.jhouanese.cue.data.local.TaskWithCategory
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date
import java.util.TimeZone
import kotlinx.coroutines.launch

@Composable
fun TaskRow(
    item: TaskWithCategory,
    localDate: LocalDate,
    zoneId: ZoneId,
    isOverdue: Boolean,
    onComplete: () -> Unit,
    onDelete: () -> Unit,
) {
    val task = item.task
    val colors = MaterialTheme.colorScheme
    val completeLabel = stringResource(R.string.home_complete_named_task, task.title)
    val deleteLabel = stringResource(R.string.home_delete_named_task, task.title)
    val swipeScope = rememberCoroutineScope()
    val swipeState = remember {
        SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled) { distance -> distance * 0.5f }
    }

    SwipeToDismissBox(
        state = swipeState,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .semantics {
                customActions = listOf(CustomAccessibilityAction(deleteLabel) {
                    onDelete()
                    true
                })
            },
        backgroundContent = {
            val direction = swipeState.dismissDirection
            if (direction != SwipeToDismissBoxValue.Settled) {
                val isDelete = direction == SwipeToDismissBoxValue.EndToStart
                Box(
                    modifier = Modifier.fillMaxSize()
                        .background(if (isDelete) colors.errorContainer else colors.secondaryContainer)
                        .padding(horizontal = 20.dp),
                    contentAlignment = if (isDelete) Alignment.CenterEnd else Alignment.CenterStart,
                ) {
                    Text(
                        text = stringResource(if (isDelete) R.string.home_delete else R.string.home_complete),
                        color = if (isDelete) colors.onErrorContainer else colors.onSecondaryContainer,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        },
        onDismiss = { direction ->
            when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> onComplete()
                SwipeToDismissBoxValue.EndToStart -> onDelete()
                SwipeToDismissBoxValue.Settled -> Unit
            }
            swipeScope.launch { swipeState.snapTo(SwipeToDismissBoxValue.Settled) }
        },
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colors.surfaceContainerLow,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp, end = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Checkbox(
                    checked = task.isDone,
                    onCheckedChange = { onComplete() },
                    modifier = Modifier.semantics { contentDescription = completeLabel },
                )
                Column(
                    modifier = Modifier.weight(1f).padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(task.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = deadlineLabel(task.deadlineMillis, localDate, zoneId),
                        color = if (isOverdue) colors.error else colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        CategoryChip(item.category)
                        val priorityLabel = when (task.priority) {
                            Priority.LOW -> R.string.home_priority_low
                            Priority.MEDIUM -> R.string.home_priority_medium
                            Priority.HIGH -> R.string.home_priority_high
                        }
                        Text(
                            text = stringResource(priorityLabel),
                            color = if (task.priority == Priority.HIGH) colors.error else colors.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(category: Category) {
    val colors = MaterialTheme.colorScheme
    val categoryColor = remember(category.colorHex) {
        runCatching { Color(AndroidColor.parseColor(category.colorHex)) }.getOrNull()
    } ?: colors.primary

    Surface(shape = CircleShape, color = colors.surfaceContainerHighest) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(8.dp).background(categoryColor, CircleShape))
            Text(category.name, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun deadlineLabel(deadlineMillis: Long?, localDate: LocalDate, zoneId: ZoneId): String {
    if (deadlineMillis == null) return stringResource(R.string.home_no_deadline)

    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val deadlineDate = Instant.ofEpochMilli(deadlineMillis).atZone(zoneId).toLocalDate()
    val date = when (deadlineDate) {
        localDate -> stringResource(R.string.home_today)
        localDate.plusDays(1) -> stringResource(R.string.home_tomorrow)
        else -> deadlineDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    }
    val timeFormat = DateFormat.getTimeFormat(context).apply {
        timeZone = TimeZone.getTimeZone(zoneId)
    }
    return stringResource(R.string.home_deadline, date, timeFormat.format(Date(deadlineMillis)))
}
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/HomeScreen.kt`

```kotlin
package com.jhouanese.cue.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.TaskWithCategory
import com.jhouanese.cue.ui.components.DatabaseCheckButton
import com.jhouanese.cue.ui.components.TaskRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: HomeViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    var addSheetOpen by rememberSaveable { mutableStateOf(false) }
    val addTaskLabel = stringResource(R.string.home_add_task)

    val notice = state.notice
    if (notice != null) {
        val message = stringResource(when (notice.kind) {
            HomeNoticeKind.COMPLETED -> R.string.home_task_completed
            HomeNoticeKind.DELETED -> R.string.home_task_deleted
            HomeNoticeKind.SAVE_FAILED -> R.string.home_save_failed
        })
        val undoLabel = if (notice.canUndo) stringResource(R.string.home_undo) else null
        LaunchedEffect(notice) {
            val result = snackbarHost.showSnackbar(
                message = message,
                actionLabel = undoLabel,
                withDismissAction = notice.canUndo,
                duration = if (notice.canUndo) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            viewModel.finishNotice(notice, result == SnackbarResult.ActionPerformed)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = { DatabaseCheckButton() },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { addSheetOpen = true }) {
                Text(
                    text = "+",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = addTaskLabel },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        val contentModifier = Modifier.fillMaxSize().padding(padding)
        when {
            state.isLoading -> Box(contentModifier, contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            state.isEmpty -> Column(
                modifier = contentModifier.padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            ) {
                Text(
                    text = stringResource(R.string.home_empty_title),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.home_empty_body),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            else -> LazyColumn(
                modifier = contentModifier,
                contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                taskSection(R.string.home_overdue, state.overdue, state, viewModel, isOverdue = true)
                taskSection(R.string.home_today, state.today, state, viewModel)
                taskSection(R.string.home_upcoming, state.upcoming, state, viewModel)
            }
        }
    }

    if (addSheetOpen) {
        AddTaskSheet(onDismiss = { addSheetOpen = false })
    }
}

private fun LazyListScope.taskSection(
    title: Int,
    tasks: List<TaskWithCategory>,
    state: HomeUiState,
    viewModel: HomeViewModel,
    isOverdue: Boolean = false,
) {
    if (tasks.isEmpty()) return
    item(key = "section-$title") {
        Text(
            text = stringResource(title),
            modifier = Modifier.padding(top = 8.dp).semantics { heading() },
            color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleLarge,
        )
    }
    items(tasks, key = { it.task.id }) { item ->
        TaskRow(
            item = item,
            localDate = state.localDate,
            zoneId = state.zoneId,
            isOverdue = isOverdue,
            onComplete = { viewModel.completeTask(item.task.id) },
            onDelete = { viewModel.deleteTask(item.task.id) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTaskSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.home_add_task), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.home_add_task_phase_four))
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.home_close))
            }
        }
    }
}
```

### `app/src/main/java/com/jhouanese/cue/ui/navigation/CueNavHost.kt`

```kotlin
package com.jhouanese.cue.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.jhouanese.cue.data.repository.TaskRepository
import com.jhouanese.cue.ui.screens.HomeScreen
import com.jhouanese.cue.ui.screens.HomeViewModel

@Composable
fun CueNavHost(repository: TaskRepository) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            val homeViewModel: HomeViewModel = viewModel { HomeViewModel(repository) }
            HomeScreen(homeViewModel)
        }
    }
}
```

### `app/src/main/res/values/home_strings.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="home_overdue">Overdue</string>
    <string name="home_today">Today</string>
    <string name="home_tomorrow">Tomorrow</string>
    <string name="home_upcoming">Upcoming</string>
    <string name="home_no_deadline">No deadline</string>
    <string name="home_deadline">%1$s %2$s</string>
    <string name="home_priority_low">Low priority</string>
    <string name="home_priority_medium">Medium priority</string>
    <string name="home_priority_high">High priority</string>
    <string name="home_complete">Complete</string>
    <string name="home_delete">Delete</string>
    <string name="home_complete_named_task">Complete %1$s</string>
    <string name="home_delete_named_task">Delete %1$s</string>
    <string name="home_task_completed">Task completed</string>
    <string name="home_task_deleted">Task deleted</string>
    <string name="home_save_failed">Couldn’t update the task. Try again.</string>
    <string name="home_undo">Undo</string>
    <string name="home_empty_title">You’re all caught up</string>
    <string name="home_empty_body">Tap + to add a task.</string>
    <string name="home_add_task">Add task</string>
    <string name="home_add_task_phase_four">Task entry arrives in Phase 4.</string>
    <string name="home_close">Close</string>
</resources>
```

### `app/src/debug/java/com/jhouanese/cue/ui/components/DatabaseCheckButton.kt`

```kotlin
package com.jhouanese.cue.ui.components

import android.content.Intent
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.jhouanese.cue.DatabaseCheckActivity
import com.jhouanese.cue.R

@Composable
internal fun DatabaseCheckButton() {
    val context = LocalContext.current
    TextButton(onClick = {
        context.startActivity(Intent(context, DatabaseCheckActivity::class.java))
    }) {
        Text(stringResource(R.string.database_check_action))
    }
}
```

### `app/src/release/java/com/jhouanese/cue/ui/components/DatabaseCheckButton.kt`

```kotlin
package com.jhouanese.cue.ui.components

import androidx.compose.runtime.Composable

@Composable
internal fun DatabaseCheckButton() = Unit
```

## Update an installed Phase 3 project

For a project that already has the Home screen, apply the debug manifest and label edits above and create the two `DatabaseCheckButton.kt` files at their exact paths. In `HomeScreen.kt`, add the following import and replace just the `topBar` argument in `HomeScreen`’s `Scaffold`.

```kotlin
import com.jhouanese.cue.ui.components.DatabaseCheckButton
```

```kotlin
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = { DatabaseCheckButton() },
            )
        },
```

## Run the Phase 3 check

1. Run the **app** debug build. Android Studio opens **Cue** on Home. Your saved examples appear there.
2. To add examples, tap **Database check** in the top bar, tap **Add deadline examples** once, and tap **Open Cue Home**. Each tap on **Add deadline examples** adds another set to the local database.
3. Check the three sections below. Scroll if your screen is small.

| Section | Examples |
| --- | --- |
| Overdue | **Review lecture notes** with a red deadline |
| Today | **Submit worksheet** with a Today deadline |
| Upcoming | **Prepare for the meeting** and **Outline a project** with No deadline |

- [ ] Each row shows a checkbox, title, category chip, deadline, and priority.
- [ ] Swipe a row right. It disappears and **Undo** in the snackbar brings it back.
- [ ] Swipe a row left and tap **Undo**. That row returns as well.
- [ ] Tap a checkbox to complete a task. When no open tasks remain, Cue shows **You’re all caught up**.
- [ ] Tap **+** to open **Add task**, then tap **Close** to return to Home.

Reply **done** when those checks pass, or paste the first error from **Build** or **Logcat**.
