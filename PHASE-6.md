# Cue · Phase 6 — Task details and categories

Tap a task on Home to open **Task details**. You can change the title, notes, category, priority, deadline, and reminder choices, then tap **Save changes**. The completion checkbox and subtask actions save immediately. The **Reminders** section lists the dates and times currently stored for the task. Tapping a reminder notification opens the same editor.

On Home, tap **⋮ → Categories**. Tap **Add category** to choose a name, color, and icon, or tap an existing category to edit it. A new category starts with a 6:00 PM default time. Set an optional meeting weekday to get a matching quick-pick chip in Add task. Swipe the Home filters horizontally to reach more categories.

When a category contains tasks, Cue asks you to move them to another category or delete them. Moving keeps each task’s subtasks and alarms. Deleting removes its saved tasks, subtasks, and reminders and cancels the affected alarms. The category and task changes happen in a Room transaction, so they commit together. [Room DAOs](https://developer.android.com/training/data-storage/room/accessing-data)

## Files to add or edit

Use **Project** view in Android Studio to follow the paths below. Phase 6 uses the existing dependencies, permissions, and Room schema.

| Path | Change |
| --- | --- |
| `app/src/main/java/com/jhouanese/cue/data/local/CategoryDao.kt` | Look up a category by ID and report whether an update affected a row. |
| `app/src/main/java/com/jhouanese/cue/data/local/TaskDao.kt` | Reopen a task and move or remove tasks by category. |
| `app/src/main/java/com/jhouanese/cue/data/local/ReminderDao.kt` | Find reminders belonging to a category before deleting its tasks. |
| `app/src/main/java/com/jhouanese/cue/data/repository/TaskRepository.kt` | Save edits, keep Room and Android alarms in sync, and manage category deletion. |
| `app/src/main/java/com/jhouanese/cue/domain/util/ReminderTiming.kt` | Recover the regular reminder choices from saved timestamps. |
| `app/src/main/java/com/jhouanese/cue/ui/components/DeadlineDialogs.kt` | Reuse the same time picker for deadlines and category defaults. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/HomeViewModel.kt` | Observe categories and filter the open tasks before grouping them. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/HomeScreen.kt` | Add the menu, filter chips, and row navigation. |
| `app/src/main/java/com/jhouanese/cue/ui/components/TaskRow.kt` | Open Task details from the row and show the category icon. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/AddTaskSheet.kt` | Open Categories when the list is empty and reuse the reminder chips. |
| `app/src/debug/java/com/jhouanese/cue/ui/components/DatabaseCheckButton.kt` | Place Database check in the Home menu. |
| `app/src/release/java/com/jhouanese/cue/ui/components/DatabaseCheckButton.kt` | Use the same menu callback signature in release builds. |
| `app/src/main/java/com/jhouanese/cue/ui/navigation/CueNavHost.kt` | Add Categories and use Task details for the existing task route. |
| `app/src/main/res/values/reminder_strings.xml` | Remove the old task preview heading. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/ReminderTaskScreen.kt` | Delete the old notification preview after wiring in Task details. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/TaskDetailsViewModel.kt` | Load the task and its related rows and save editor actions. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/TaskDetailsScreen.kt` | Draw the task editor, subtasks, and saved reminder list. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/CategoriesViewModel.kt` | Load categories and task counts and process changes. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/CategoriesScreen.kt` | Draw the category list, editor, and deletion choices. |
| `app/src/main/java/com/jhouanese/cue/ui/components/CategoryAppearance.kt` | Match stored icon names to drawables and render each category’s color. |
| `app/src/main/java/com/jhouanese/cue/ui/components/ReminderTimingChips.kt` | Share the regular reminder choices between Add task and Task details. |
| `app/src/main/res/drawable/ic_category_label.xml` | Draw the Label icon. |
| `app/src/main/res/drawable/ic_category_school.xml` | Draw the School icon. |
| `app/src/main/res/drawable/ic_category_groups.xml` | Draw the People icon. |
| `app/src/main/res/drawable/ic_category_work.xml` | Draw the Work icon. |
| `app/src/main/res/drawable/ic_category_home.xml` | Draw the Home icon. |
| `app/src/main/res/drawable/ic_category_event.xml` | Draw the Calendar icon. |
| `app/src/main/res/values/category_strings.xml` | Add labels and plural messages for Categories and Home filters. |
| `app/src/main/res/values/task_details_strings.xml` | Add labels for the task editor and subtasks. |

## Edit the existing files

### `app/src/main/java/com/jhouanese/cue/data/local/CategoryDao.kt`

Add this query after `observeAll`. Change `update` to return `Int` so the caller can see whether the category still exists.

```kotlin
    @Query("SELECT * FROM categories WHERE id = :categoryId")
    suspend fun findById(categoryId: Long): Category?
```

```kotlin
    @Update
    suspend fun update(category: Category): Int
```

### `app/src/main/java/com/jhouanese/cue/data/local/TaskDao.kt`

Insert these queries between `undoCompletion` and `@Insert`.

```kotlin
    @Query("UPDATE tasks SET isDone = 0, completedAt = NULL WHERE id = :taskId AND isDone = 1")
    suspend fun reopen(taskId: Long): Int

    @Query("SELECT id FROM tasks WHERE categoryId = :categoryId")
    suspend fun getIdsForCategory(categoryId: Long): List<Long>

    @Query("UPDATE tasks SET categoryId = :destinationId WHERE categoryId = :sourceId")
    suspend fun moveToCategory(sourceId: Long, destinationId: Long)

    @Query("DELETE FROM tasks WHERE categoryId = :categoryId")
    suspend fun deleteForCategory(categoryId: Long)
```

### `app/src/main/java/com/jhouanese/cue/data/local/ReminderDao.kt`

Insert this query between `deleteForTask` and `@Insert`.

```kotlin
    @Query(
        "SELECT reminders.* FROM reminders JOIN tasks ON tasks.id = reminders.taskId " +
            "WHERE tasks.categoryId = :categoryId",
    )
    suspend fun getForCategory(categoryId: Long): List<Reminder>
```

### `app/src/main/java/com/jhouanese/cue/data/repository/TaskRepository.kt`

Add these imports and place the two types above `class TaskRepository`.

```kotlin
import com.jhouanese.cue.data.local.Subtask
import com.jhouanese.cue.domain.util.selectedReminderTimings
```

```kotlin
sealed interface CategoryRemoval {
    data object EmptyOnly : CategoryRemoval
    data class MoveTasks(val destinationId: Long) : CategoryRemoval
    data object DeleteTasks : CategoryRemoval
}

enum class TaskEditResult {
    SAVED,
    DEADLINE_PASSED,
    MISSING,
}
```

After `reminderDao`, add the shared DAO below. Remove the local `val subtaskDao = database.subtaskDao()` from `restoreTask` so it uses this property.

```kotlin
    private val subtaskDao = database.subtaskDao()
```

Insert these methods between `observeTask` and `addTask`.

```kotlin
    fun observeSubtasks(taskId: Long): Flow<List<Subtask>> = subtaskDao.observeForTask(taskId)

    fun observeReminders(taskId: Long): Flow<List<Reminder>> = reminderDao.observeForTask(taskId)

    suspend fun addSubtask(subtask: Subtask) {
        subtaskDao.insert(subtask)
    }

    suspend fun updateSubtask(subtask: Subtask) = subtaskDao.update(subtask)

    suspend fun deleteSubtask(subtask: Subtask) = subtaskDao.delete(subtask)

    suspend fun saveCategory(category: Category): Boolean {
        return if (category.id == 0L) {
            categoryDao.insert(category) > 0L
        } else {
            categoryDao.update(category) > 0
        }
    }

    suspend fun deleteCategory(category: Category, removal: CategoryRemoval): Boolean = changeReminders {
        val deletedRecords = database.withTransaction {
            val taskIds = taskDao.getIdsForCategory(category.id)
            val result = when (removal) {
                CategoryRemoval.EmptyOnly -> {
                    if (taskIds.isNotEmpty()) return@withTransaction null
                    emptyList<Long>() to emptyList<Reminder>()
                }
                is CategoryRemoval.MoveTasks -> {
                    if (category.id == removal.destinationId ||
                        categoryDao.findById(removal.destinationId) == null
                    ) return@withTransaction null

                    taskDao.moveToCategory(category.id, removal.destinationId)
                    emptyList<Long>() to emptyList<Reminder>()
                }
                CategoryRemoval.DeleteTasks -> {
                    val reminders = reminderDao.getForCategory(category.id)
                    taskDao.deleteForCategory(category.id)
                    taskIds to reminders
                }
            }
            categoryDao.delete(category)
            result
        } ?: return@changeReminders false

        val (deletedTaskIds, deletedReminders) = deletedRecords
        val remindersByTask = deletedReminders.groupBy { it.taskId }
        deletedTaskIds.forEach { cancelReminders(it, remindersByTask[it].orEmpty()) }
        true
    }
```

Replace the existing `updateTask` method with this block. Delete the old `revisedTriggerTimes` function. The new code derives regular choices from saved timestamps, skips new triggers that have already passed, and updates Android alarms after Room commits.

```kotlin
    suspend fun updateTask(task: Task) = changeReminders {
        val previous = taskDao.findSnapshot(task.id) ?: return@changeReminders
        updateTaskAndAlarms(previous, task)
    }

    suspend fun saveTaskDetails(draft: Task, reminderChoices: List<ReminderTiming>?): TaskEditResult = changeReminders {
        val previous = taskDao.findSnapshot(draft.id) ?: return@changeReminders TaskEditResult.MISSING
        val deadline = draft.deadlineMillis
        if (deadline != null && deadline != previous.task.deadlineMillis &&
            deadline < System.currentTimeMillis()
        ) return@changeReminders TaskEditResult.DEADLINE_PASSED

        val updated = previous.task.copy(
            title = draft.title,
            notes = draft.notes,
            deadlineMillis = deadline,
            categoryId = draft.categoryId,
            priority = draft.priority,
        )
        updateTaskAndAlarms(previous, updated, reminderChoices)
        TaskEditResult.SAVED
    }

    private suspend fun updateTaskAndAlarms(
        previous: TaskSnapshot,
        task: Task,
        reminderChoices: List<ReminderTiming>? = null,
    ) {
        val oldDeadline = previous.task.deadlineMillis
        val newDeadline = task.deadlineMillis
        val deadlineChanged = oldDeadline != newDeadline
        val oldTriggers = previous.reminders.map { it.triggerMillis }.toSet()
        val desiredTriggers = if (newDeadline != null && (deadlineChanged || reminderChoices != null)) {
            (reminderChoices ?: selectedReminderTimings(oldDeadline, oldTriggers))
                .map { it.triggerMillis(newDeadline) }
                .toSet()
        } else {
            emptySet()
        }
        val removed = when {
            deadlineChanged -> previous.reminders
            newDeadline != null && reminderChoices != null -> {
                val regularTriggers = ReminderTiming.entries.map { it.triggerMillis(newDeadline) }.toSet()
                previous.reminders.filter { it.triggerMillis in regularTriggers && it.triggerMillis !in desiredTriggers }
            }
            else -> emptyList()
        }
        val now = System.currentTimeMillis()
        val newTriggers = desiredTriggers.filter { it > now && (deadlineChanged || it !in oldTriggers) }
        val added = database.withTransaction {
            taskDao.update(task)
            if (deadlineChanged) {
                reminderDao.deleteForTask(task.id)
            } else {
                removed.forEach { reminderDao.delete(it) }
            }
            insertReminders(task.id, newTriggers)
        }
        if (deadlineChanged || task.isDone != previous.task.isDone) {
            cancelReminders(task.id, previous.reminders)
            if (!task.isDone) scheduler.reschedule((previous.reminders - removed.toSet()) + added)
        } else {
            removed.forEach { scheduler.cancel(it.id) }
            if (!task.isDone) scheduler.reschedule(added)
        }
    }
```

Insert `reopenTask` between `undoCompletion` and `deleteTaskWithUndo`.

```kotlin
    suspend fun reopenTask(taskId: Long) = changeReminders {
        if (taskDao.reopen(taskId) > 0) {
            scheduler.reschedule(reminderDao.getForTask(taskId))
        }
    }
```

### `app/src/main/java/com/jhouanese/cue/domain/util/ReminderTiming.kt`

Add this helper below the `ReminderTiming` enum.

```kotlin
internal fun selectedReminderTimings(
    deadlineMillis: Long?,
    triggerTimesMillis: Collection<Long>,
): List<ReminderTiming> {
    if (deadlineMillis == null) return ReminderTiming.entries
    return ReminderTiming.entries.filter { it.triggerMillis(deadlineMillis) in triggerTimesMillis }
}
```

### `app/src/main/java/com/jhouanese/cue/ui/components/DeadlineDialogs.kt`

Replace `DeadlineTimeDialog` and its annotations with this pair of composables. `DeadlineTimeDialog` validates deadline times. `CueTimeDialog` also handles category defaults, which can be any time of day.

```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeadlineTimeDialog(
    date: LocalDate,
    initialTime: LocalTime,
    now: ZonedDateTime,
    onDismiss: () -> Unit,
    onTimeSelected: (Long) -> Unit,
) {
    fun deadlineMillis(time: LocalTime): Long = date.atTime(time).atZone(now.zone).toInstant().toEpochMilli()

    CueTimeDialog(
        initialTime = initialTime,
        onDismiss = onDismiss,
        isTimeAllowed = { deadlineMillis(it) >= now.toInstant().toEpochMilli() },
        onTimeSelected = {
            val millis = deadlineMillis(it)
            if (millis >= System.currentTimeMillis()) onTimeSelected(millis)
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CueTimeDialog(
    initialTime: LocalTime,
    onDismiss: () -> Unit,
    isTimeAllowed: (LocalTime) -> Boolean = { true },
    onTimeSelected: (LocalTime) -> Unit,
) {
    val context = LocalContext.current
    val pickerState = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = DateFormat.is24HourFormat(context),
    )
    val selectedTime = LocalTime.of(pickerState.hour, pickerState.minute)
    val canConfirm = isTimeAllowed(selectedTime)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).widthIn(max = 600.dp),
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.add_task_select_time),
                    modifier = Modifier.align(Alignment.Start),
                    style = MaterialTheme.typography.titleMedium,
                )
                TimePicker(state = pickerState)
                if (!canConfirm) {
                    Text(
                        text = stringResource(R.string.add_task_past_deadline),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(
                    modifier = Modifier.align(Alignment.End),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.add_task_cancel)) }
                    TextButton(
                        enabled = canConfirm,
                        onClick = { onTimeSelected(selectedTime) },
                    ) {
                        Text(stringResource(R.string.add_task_set_time))
                    }
                }
            }
        }
    }
}
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/HomeViewModel.kt`

Add the `Category` import and add these properties after `upcoming` in `HomeUiState`.

```kotlin
import com.jhouanese.cue.data.local.Category
```

```kotlin
    val categories: List<Category> = emptyList(),
    val selectedCategoryId: Long? = null,
```

Add the filter after `notices`. Replace `uiState` with the block below and insert `selectCategory` before `completeTask`.

```kotlin
    private val categoryFilter = MutableStateFlow<Long?>(null)
```

```kotlin
    val uiState: StateFlow<HomeUiState> = combine(
        repository.tasks, repository.categories, clock, notices, categoryFilter,
    ) { tasks, categories, now, queuedNotices, requestedCategoryId ->
        val selectedCategoryId = requestedCategoryId?.takeIf { id -> categories.any { it.id == id } }
        val overdue = mutableListOf<TaskWithCategory>()
        val today = mutableListOf<TaskWithCategory>()
        val upcoming = mutableListOf<TaskWithCategory>()
        val localDate = now.toLocalDate()
        val nowMillis = now.toInstant().toEpochMilli()
        val tomorrowMillis = localDate.plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli()

        for (item in tasks) {
            if (item.task.isDone || (selectedCategoryId != null && item.task.categoryId != selectedCategoryId)) {
                continue
            }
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
            categories = categories,
            selectedCategoryId = selectedCategoryId,
            localDate = localDate,
            zoneId = now.zone,
            isLoading = false,
            notice = queuedNotices.firstOrNull(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), HomeUiState())

    fun selectCategory(categoryId: Long?) {
        categoryFilter.value = categoryId
    }
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/HomeScreen.kt`

Add these imports.

```kotlin
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import com.jhouanese.cue.ui.components.CategoryGlyph
```

Add the two callbacks after `onReminderAccess` in `HomeScreen`. In the app bar’s `actions`, replace the `DatabaseCheckButton()` call with `HomeMoreMenu(onManageCategories)`.

```kotlin
    onManageCategories: () -> Unit,
    onOpenTask: (Long) -> Unit,
```

Replace the `Scaffold` content lambda and the `if (addSheetOpen)` block just below it. The last brace closes `HomeScreen`.

```kotlin
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (state.categories.isNotEmpty()) {
                HomeCategoryFilters(state, viewModel::selectCategory)
            }
            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                state.isEmpty -> HomeEmptyState(state.selectedCategoryId)
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    taskSection(R.string.home_overdue, state.overdue, state, viewModel, onOpenTask, isOverdue = true)
                    taskSection(R.string.home_today, state.today, state, viewModel, onOpenTask)
                    taskSection(R.string.home_upcoming, state.upcoming, state, viewModel, onOpenTask)
                }
            }
        }
    }

    if (addSheetOpen) {
        AddTaskSheet(
            viewModel = addTaskViewModel,
            onDismiss = { addSheetOpen = false },
            onManageCategories = onManageCategories,
        )
    }
}
```

Insert the following composables immediately before `taskSection`.

```kotlin
@Composable
private fun HomeMoreMenu(onManageCategories: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val menuLabel = stringResource(R.string.home_more_options)
    Box {
        IconButton(onClick = { expanded = true }) {
            Text(
                text = "⋮",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.clearAndSetSemantics { contentDescription = menuLabel },
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.categories_title)) },
                onClick = {
                    expanded = false
                    onManageCategories()
                },
            )
            DatabaseCheckButton(onSelected = { expanded = false })
        }
    }
}

@Composable
private fun HomeCategoryFilters(state: HomeUiState, onSelect: (Long?) -> Unit) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = state.selectedCategoryId == null,
                onClick = { onSelect(null) },
                label = { Text(stringResource(R.string.home_all_categories)) },
            )
        }
        items(state.categories, key = { it.id }) { category ->
            FilterChip(
                selected = state.selectedCategoryId == category.id,
                onClick = { onSelect(category.id) },
                label = { Text(category.name) },
                leadingIcon = { CategoryGlyph(category, Modifier.padding(2.dp)) },
            )
        }
    }
}

@Composable
private fun HomeEmptyState(categoryId: Long?) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = stringResource(if (categoryId == null) R.string.home_empty_title else R.string.home_category_empty),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        if (categoryId == null) {
            Text(
                text = stringResource(R.string.home_empty_body),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
```

Add `onOpenTask: (Long) -> Unit,` after `viewModel` in `taskSection`. In its `TaskRow` call, insert `onOpen = { onOpenTask(item.task.id) },` before `onComplete`.

### `app/src/main/java/com/jhouanese/cue/ui/components/TaskRow.kt`

Remove `import android.graphics.Color as AndroidColor` and `import androidx.compose.ui.graphics.Color`. In `TaskRow`, add `onOpen: () -> Unit,` after `isOverdue`. In the `Surface` inside `SwipeToDismissBox`, insert `onClick = onOpen,` before `modifier`. In `CategoryChip`, delete the `val categoryColor = remember(category.colorHex)` block through `} ?: colors.primary`. Replace the `Box(Modifier.size(8.dp).background(categoryColor, CircleShape))` line with the line below.

```kotlin
            CategoryGlyph(category, Modifier.size(14.dp))
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/AddTaskSheet.kt`

Add the shared chips import. Add `onManageCategories: () -> Unit,` after `onDismiss`. Insert this block right after `FieldLabel(R.string.add_task_category)`.

```kotlin
import com.jhouanese.cue.ui.components.ReminderTimingChips
```

```kotlin
                    if (categories.isEmpty()) {
                        TextButton(onClick = onManageCategories) {
                            Text(stringResource(R.string.categories_add))
                        }
                    }
```

In the Reminders section, replace the `Column` that starts with `FieldLabel(R.string.add_task_reminders)` with this block.

```kotlin
                Column {
                    FieldLabel(R.string.add_task_reminders)
                    if (deadlineMillis == null) {
                        Text(stringResource(R.string.add_task_reminders_need_deadline))
                    } else {
                        ReminderTimingChips(
                            deadlineMillis = deadlineMillis,
                            nowMillis = nowMillis,
                            choices = reminderChoices,
                            enabled = !saving,
                            onChoicesChanged = { reminderChoices = it },
                        )
                    }
                }
```

### `app/src/debug/java/com/jhouanese/cue/ui/components/DatabaseCheckButton.kt`

Replace the `androidx.compose.material3.TextButton` import with `import androidx.compose.material3.DropdownMenuItem`. Replace `DatabaseCheckButton` with this method and keep its `@Composable` annotation.

```kotlin
internal fun DatabaseCheckButton(onSelected: () -> Unit) {
    val context = LocalContext.current
    DropdownMenuItem(
        text = { Text(stringResource(R.string.database_check_action)) },
        onClick = {
            onSelected()
            context.startActivity(Intent(context, DatabaseCheckActivity::class.java))
        },
    )
}
```

### `app/src/release/java/com/jhouanese/cue/ui/components/DatabaseCheckButton.kt`

Replace the one-line method below `@Composable` with this line.

```kotlin
internal fun DatabaseCheckButton(onSelected: () -> Unit) = Unit
```

### `app/src/main/java/com/jhouanese/cue/ui/navigation/CueNavHost.kt`

Remove the `ReminderTaskScreen` import and add these imports.

```kotlin
import com.jhouanese.cue.ui.screens.CategoriesScreen
import com.jhouanese.cue.ui.screens.CategoriesViewModel
import com.jhouanese.cue.ui.screens.TaskDetailsScreen
import com.jhouanese.cue.ui.screens.TaskDetailsViewModel
```

Add the following callbacks after `onReminderAccess` in the `HomeScreen` call.

```kotlin
                onManageCategories = {
                    navController.navigate("categories") { launchSingleTop = true }
                },
                onOpenTask = { taskId ->
                    navController.navigate("task/$taskId") { launchSingleTop = true }
                },
```

Add the Categories destination before `composable("reminder_access")`.

```kotlin
        composable("categories") {
            val categoriesViewModel: CategoriesViewModel = viewModel { CategoriesViewModel(repository) }
            CategoriesScreen(categoriesViewModel, onBack = { navController.popBackStack() })
        }
```

Inside the `task/{taskId}` destination, keep the `taskId` lookup and replace the old preview call with these two lines.

```kotlin
            val detailsViewModel: TaskDetailsViewModel = viewModel { TaskDetailsViewModel(repository, taskId) }
            TaskDetailsScreen(detailsViewModel, onBack = { navController.popBackStack() })
```

### `app/src/main/res/values/reminder_strings.xml`

Delete the old task preview label. Keep `reminder_task_unavailable` for the missing-task screen.

```xml
    <string name="reminder_task_heading">Task</string>
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/ReminderTaskScreen.kt`

Delete this file once the existing task route uses `TaskDetailsScreen`.

## Complete source for the new files

### `app/src/main/java/com/jhouanese/cue/ui/screens/TaskDetailsViewModel.kt`

```kotlin
package com.jhouanese.cue.ui.screens

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.Category
import com.jhouanese.cue.data.local.Reminder
import com.jhouanese.cue.data.local.Subtask
import com.jhouanese.cue.data.local.Task
import com.jhouanese.cue.data.local.TaskWithCategory
import com.jhouanese.cue.data.repository.TaskEditResult
import com.jhouanese.cue.data.repository.TaskRepository
import com.jhouanese.cue.domain.util.ReminderTiming
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal data class TaskDetailsState(
    val task: TaskWithCategory?,
    val categories: List<Category>,
    val subtasks: List<Subtask>,
    val reminders: List<Reminder>,
)

internal class TaskDetailsViewModel(
    private val repository: TaskRepository,
    private val taskId: Long,
) : ViewModel() {
    val state = combine(
        repository.observeTask(taskId),
        repository.categories,
        repository.observeSubtasks(taskId),
        repository.observeReminders(taskId),
        ::TaskDetailsState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    private val mutableBusy = MutableStateFlow(false)
    val busy = mutableBusy.asStateFlow()

    private val mutableMessage = MutableStateFlow<Int?>(null)
    val message = mutableMessage.asStateFlow()

    private val mutableSubtaskTitle = MutableStateFlow("")
    val subtaskTitle = mutableSubtaskTitle.asStateFlow()

    fun save(draft: Task, reminderChoices: List<ReminderTiming>?) = write {
        val result = repository.saveTaskDetails(draft.copy(title = draft.title.trim()), reminderChoices)
        mutableMessage.value = when (result) {
            TaskEditResult.SAVED -> R.string.details_saved
            TaskEditResult.DEADLINE_PASSED -> R.string.add_task_past_deadline
            TaskEditResult.MISSING -> R.string.reminder_task_unavailable
        }
    }

    fun setDone(done: Boolean) = write {
        if (done) repository.completeTask(taskId, System.currentTimeMillis())
        else repository.reopenTask(taskId)
    }

    fun changeSubtaskTitle(title: String) {
        mutableSubtaskTitle.value = title
    }

    fun addSubtask() {
        val title = mutableSubtaskTitle.value.trim()
        if (title.isEmpty()) return
        write {
            repository.addSubtask(Subtask(taskId = taskId, title = title))
            mutableSubtaskTitle.value = ""
        }
    }

    fun checkSubtask(subtask: Subtask, checked: Boolean) = write {
        repository.updateSubtask(subtask.copy(isDone = checked))
    }

    fun deleteSubtask(subtask: Subtask) = write {
        repository.deleteSubtask(subtask)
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
}
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/TaskDetailsScreen.kt`

```kotlin
package com.jhouanese.cue.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.Priority
import com.jhouanese.cue.domain.util.ReminderTiming
import com.jhouanese.cue.domain.util.selectedReminderTimings
import com.jhouanese.cue.ui.components.CategoryGlyph
import com.jhouanese.cue.ui.components.DeadlineDateDialog
import com.jhouanese.cue.ui.components.DeadlineTimeDialog
import com.jhouanese.cue.ui.components.ReminderTimingChips
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TaskDetailsScreen(viewModel: TaskDetailsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    message?.let { messageId ->
        val text = stringResource(messageId)
        LaunchedEffect(messageId) {
            snackbar.showSnackbar(text)
            viewModel.clearMessage()
        }
    }

    val details = state
    if (details?.task != null) {
        TaskDetailsEditor(details, viewModel, busy, snackbar, onBack)
    } else {
        Scaffold(topBar = { DetailsAppBar(onBack) }, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                if (details == null) CircularProgressIndicator()
                else Text(stringResource(R.string.reminder_task_unavailable))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailsAppBar(
    onBack: () -> Unit,
    canSave: Boolean = false,
    onSave: (() -> Unit)? = null,
) {
    TopAppBar(
        title = { Text(stringResource(R.string.details_title)) },
        navigationIcon = {
            TextButton(onClick = onBack) { Text(stringResource(R.string.reminder_back)) }
        },
        actions = {
            if (onSave != null) {
                TextButton(enabled = canSave, onClick = onSave) {
                    Text(stringResource(R.string.details_save))
                }
            }
        },
    )
}

@Composable
private fun TaskDetailsEditor(
    details: TaskDetailsState,
    viewModel: TaskDetailsViewModel,
    busy: Boolean,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
) {
    val item = checkNotNull(details.task)
    val task = item.task
    var title by rememberSaveable(task.id) { mutableStateOf(task.title) }
    var notes by rememberSaveable(task.id) { mutableStateOf(task.notes) }
    var chosenCategoryId by rememberSaveable(task.id) { mutableStateOf<Long?>(null) }
    var priority by rememberSaveable(task.id) { mutableStateOf(task.priority) }
    var deadlineMillis by rememberSaveable(task.id) { mutableStateOf(task.deadlineMillis) }
    var editedReminderChoices by rememberSaveable(task.id) { mutableStateOf<List<ReminderTiming>?>(null) }
    var pickingDate by rememberSaveable(task.id) { mutableStateOf(false) }
    var dateForTimePicker by rememberSaveable(task.id) { mutableStateOf<Long?>(null) }
    val subtaskTitle by viewModel.subtaskTitle.collectAsStateWithLifecycle()
    val selectedCategory = details.categories.firstOrNull { it.id == chosenCategoryId }
        ?: item.category
    val savedReminderChoices = selectedReminderTimings(task.deadlineMillis, details.reminders.map { it.triggerMillis })
    val reminderChoices = editedReminderChoices ?: savedReminderChoices
    val now = ZonedDateTime.now()
    val nowMillis = now.toInstant().toEpochMilli()
    val remindersChanged = deadlineMillis?.let { deadline ->
        ReminderTiming.entries.any { timing ->
            timing.triggerMillis(deadline) > nowMillis &&
                (timing in reminderChoices) != (timing in savedReminderChoices)
        }
    } == true
    val hasChanges = title.trim() != task.title || notes != task.notes ||
        selectedCategory.id != task.categoryId || priority != task.priority ||
        deadlineMillis != task.deadlineMillis || remindersChanged

    Scaffold(
        topBar = {
            DetailsAppBar(onBack, canSave = hasChanges && title.isNotBlank() && !busy) {
                viewModel.save(
                    task.copy(
                        title = title,
                        notes = notes,
                        categoryId = selectedCategory.id,
                        priority = priority,
                        deadlineMillis = deadlineMillis,
                    ),
                    reminderChoices = reminderChoices.takeIf { remindersChanged },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.add_task_title)) },
                    singleLine = true,
                )
            }
            item {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.details_notes)) },
                    minLines = 3,
                    maxLines = 8,
                )
            }
            item {
                Column {
                    Text(stringResource(R.string.add_task_category), style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        details.categories.forEach { category ->
                            FilterChip(
                                selected = selectedCategory.id == category.id,
                                enabled = !busy,
                                onClick = { chosenCategoryId = category.id },
                                label = { Text(category.name) },
                                leadingIcon = { CategoryGlyph(category) },
                            )
                        }
                    }
                }
            }
            item {
                Column {
                    Text(stringResource(R.string.add_task_priority), style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Priority.entries.forEach { choice ->
                            val label = when (choice) {
                                Priority.LOW -> R.string.add_task_priority_low
                                Priority.MEDIUM -> R.string.add_task_priority_medium
                                Priority.HIGH -> R.string.add_task_priority_high
                            }
                            FilterChip(
                                selected = choice == priority,
                                enabled = !busy,
                                onClick = { priority = choice },
                                label = { Text(stringResource(label)) },
                            )
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.add_task_deadline), style = MaterialTheme.typography.titleMedium)
                    Text(deadlineMillis?.let { detailsDateTime(it) } ?: stringResource(R.string.home_no_deadline))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { pickingDate = true }, enabled = !busy) {
                            Text(stringResource(R.string.details_pick_deadline))
                        }
                        if (deadlineMillis != null) {
                            TextButton(onClick = { deadlineMillis = null }, enabled = !busy) {
                                Text(stringResource(R.string.details_clear_deadline))
                            }
                        }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                        value = task.isDone,
                        enabled = !busy,
                        role = Role.Checkbox,
                        onValueChange = viewModel::setDone,
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Checkbox(checked = task.isDone, onCheckedChange = null, enabled = !busy)
                    Text(stringResource(R.string.details_completed))
                }
            }
            item {
                HorizontalDivider()
                Text(
                    text = stringResource(R.string.details_subtasks),
                    modifier = Modifier.padding(top = 14.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            items(details.subtasks, key = { "subtask-${it.id}" }) { subtask ->
                val checkboxLabel = stringResource(R.string.details_subtask_check, subtask.title)
                val deleteLabel = stringResource(R.string.details_subtask_delete, subtask.title)
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = subtask.isDone,
                        onCheckedChange = { viewModel.checkSubtask(subtask, it) },
                        enabled = !busy,
                        modifier = Modifier.semantics { contentDescription = checkboxLabel },
                    )
                    Text(subtask.title, modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = { viewModel.deleteSubtask(subtask) },
                        enabled = !busy,
                        modifier = Modifier.semantics { contentDescription = deleteLabel },
                    ) {
                        Text(stringResource(R.string.home_delete))
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = subtaskTitle,
                        onValueChange = viewModel::changeSubtaskTitle,
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                        label = { Text(stringResource(R.string.details_subtask_title)) },
                        singleLine = true,
                    )
                    TextButton(
                        onClick = viewModel::addSubtask,
                        enabled = subtaskTitle.isNotBlank() && !busy,
                    ) {
                        Text(stringResource(R.string.details_subtask_add))
                    }
                }
            }
            item {
                HorizontalDivider()
                Text(
                    text = stringResource(R.string.add_task_reminders),
                    modifier = Modifier.padding(top = 14.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
                val draftDeadline = deadlineMillis
                if (draftDeadline == null) {
                    Text(stringResource(R.string.add_task_reminders_need_deadline))
                } else {
                    ReminderTimingChips(
                        deadlineMillis = draftDeadline,
                        nowMillis = nowMillis,
                        choices = reminderChoices,
                        enabled = !busy,
                        onChoicesChanged = { editedReminderChoices = it },
                    )
                }
            }
            if (details.reminders.isEmpty()) {
                item { Text(stringResource(R.string.details_no_reminders)) }
            }
            items(details.reminders, key = { "reminder-${it.id}" }) { reminder ->
                Text(detailsDateTime(reminder.triggerMillis))
            }
        }
    }

    val today = now.toLocalDate()
    val deadline = deadlineMillis?.let { Instant.ofEpochMilli(it).atZone(now.zone) }
    if (pickingDate) {
        DeadlineDateDialog(
            today = today,
            initialDate = maxOf(today, deadline?.toLocalDate() ?: today),
            onDismiss = { pickingDate = false },
            onDateSelected = {
                pickingDate = false
                dateForTimePicker = it.toEpochDay()
            },
        )
    }
    dateForTimePicker?.let { epochDay ->
        val date = LocalDate.ofEpochDay(epochDay)
        val categoryTime = LocalTime.of(selectedCategory.defaultHour, selectedCategory.defaultMinute)
        val previousTime = deadline?.takeIf { it.toLocalDate() == date }?.toLocalTime() ?: categoryTime
        val nextMinute = now.plusMinutes(1).truncatedTo(ChronoUnit.MINUTES)
        val time = if (date.atTime(previousTime).atZone(now.zone).isBefore(now) &&
            nextMinute.toLocalDate() == date
        ) nextMinute.toLocalTime() else previousTime
        DeadlineTimeDialog(
            date = date,
            initialTime = time,
            now = now,
            onDismiss = { dateForTimePicker = null },
            onTimeSelected = {
                deadlineMillis = it
                dateForTimePicker = null
            },
        )
    }
}

@Composable
private fun detailsDateTime(millis: Long): String {
    val context = LocalContext.current
    val date = Date(millis)
    return stringResource(
        R.string.details_date_time,
        DateFormat.getMediumDateFormat(context).format(date),
        DateFormat.getTimeFormat(context).format(date),
    )
}
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/CategoriesViewModel.kt`

```kotlin
package com.jhouanese.cue.ui.screens

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhouanese.cue.data.local.Category
import com.jhouanese.cue.data.repository.CategoryRemoval
import com.jhouanese.cue.data.repository.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal data class CategoriesState(
    val categories: List<Category>,
    val taskCounts: Map<Long, Int>,
)

internal enum class CategoryWriteResult {
    SAVED,
    DELETED,
    CATEGORY_CHANGED,
    FAILED,
}

internal class CategoriesViewModel(private val repository: TaskRepository) : ViewModel() {
    val state = combine(repository.categories, repository.tasks) { categories, tasks ->
        CategoriesState(categories, tasks.groupingBy { it.task.categoryId }.eachCount())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    private val mutableBusy = MutableStateFlow(false)
    val busy = mutableBusy.asStateFlow()

    private val mutableResult = MutableStateFlow<CategoryWriteResult?>(null)
    val result = mutableResult.asStateFlow()

    fun save(category: Category) = write {
        if (repository.saveCategory(category.copy(name = category.name.trim()))) {
            CategoryWriteResult.SAVED
        } else {
            CategoryWriteResult.CATEGORY_CHANGED
        }
    }

    fun delete(category: Category, removal: CategoryRemoval) = write {
        if (repository.deleteCategory(category, removal)) {
            CategoryWriteResult.DELETED
        } else {
            CategoryWriteResult.CATEGORY_CHANGED
        }
    }

    fun clearResult() {
        mutableResult.value = null
    }

    private fun write(action: suspend () -> CategoryWriteResult) {
        if (mutableBusy.value) return
        mutableBusy.value = true
        viewModelScope.launch {
            try {
                mutableResult.value = action()
            } catch (exception: SQLiteException) {
                Log.e("CueCategories", "Could not save the category change", exception)
                mutableResult.value = CategoryWriteResult.FAILED
            } finally {
                mutableBusy.value = false
            }
        }
    }
}
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/CategoriesScreen.kt`

```kotlin
package com.jhouanese.cue.ui.screens

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.Category
import com.jhouanese.cue.data.repository.CategoryRemoval
import com.jhouanese.cue.ui.components.CategoryGlyph
import com.jhouanese.cue.ui.components.CategoryIcon
import com.jhouanese.cue.ui.components.CueTimeDialog
import com.jhouanese.cue.ui.components.categoryColor
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

private enum class CategorySwatch(val hex: String, @StringRes val label: Int) {
    SLATE("#546E7A", R.string.category_color_slate),
    INDIGO("#3949AB", R.string.category_color_indigo),
    TEAL("#00796B", R.string.category_color_teal),
    BLUE("#1565C0", R.string.category_color_blue),
    GREEN("#388E3C", R.string.category_color_green),
    AMBER("#AD6A00", R.string.category_color_amber),
    ROSE("#C2185B", R.string.category_color_rose),
    PLUM("#7B1FA2", R.string.category_color_plum),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CategoriesScreen(viewModel: CategoriesViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(result) {
        when (result) {
            CategoryWriteResult.SAVED -> {
                editingId = null
                viewModel.clearResult()
            }
            CategoryWriteResult.DELETED -> {
                deletingId = null
                viewModel.clearResult()
            }
            else -> Unit
        }
    }

    val error = when (result) {
        CategoryWriteResult.CATEGORY_CHANGED -> R.string.category_changed
        CategoryWriteResult.FAILED -> R.string.category_save_failed
        else -> null
    }
    val currentState = state
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.categories_title)) },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text(stringResource(R.string.reminder_back)) }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = {
                viewModel.clearResult()
                editingId = 0L
            }) {
                Text(stringResource(R.string.categories_add))
            }
        },
    ) { padding ->
        when {
            currentState == null -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            currentState.categories.isEmpty() -> Text(
                text = stringResource(R.string.categories_empty),
                modifier = Modifier.padding(padding).padding(24.dp),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(currentState.categories, key = { it.id }) { category ->
                    val count = currentState.taskCounts[category.id] ?: 0
                    val deleteLabel = stringResource(R.string.category_delete_name, category.name)
                    Surface(
                        onClick = {
                            viewModel.clearResult()
                            editingId = category.id
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CategoryGlyph(category, Modifier.size(28.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(category.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = pluralStringResource(R.plurals.category_task_count, count, count),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(
                                onClick = {
                                    viewModel.clearResult()
                                    deletingId = category.id
                                },
                                modifier = Modifier.semantics { contentDescription = deleteLabel },
                            ) {
                                Text(stringResource(R.string.home_delete))
                            }
                        }
                    }
                }
            }
        }
    }

    val editorCategory = currentState?.categories?.firstOrNull { it.id == editingId }
    if (editingId == 0L || editorCategory != null) {
        CategoryEditorDialog(
            category = editorCategory,
            busy = busy,
            error = error,
            onDismiss = { if (!busy) editingId = null },
            onSave = viewModel::save,
        )
    }

    val categoryToDelete = currentState?.categories?.firstOrNull { it.id == deletingId }
    if (categoryToDelete != null && currentState != null) {
        DeleteCategoryDialog(
            category = categoryToDelete,
            taskCount = currentState.taskCounts[categoryToDelete.id] ?: 0,
            destinations = currentState.categories.filter { it.id != categoryToDelete.id },
            busy = busy,
            error = error,
            onDismiss = { if (!busy) deletingId = null },
            onDelete = { viewModel.delete(categoryToDelete, it) },
        )
    }
}

@Composable
private fun CategoryEditorDialog(
    category: Category?,
    busy: Boolean,
    @StringRes error: Int?,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit,
) {
    var name by rememberSaveable(category?.id) { mutableStateOf(category?.name.orEmpty()) }
    var hex by rememberSaveable(category?.id) { mutableStateOf(category?.colorHex ?: CategorySwatch.SLATE.hex) }
    var icon by rememberSaveable(category?.id) {
        mutableStateOf(CategoryIcon.fromName(category?.iconName ?: CategoryIcon.LABEL.storedName))
    }
    var hour by rememberSaveable(category?.id) { mutableIntStateOf(category?.defaultHour ?: 18) }
    var minute by rememberSaveable(category?.id) { mutableIntStateOf(category?.defaultMinute ?: 0) }
    var weekday by rememberSaveable(category?.id) { mutableStateOf(category?.meetingDayOfWeek) }
    var timePickerOpen by rememberSaveable(category?.id) { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val pattern = if (DateFormat.is24HourFormat(LocalContext.current)) "HH:mm" else "h:mm a"
    val defaultTime = LocalTime.of(hour, minute).format(DateTimeFormatter.ofPattern(pattern, locale))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (category == null) R.string.categories_add else R.string.categories_edit)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.category_name)) },
                    singleLine = true,
                )
                Column {
                    Text(stringResource(R.string.category_color), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CategorySwatch.entries.forEach { swatch ->
                            FilterChip(
                                selected = swatch.hex.equals(hex, ignoreCase = true),
                                enabled = !busy,
                                onClick = { hex = swatch.hex },
                                label = { Text(stringResource(swatch.label)) },
                                leadingIcon = { Box(Modifier.size(14.dp).background(categoryColor(swatch.hex), CircleShape)) },
                            )
                        }
                    }
                }
                Column {
                    Text(stringResource(R.string.category_icon), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CategoryIcon.entries.forEach { choice ->
                            FilterChip(
                                selected = choice == icon,
                                enabled = !busy,
                                onClick = { icon = choice },
                                label = { Text(stringResource(choice.label)) },
                                leadingIcon = {
                                    Icon(
                                        painterResource(choice.drawable),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            )
                        }
                    }
                }
                Column {
                    Text(stringResource(R.string.category_default_time), style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = { timePickerOpen = true }, enabled = !busy) { Text(defaultTime) }
                }
                Column {
                    Text(stringResource(R.string.category_meeting_day), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = weekday == null,
                            enabled = !busy,
                            onClick = { weekday = null },
                            label = { Text(stringResource(R.string.category_no_weekday)) },
                        )
                        DayOfWeek.values().forEach { day ->
                            FilterChip(
                                selected = day.value == weekday,
                                enabled = !busy,
                                onClick = { weekday = day.value },
                                label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) },
                            )
                        }
                    }
                }
                if (error != null) Text(stringResource(error), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.add_task_cancel)) }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && !busy,
                onClick = {
                    onSave(
                        Category(
                            id = category?.id ?: 0L,
                            name = name,
                            colorHex = hex,
                            iconName = icon.storedName,
                            meetingDayOfWeek = weekday,
                            defaultHour = hour,
                            defaultMinute = minute,
                        ),
                    )
                },
            ) { Text(stringResource(R.string.category_save)) }
        },
    )

    if (timePickerOpen) {
        CueTimeDialog(
            initialTime = LocalTime.of(hour, minute),
            onDismiss = { timePickerOpen = false },
            onTimeSelected = {
                hour = it.hour
                minute = it.minute
                timePickerOpen = false
            },
        )
    }
}

@Composable
private fun DeleteCategoryDialog(
    category: Category,
    taskCount: Int,
    destinations: List<Category>,
    busy: Boolean,
    @StringRes error: Int?,
    onDismiss: () -> Unit,
    onDelete: (CategoryRemoval) -> Unit,
) {
    var moveToId by rememberSaveable(category.id) { mutableStateOf<Long?>(null) }
    var deleteTasks by rememberSaveable(category.id) { mutableStateOf(false) }
    val removal = when {
        taskCount == 0 -> CategoryRemoval.EmptyOnly
        deleteTasks -> CategoryRemoval.DeleteTasks
        else -> destinations.firstOrNull { it.id == moveToId }?.let { CategoryRemoval.MoveTasks(it.id) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.category_delete_name, category.name)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (taskCount == 0) {
                    Text(stringResource(R.string.category_delete_empty))
                } else {
                    Text(pluralStringResource(R.plurals.category_delete_prompt, taskCount, taskCount))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        destinations.forEach { destination ->
                            FilterChip(
                                selected = !deleteTasks && moveToId == destination.id,
                                enabled = !busy,
                                onClick = {
                                    moveToId = destination.id
                                    deleteTasks = false
                                },
                                label = { Text(stringResource(R.string.category_move_to, destination.name)) },
                            )
                        }
                        FilterChip(
                            selected = deleteTasks,
                            enabled = !busy,
                            onClick = {
                                deleteTasks = true
                                moveToId = null
                            },
                            label = { Text(stringResource(R.string.category_delete_tasks)) },
                        )
                    }
                }
                if (error != null) Text(stringResource(error), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.add_task_cancel)) }
        },
        confirmButton = {
            TextButton(
                enabled = removal != null && !busy,
                onClick = { removal?.let(onDelete) },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.category_delete)) }
        },
    )
}
```

### `app/src/main/java/com/jhouanese/cue/ui/components/CategoryAppearance.kt`

```kotlin
package com.jhouanese.cue.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.core.graphics.toColorInt
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.Category

internal enum class CategoryIcon(
    val storedName: String,
    @DrawableRes val drawable: Int,
    @StringRes val label: Int,
) {
    LABEL("label", R.drawable.ic_category_label, R.string.category_icon_label),
    SCHOOL("school", R.drawable.ic_category_school, R.string.category_icon_school),
    GROUPS("groups", R.drawable.ic_category_groups, R.string.category_icon_groups),
    WORK("work", R.drawable.ic_category_work, R.string.category_icon_work),
    HOME("home", R.drawable.ic_category_home, R.string.category_icon_home),
    EVENT("event", R.drawable.ic_category_event, R.string.category_icon_event),
    ;

    companion object {
        fun fromName(name: String): CategoryIcon = entries.firstOrNull { it.storedName == name } ?: LABEL
    }
}

@Composable
internal fun categoryColor(hex: String): Color {
    return remember(hex) { runCatching { Color(hex.toColorInt()) }.getOrNull() }
        ?: MaterialTheme.colorScheme.primary
}

@Composable
internal fun CategoryGlyph(category: Category, modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(CategoryIcon.fromName(category.iconName).drawable),
        contentDescription = null,
        modifier = modifier,
        tint = categoryColor(category.colorHex),
    )
}
```

### `app/src/main/java/com/jhouanese/cue/ui/components/ReminderTimingChips.kt`

```kotlin
package com.jhouanese.cue.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jhouanese.cue.R
import com.jhouanese.cue.domain.util.ReminderTiming

@Composable
internal fun ReminderTimingChips(
    deadlineMillis: Long,
    nowMillis: Long,
    choices: List<ReminderTiming>,
    enabled: Boolean,
    onChoicesChanged: (List<ReminderTiming>) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (timing in ReminderTiming.entries) {
            val available = timing.triggerMillis(deadlineMillis) > nowMillis
            val label = when (timing) {
                ReminderTiming.DAY_BEFORE -> R.string.add_task_reminder_day
                ReminderTiming.THREE_HOURS_BEFORE -> R.string.add_task_reminder_hours
                ReminderTiming.AT_DEADLINE -> R.string.add_task_reminder_at
            }
            FilterChip(
                selected = available && timing in choices,
                enabled = enabled && available,
                onClick = {
                    onChoicesChanged(if (timing in choices) choices - timing else choices + timing)
                },
                label = { Text(stringResource(label)) },
            )
        }
    }
}
```

### `app/src/main/res/drawable/ic_category_label.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FF000000"
        android:fillType="evenOdd"
        android:pathData="M3,5h12l6,7l-6,7H3zM7,10.25a1.75,1.75 0,1 0,0 3.5a1.75,1.75 0,1 0,0 -3.5z" />
</vector>
```

### `app/src/main/res/drawable/ic_category_school.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FF000000"
        android:fillType="evenOdd"
        android:pathData="M12,3L2,8.5L12,14l8,-4.4V16h2V8.5zM6,13v4l6,3.3l6,-3.3v-4l-6,3.3z" />
</vector>
```

### `app/src/main/res/drawable/ic_category_groups.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FF000000"
        android:fillType="evenOdd"
        android:pathData="M9,11a3,3 0,1 0,0 -6a3,3 0,1 0,0 6zM17,11a2.5,2.5 0,1 0,0 -5a2.5,2.5 0,1 0,0 5zM2,19v-1.5c0,-2.7 3.3,-4.5 7,-4.5s7,1.8 7,4.5V19zM18,19v-1.5c0,-1.6 -0.7,-2.8 -1.8,-3.8c3.4,0 5.8,1.7 5.8,3.8V19z" />
</vector>
```

### `app/src/main/res/drawable/ic_category_work.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FF000000"
        android:fillType="evenOdd"
        android:pathData="M8,5V3h8v2h4a2,2 0,0 1,2 2v12a2,2 0,0 1,-2 2H4a2,2 0,0 1,-2 -2V7a2,2 0,0 1,2 -2zM10,5h4V4h-4zM2,12v2h8v1h4v-1h8v-2h-8v-1h-4v1z" />
</vector>
```

### `app/src/main/res/drawable/ic_category_home.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FF000000"
        android:fillType="evenOdd"
        android:pathData="M12,3l10,8h-3v9h-5v-6h-4v6H5v-9H2z" />
</vector>
```

### `app/src/main/res/drawable/ic_category_event.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FF000000"
        android:fillType="evenOdd"
        android:pathData="M6,2h2v3h8V2h2v3h2a2,2 0,0 1,2 2v13a2,2 0,0 1,-2 2H4a2,2 0,0 1,-2 -2V7a2,2 0,0 1,2 -2h2zM4,10v10h16V10zM7,13h4v4H7z" />
</vector>
```

### `app/src/main/res/values/category_strings.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="categories_title">Categories</string>
    <string name="categories_add">Add category</string>
    <string name="categories_edit">Edit category</string>
    <string name="categories_empty">Add a category to organize your tasks.</string>
    <string name="category_name">Name</string>
    <string name="category_color">Color</string>
    <string name="category_icon">Icon</string>
    <string name="category_default_time">Default time</string>
    <string name="category_meeting_day">Meeting weekday</string>
    <string name="category_no_weekday">None</string>
    <string name="category_save">Save category</string>
    <string name="category_delete">Delete category</string>
    <string name="category_delete_name">Delete %1$s</string>
    <string name="category_delete_empty">Delete this category?</string>
    <string name="category_delete_tasks">Delete tasks</string>
    <string name="category_move_to">Move to %1$s</string>
    <string name="category_changed">The category changed. Review it and try again.</string>
    <string name="category_save_failed">Couldn’t save the category change. Try again.</string>
    <string name="category_color_slate">Blue gray</string>
    <string name="category_color_indigo">Indigo</string>
    <string name="category_color_teal">Teal</string>
    <string name="category_color_blue">Blue</string>
    <string name="category_color_green">Green</string>
    <string name="category_color_amber">Amber</string>
    <string name="category_color_rose">Rose</string>
    <string name="category_color_plum">Plum</string>
    <string name="category_icon_label">Label</string>
    <string name="category_icon_school">School</string>
    <string name="category_icon_groups">People</string>
    <string name="category_icon_work">Work</string>
    <string name="category_icon_home">Home</string>
    <string name="category_icon_event">Calendar</string>
    <string name="home_more_options">More options</string>
    <string name="home_all_categories">All</string>
    <string name="home_category_empty">No open tasks in this category</string>
    <plurals name="category_task_count">
        <item quantity="one">%d task</item>
        <item quantity="other">%d tasks</item>
    </plurals>
    <plurals name="category_delete_prompt">
        <item quantity="one">Choose what to do with the %d task in this category.</item>
        <item quantity="other">Choose what to do with the %d tasks in this category.</item>
    </plurals>
</resources>
```

### `app/src/main/res/values/task_details_strings.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="details_title">Task details</string>
    <string name="details_save">Save changes</string>
    <string name="details_saved">Changes saved</string>
    <string name="details_notes">Notes</string>
    <string name="details_completed">Completed</string>
    <string name="details_pick_deadline">Set deadline</string>
    <string name="details_clear_deadline">Clear deadline</string>
    <string name="details_date_time">%1$s at %2$s</string>
    <string name="details_subtasks">Subtasks</string>
    <string name="details_subtask_title">New subtask</string>
    <string name="details_subtask_add">Add subtask</string>
    <string name="details_subtask_check">Complete %1$s</string>
    <string name="details_subtask_delete">Delete %1$s</string>
    <string name="details_no_reminders">No reminders set</string>
</resources>
```

## Run checklist

1. On Home, open **⋮ → Categories → Add category**. Create **Studio** with the Rose color and Work icon. Tap it again to edit and save its name.
2. Use **+** to create a task in Studio with a future deadline. Add a second task in School. Tap the Studio filter, then **All**, to check that both views update.
3. Tap the Studio task to open **Task details**. Edit its title, notes, priority, deadline, or reminder options. Tap **Save changes**, then reopen the task and check the saved edits and reminder timestamps.
4. In **Subtasks**, add an item, check it, and delete it. Subtask changes save when you tap each control.
5. Back in Categories, delete Studio and select **Move to General**. The task should appear under General. With a category containing only test tasks, try **Delete tasks** and check that those tasks disappear.

Reply **done** when you’re ready for Phase 7, or paste any error you see.
