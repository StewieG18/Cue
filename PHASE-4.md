# Cue · Phase 4 — Add Task

Open Cue and tap **+**. Type a title and tap **Save task** for a quick entry. You can change the category, deadline, reminders, or priority in the same sheet.

The title is the only field you have to fill in. Cue uses the category from your last successful save, with **General** as the first-use choice. It selects **Today** using that category’s usual time and starts at **Medium** priority. Choose **No deadline** to clear the date.

## Files to add or edit

Use **Project** view in Android Studio so these paths match what you see.

| Path | Change |
| --- | --- |
| `gradle/libs.versions.toml` | Add JUnit to the version catalog. |
| `app/build.gradle.kts` | Use JUnit for local tests. |
| `app/src/main/java/com/jhouanese/cue/data/repository/TaskRepository.kt` | Save the task and its reminders together in a Room transaction. |
| `app/src/main/java/com/jhouanese/cue/domain/util/QuickPick.kt` | Resolve a quick pick into epoch milliseconds. |
| `app/src/main/java/com/jhouanese/cue/domain/util/ReminderTiming.kt` | Convert each reminder choice into a timestamp before the deadline. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/AddTaskViewModel.kt` | Validate the save, write it through the repository, and remember the category. |
| `app/src/main/java/com/jhouanese/cue/ui/components/DeadlineDialogs.kt` | Add the Material 3 date and time dialogs. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/AddTaskSheet.kt` | Add the form, chips, deadline preview, and Save action. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/HomeScreen.kt` | Open the working sheet from Home. |
| `app/src/main/java/com/jhouanese/cue/ui/navigation/CueNavHost.kt` | Create the Add Task ViewModel alongside the Home ViewModel. |
| `app/src/main/res/values/add_task_strings.xml` | Add the form labels. |
| `app/src/main/res/values/home_strings.xml` | Remove the two labels used by the Phase 3 placeholder. |
| `app/src/test/java/com/jhouanese/cue/domain/util/QuickPickTest.kt` | Test the quick-pick rules on the JVM. |

## How the choices work

- **Today** uses the category time, or one hour from now if that time has passed. That fallback can land tomorrow. **Tonight** means 8:00 PM and is hidden at and after 8:00 PM.
- **Tomorrow**, **This Friday**, and **Next week** use the category time. **This Friday** on a Friday means the following Friday. **Next week** means the next Monday.
- A category with a weekday adds **Next [day]** as the first chip. That chip means the next occurrence after today. The first-run **Meeting** category has no weekday, so it has no extra chip.
- **Custom** opens the date picker first, then the time picker. **Change time** keeps the selected date. The date picker reports its selected calendar day in UTC, and Cue applies the chosen time in the device time zone. Both the picker and the save check prevent past deadlines. These Material 3 picker and sheet APIs use `@OptIn`. [Date picker state](https://developer.android.com/reference/kotlin/androidx/compose/material3/DatePickerState), [Time picker dialogs](https://developer.android.com/develop/ui/compose/components/time-pickers-dialogs)
- The reminder choices start selected when their times are still in the future. Cue stores the reminder times with the task. Alarm scheduling and notification permissions belong to Phase 5. Phase 4 uses the existing Room schema.

## Edit the existing files

### `gradle/libs.versions.toml`

Add this line under `[versions]`.

```toml
junit4 = "4.13.2"
```

Add this line under `[libraries]`.

```toml
junit4 = { module = "junit:junit", version.ref = "junit4" }
```

### `app/build.gradle.kts`

Inside the app’s `dependencies` block, add this line after the Room compiler line.

```kotlin
    testImplementation(libs.junit4)
```

### `app/src/main/java/com/jhouanese/cue/data/repository/TaskRepository.kt`

Add this import beside the other data model imports.

```kotlin
import com.jhouanese.cue.data.local.Reminder
```

Insert this method immediately after `addTask`. Room rolls back the whole save if a write fails.

```kotlin
    suspend fun addTaskWithReminders(task: Task, triggerTimesMillis: List<Long>): Long {
        return database.withTransaction {
            val taskId = taskDao.insert(task)
            val reminderDao = database.reminderDao()
            for (triggerMillis in triggerTimesMillis) {
                reminderDao.insert(Reminder(taskId = taskId, triggerMillis = triggerMillis))
            }
            taskId
        }
    }
```

### `app/src/main/java/com/jhouanese/cue/ui/navigation/CueNavHost.kt`

Add these imports.

```kotlin
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import com.jhouanese.cue.ui.screens.AddTaskViewModel
```

Inside `CueNavHost`, add this line immediately after `val navController = rememberNavController()`.

```kotlin
    val applicationContext = LocalContext.current.applicationContext
```

Inside the `home` destination, replace `HomeScreen(homeViewModel)` with this block.

```kotlin
            val addTaskViewModel: AddTaskViewModel = viewModel {
                AddTaskViewModel(
                    repository,
                    applicationContext.getSharedPreferences("cue_preferences", Context.MODE_PRIVATE),
                )
            }
            HomeScreen(homeViewModel, addTaskViewModel)
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/HomeScreen.kt`

Remove these imports used by the old sheet.

```kotlin
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
```

Replace the `HomeScreen` declaration with this one.

```kotlin
fun HomeScreen(viewModel: HomeViewModel, addTaskViewModel: AddTaskViewModel) {
```

Inside the `if (addSheetOpen)` block, replace the `AddTaskSheet` call with this line.

```kotlin
        AddTaskSheet(viewModel = addTaskViewModel, onDismiss = { addSheetOpen = false })
```

Remove the old private `AddTaskSheet(onDismiss: () -> Unit)` function at the end of the file, including its `@OptIn` and `@Composable` annotations.

### `app/src/main/res/values/home_strings.xml`

Remove the two string elements named `home_add_task_phase_four` and `home_close`.

## Complete source for the new files

### `app/src/main/java/com/jhouanese/cue/domain/util/QuickPick.kt`

```kotlin
package com.jhouanese.cue.domain.util

import com.jhouanese.cue.data.local.Category
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

enum class QuickPickOption {
    TODAY,
    TONIGHT,
    TOMORROW,
    THIS_FRIDAY,
    NEXT_WEEK,
    NEXT_MEETING_DAY,
}

fun resolveQuickPick(option: QuickPickOption, category: Category, now: ZonedDateTime): Long {
    val today = now.toLocalDate()
    val defaultTime = LocalTime.of(category.defaultHour, category.defaultMinute)
    val zone = now.zone

    val deadline = when (option) {
        QuickPickOption.TODAY -> {
            val defaultDeadline = today.atTime(defaultTime).atZone(zone)
            if (defaultDeadline.isBefore(now)) now.plusHours(1) else defaultDeadline
        }
        QuickPickOption.TONIGHT -> today.atTime(20, 0).atZone(zone)
        QuickPickOption.TOMORROW -> today.plusDays(1).atTime(defaultTime).atZone(zone)
        QuickPickOption.THIS_FRIDAY -> today.with(TemporalAdjusters.next(DayOfWeek.FRIDAY))
            .atTime(defaultTime).atZone(zone)
        QuickPickOption.NEXT_WEEK -> today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
            .atTime(defaultTime).atZone(zone)
        QuickPickOption.NEXT_MEETING_DAY -> {
            val weekday = DayOfWeek.of(requireNotNull(category.meetingDayOfWeek))
            today.with(TemporalAdjusters.next(weekday)).atTime(defaultTime).atZone(zone)
        }
    }

    return deadline.toInstant().toEpochMilli()
}
```

### `app/src/main/java/com/jhouanese/cue/domain/util/ReminderTiming.kt`

```kotlin
package com.jhouanese.cue.domain.util

import java.time.Duration

enum class ReminderTiming(private val leadTime: Duration) {
    DAY_BEFORE(Duration.ofDays(1)),
    THREE_HOURS_BEFORE(Duration.ofHours(3)),
    AT_DEADLINE(Duration.ZERO),
    ;

    fun triggerMillis(deadlineMillis: Long): Long = deadlineMillis - leadTime.toMillis()
}
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/AddTaskViewModel.kt`

```kotlin
package com.jhouanese.cue.ui.screens

import android.content.SharedPreferences
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhouanese.cue.data.local.Priority
import com.jhouanese.cue.data.local.Task
import com.jhouanese.cue.data.repository.TaskRepository
import com.jhouanese.cue.domain.util.ReminderTiming
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AddTaskSaveState {
    IDLE,
    SAVING,
    SAVED,
    DEADLINE_PASSED,
    FAILED,
}

class AddTaskViewModel(
    private val repository: TaskRepository,
    private val preferences: SharedPreferences,
) : ViewModel() {
    val categories = repository.categories.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000L),
        emptyList(),
    )

    private val mutableSaveState = MutableStateFlow(AddTaskSaveState.IDLE)
    val saveState = mutableSaveState.asStateFlow()

    val lastUsedCategoryId: Long
        get() = preferences.getLong(LAST_USED_CATEGORY, 0L)

    fun save(
        title: String,
        categoryId: Long,
        deadlineMillis: Long?,
        priority: Priority,
        reminderChoices: List<ReminderTiming>,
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
            .map { it.triggerMillis(deadlineMillis) }
            .filter { it > nowMillis }

        mutableSaveState.value = AddTaskSaveState.SAVING
        viewModelScope.launch {
            try {
                repository.addTaskWithReminders(
                    task = Task(
                        title = trimmedTitle,
                        categoryId = categoryId,
                        deadlineMillis = deadlineMillis,
                        priority = priority,
                        createdAt = nowMillis,
                    ),
                    triggerTimesMillis = triggers,
                )
                preferences.edit().putLong(LAST_USED_CATEGORY, categoryId).apply()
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
```

### `app/src/main/java/com/jhouanese/cue/ui/components/DeadlineDialogs.kt`

```kotlin
package com.jhouanese.cue.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.getSelectedDate
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jhouanese.cue.R
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeadlineDateDialog(
    today: LocalDate,
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onDateSelected: (LocalDate) -> Unit,
) {
    val firstSelectableMillis = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val selectableDates = remember(firstSelectableMillis) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                return utcTimeMillis >= firstSelectableMillis
            }
        }
    }
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        yearRange = today.year..maxOf(today.year + 100, initialDate.year),
        selectableDates = selectableDates,
    )
    val selectedDate = pickerState.getSelectedDate()?.takeUnless { it.isBefore(today) }

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = selectedDate != null,
                onClick = { selectedDate?.let(onDateSelected) },
            ) {
                Text(stringResource(R.string.add_task_next))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.add_task_cancel)) }
        },
    ) {
        DatePicker(state = pickerState)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeadlineTimeDialog(
    date: LocalDate,
    initialTime: LocalTime,
    now: ZonedDateTime,
    onDismiss: () -> Unit,
    onTimeSelected: (Long) -> Unit,
) {
    val context = LocalContext.current
    val pickerState = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = DateFormat.is24HourFormat(context),
    )
    val selectedDeadline = date.atTime(pickerState.hour, pickerState.minute)
        .atZone(now.zone).toInstant().toEpochMilli()
    val isPast = selectedDeadline < now.toInstant().toEpochMilli()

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
                if (isPast) {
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
                        enabled = !isPast,
                        onClick = {
                            if (selectedDeadline >= System.currentTimeMillis()) {
                                onTimeSelected(selectedDeadline)
                            }
                        },
                    ) {
                        Text(stringResource(R.string.add_task_set_time))
                    }
                }
            }
        }
    }
}
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/AddTaskSheet.kt`

```kotlin
package com.jhouanese.cue.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.Priority
import com.jhouanese.cue.domain.util.QuickPickOption
import com.jhouanese.cue.domain.util.ReminderTiming
import com.jhouanese.cue.domain.util.resolveQuickPick
import com.jhouanese.cue.ui.components.DeadlineDateDialog
import com.jhouanese.cue.ui.components.DeadlineTimeDialog
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.TimeZone
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddTaskSheet(viewModel: AddTaskViewModel, onDismiss: () -> Unit) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val saveState by viewModel.saveState.collectAsStateWithLifecycle()
    val lastUsedCategoryId = remember { viewModel.lastUsedCategoryId }
    val now by produceState(initialValue = ZonedDateTime.now()) {
        while (true) {
            delay(1_000L)
            value = ZonedDateTime.now()
        }
    }
    val nowMillis = now.toInstant().toEpochMilli()
    val today = now.toLocalDate()

    var title by rememberSaveable { mutableStateOf("") }
    var selectedCategoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var quickPick by rememberSaveable { mutableStateOf<QuickPickOption?>(QuickPickOption.TODAY) }
    var quickPickTime by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var customDeadline by rememberSaveable { mutableStateOf<Long?>(null) }
    var priority by rememberSaveable { mutableStateOf(Priority.MEDIUM) }
    var reminderChoices by rememberSaveable { mutableStateOf(ReminderTiming.entries.toList()) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var timePickerDate by rememberSaveable { mutableStateOf<Long?>(null) }

    val category = categories.firstOrNull { it.id == selectedCategoryId }
        ?: categories.firstOrNull { it.id == lastUsedCategoryId }
        ?: categories.firstOrNull { it.name == "General" }
        ?: categories.firstOrNull()
    val meetingWeekday = category?.meetingDayOfWeek?.takeIf { it in 1..7 }?.let(DayOfWeek::of)
    val selectedPick = if (quickPick == QuickPickOption.NEXT_MEETING_DAY && meetingWeekday == null) {
        QuickPickOption.TODAY
    } else {
        quickPick
    }
    val deadlineMillis = if (category != null && selectedPick != null) {
        resolveQuickPick(selectedPick, category, Instant.ofEpochMilli(quickPickTime).atZone(now.zone))
    } else {
        customDeadline
    }
    val deadline = deadlineMillis?.let { Instant.ofEpochMilli(it).atZone(now.zone) }
    val deadlinePassed = deadlineMillis != null && deadlineMillis < nowMillis
    val canChooseTonight = category != null &&
        resolveQuickPick(QuickPickOption.TONIGHT, category, now) > nowMillis
    val saving = saveState == AddTaskSaveState.SAVING
    val focusManager = LocalFocusManager.current
    val titleFocus = remember { FocusRequester() }
    val locale = LocalConfiguration.current.locales[0]

    LaunchedEffect(saveState) {
        if (saveState == AddTaskSaveState.SAVED) {
            viewModel.resetSaveResult()
            onDismiss()
        }
    }

    fun dismissSheet() {
        if (saving) return
        viewModel.resetSaveResult()
        onDismiss()
    }

    fun selectQuickPick(option: QuickPickOption) {
        focusManager.clearFocus()
        quickPickTime = System.currentTimeMillis()
        quickPick = option
        customDeadline = null
        viewModel.resetSaveResult()
    }

    ModalBottomSheet(
        onDismissRequest = ::dismissSheet,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetGesturesEnabled = !saving,
    ) {
        LaunchedEffect(Unit) {
            if (!showDatePicker && timePickerDate == null && title.isEmpty()) {
                titleFocus.requestFocus()
            }
        }

        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text(
                text = stringResource(R.string.home_add_task),
                style = MaterialTheme.typography.headlineSmall,
            )
            Column(
                modifier = Modifier.weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth().focusRequester(titleFocus),
                    label = { Text(stringResource(R.string.add_task_title)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                )

                Column {
                    FieldLabel(R.string.add_task_category)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (choice in categories) {
                            FilterChip(
                                selected = choice.id == category?.id,
                                enabled = !saving,
                                onClick = {
                                    if (choice.id != category?.id) {
                                        selectedCategoryId = choice.id
                                        quickPickTime = System.currentTimeMillis()
                                        if (quickPick == QuickPickOption.NEXT_MEETING_DAY &&
                                            choice.meetingDayOfWeek == null
                                        ) {
                                            quickPick = QuickPickOption.TODAY
                                        }
                                        viewModel.resetSaveResult()
                                    }
                                },
                                label = { Text(choice.name) },
                            )
                        }
                    }
                }

                Column {
                    FieldLabel(R.string.add_task_deadline)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (meetingWeekday != null) {
                            val weekday = meetingWeekday.getDisplayName(TextStyle.FULL, locale)
                            QuickPickChip(
                                option = QuickPickOption.NEXT_MEETING_DAY,
                                label = stringResource(R.string.add_task_next_day, weekday),
                                selected = selectedPick,
                                enabled = !saving,
                                onSelect = ::selectQuickPick,
                            )
                        }
                        QuickPickChip(QuickPickOption.TODAY, stringResource(R.string.home_today), selectedPick,
                            !saving && category != null, ::selectQuickPick)
                        if (canChooseTonight) {
                            QuickPickChip(QuickPickOption.TONIGHT, stringResource(R.string.add_task_tonight),
                                selectedPick, !saving, ::selectQuickPick)
                        }
                        QuickPickChip(QuickPickOption.TOMORROW, stringResource(R.string.home_tomorrow),
                            selectedPick, !saving && category != null, ::selectQuickPick)
                        QuickPickChip(QuickPickOption.THIS_FRIDAY, stringResource(R.string.add_task_this_friday),
                            selectedPick, !saving && category != null, ::selectQuickPick)
                        QuickPickChip(QuickPickOption.NEXT_WEEK, stringResource(R.string.add_task_next_week),
                            selectedPick, !saving && category != null, ::selectQuickPick)
                        FilterChip(
                            selected = customDeadline != null,
                            enabled = !saving && category != null,
                            onClick = {
                                focusManager.clearFocus()
                                showDatePicker = true
                            },
                            label = { Text(stringResource(R.string.add_task_custom)) },
                        )
                        FilterChip(
                            selected = quickPick == null && customDeadline == null,
                            enabled = !saving,
                            onClick = {
                                focusManager.clearFocus()
                                quickPick = null
                                customDeadline = null
                                viewModel.resetSaveResult()
                            },
                            label = { Text(stringResource(R.string.home_no_deadline)) },
                        )
                    }
                    if (deadline != null) {
                        FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = deadlinePreview(deadline, today),
                                color = if (deadlinePassed) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            TextButton(
                                enabled = !saving,
                                onClick = {
                                    focusManager.clearFocus()
                                    timePickerDate = deadline.toLocalDate().toEpochDay()
                                },
                            ) {
                                Text(stringResource(R.string.add_task_change_time))
                            }
                        }
                    }
                    if (deadlinePassed || saveState == AddTaskSaveState.DEADLINE_PASSED) {
                        Text(
                            text = stringResource(R.string.add_task_past_deadline),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                Column {
                    FieldLabel(R.string.add_task_reminders)
                    if (deadlineMillis == null) {
                        Text(stringResource(R.string.add_task_reminders_need_deadline))
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (timing in ReminderTiming.entries) {
                                val available = timing.triggerMillis(deadlineMillis) > nowMillis
                                val label = when (timing) {
                                    ReminderTiming.DAY_BEFORE -> R.string.add_task_reminder_day
                                    ReminderTiming.THREE_HOURS_BEFORE -> R.string.add_task_reminder_hours
                                    ReminderTiming.AT_DEADLINE -> R.string.add_task_reminder_at
                                }
                                FilterChip(
                                    selected = available && timing in reminderChoices,
                                    enabled = !saving && available,
                                    onClick = {
                                        reminderChoices = if (timing in reminderChoices) {
                                            reminderChoices - timing
                                        } else {
                                            reminderChoices + timing
                                        }
                                    },
                                    label = { Text(stringResource(label)) },
                                )
                            }
                        }
                    }
                }

                Column {
                    FieldLabel(R.string.add_task_priority)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (choice in Priority.entries) {
                            val label = when (choice) {
                                Priority.LOW -> R.string.add_task_priority_low
                                Priority.MEDIUM -> R.string.add_task_priority_medium
                                Priority.HIGH -> R.string.add_task_priority_high
                            }
                            FilterChip(
                                selected = choice == priority,
                                enabled = !saving,
                                onClick = { priority = choice },
                                label = { Text(stringResource(label)) },
                            )
                        }
                    }
                }

                if (saveState == AddTaskSaveState.FAILED) {
                    Text(
                        text = stringResource(R.string.add_task_save_failed),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = ::dismissSheet, enabled = !saving) {
                    Text(stringResource(R.string.add_task_cancel))
                }
                Button(
                    enabled = title.isNotBlank() && category != null && !deadlinePassed && !saving,
                    onClick = {
                        category?.let {
                            viewModel.save(title, it.id, deadlineMillis, priority, reminderChoices)
                        }
                    },
                ) {
                    Text(stringResource(if (saving) R.string.add_task_saving else R.string.add_task_save))
                }
            }
        }
    }

    if (showDatePicker) {
        DeadlineDateDialog(
            today = today,
            initialDate = maxOf(today, deadline?.toLocalDate() ?: today),
            onDismiss = { showDatePicker = false },
            onDateSelected = {
                showDatePicker = false
                timePickerDate = it.toEpochDay()
            },
        )
    }

    if (timePickerDate != null && category != null) {
        val date = LocalDate.ofEpochDay(checkNotNull(timePickerDate))
        val defaultTime = LocalTime.of(category.defaultHour, category.defaultMinute)
        val currentTime = deadline?.takeIf { it.toLocalDate() == date }?.toLocalTime() ?: defaultTime
        val nextMinute = now.plusMinutes(1).truncatedTo(ChronoUnit.MINUTES)
        val initialTime = if (date.atTime(currentTime).atZone(now.zone).isBefore(now) &&
            nextMinute.toLocalDate() == date
        ) {
            nextMinute.toLocalTime()
        } else {
            currentTime
        }
        DeadlineTimeDialog(
            date = date,
            initialTime = initialTime,
            now = now,
            onDismiss = { timePickerDate = null },
            onTimeSelected = {
                quickPick = null
                customDeadline = it
                timePickerDate = null
                viewModel.resetSaveResult()
            },
        )
    }
}

@Composable
private fun QuickPickChip(
    option: QuickPickOption,
    label: String,
    selected: QuickPickOption?,
    enabled: Boolean,
    onSelect: (QuickPickOption) -> Unit,
) {
    FilterChip(
        selected = selected == option,
        onClick = { onSelect(option) },
        enabled = enabled,
        label = { Text(label) },
    )
}

@Composable
private fun FieldLabel(label: Int) {
    Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
}

@Composable
private fun deadlinePreview(deadline: ZonedDateTime, today: LocalDate): String {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val datePattern = if (deadline.year == today.year) "EEEMMMd" else "yEEEMMMd"
    val localizedPattern = DateFormat.getBestDateTimePattern(locale, datePattern)
    val date = deadline.format(DateTimeFormatter.ofPattern(localizedPattern, locale))
    val timeFormat = DateFormat.getTimeFormat(context).apply {
        timeZone = TimeZone.getTimeZone(deadline.zone)
    }
    val time = timeFormat.format(Date.from(deadline.toInstant()))
    return stringResource(R.string.add_task_deadline_preview, date, time)
}
```

### `app/src/main/res/values/add_task_strings.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="add_task_title">Title</string>
    <string name="add_task_category">Category</string>
    <string name="add_task_deadline">Deadline</string>
    <string name="add_task_tonight">Tonight</string>
    <string name="add_task_this_friday">This Friday</string>
    <string name="add_task_next_week">Next week</string>
    <string name="add_task_next_day">Next %1$s</string>
    <string name="add_task_custom">Custom</string>
    <string name="add_task_deadline_preview">Due %1$s at %2$s</string>
    <string name="add_task_change_time">Change time</string>
    <string name="add_task_select_time">Select time</string>
    <string name="add_task_set_time">Set time</string>
    <string name="add_task_next">Next</string>
    <string name="add_task_past_deadline">Choose a deadline in the future.</string>
    <string name="add_task_reminders">Reminders</string>
    <string name="add_task_reminders_need_deadline">Choose a deadline to set reminders.</string>
    <string name="add_task_reminder_day">1 day before</string>
    <string name="add_task_reminder_hours">3 hours before</string>
    <string name="add_task_reminder_at">At deadline</string>
    <string name="add_task_priority">Priority</string>
    <string name="add_task_priority_low">Low</string>
    <string name="add_task_priority_medium">Medium</string>
    <string name="add_task_priority_high">High</string>
    <string name="add_task_save_failed">Couldn’t save the task. Try again.</string>
    <string name="add_task_cancel">Cancel</string>
    <string name="add_task_save">Save task</string>
    <string name="add_task_saving">Saving…</string>
</resources>
```

### `app/src/test/java/com/jhouanese/cue/domain/util/QuickPickTest.kt`

```kotlin
package com.jhouanese.cue.domain.util

import com.jhouanese.cue.data.local.Category
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class QuickPickTest {
    private val manila = ZoneId.of("Asia/Manila")
    private val general = Category(name = "General", colorHex = "#546E7A", iconName = "label",
        defaultHour = 18, defaultMinute = 0)
    private val school = general.copy(name = "School", defaultHour = 23, defaultMinute = 59)
    private val meeting = general.copy(name = "Meeting", defaultHour = 9, defaultMinute = 0,
        meetingDayOfWeek = DayOfWeek.TUESDAY.value)

    @Test
    fun `today uses each category default time`() {
        val now = inManila("2026-12-09T08:00")
        assertDeadline(QuickPickOption.TODAY, general, now, "2026-12-09T18:00")
        assertDeadline(QuickPickOption.TODAY, school, now, "2026-12-09T23:59")
        assertDeadline(QuickPickOption.TODAY, meeting, now, "2026-12-09T09:00")
    }

    @Test
    fun `today keeps a default time that has exactly arrived`() {
        assertDeadline(QuickPickOption.TODAY, general, inManila("2026-12-09T18:00"),
            "2026-12-09T18:00")
    }

    @Test
    fun `today moves one hour ahead after the default has passed`() {
        assertDeadline(QuickPickOption.TODAY, general, inManila("2026-12-09T18:12:35"),
            "2026-12-09T19:12:35")
        assertDeadline(QuickPickOption.TODAY, general, inManila("2026-12-09T23:50"),
            "2026-12-10T00:50")
    }

    @Test
    fun `tonight resolves to 8 PM on the same date even after the cutoff`() {
        assertDeadline(QuickPickOption.TONIGHT, school, inManila("2026-12-09T17:00"),
            "2026-12-09T20:00")
        assertDeadline(QuickPickOption.TONIGHT, school, inManila("2026-12-09T21:05"),
            "2026-12-09T20:00")
    }

    @Test
    fun `tomorrow uses the local calendar date and category time`() {
        assertDeadline(QuickPickOption.TOMORROW, school, inManila("2026-12-10T00:15"),
            "2026-12-11T23:59")
    }

    @Test
    fun `this Friday is the upcoming Friday and skips the current Friday`() {
        assertDeadline(QuickPickOption.THIS_FRIDAY, school, inManila("2026-12-10T14:00"),
            "2026-12-11T23:59")
        assertDeadline(QuickPickOption.THIS_FRIDAY, school, inManila("2026-12-11T08:00"),
            "2026-12-18T23:59")
    }

    @Test
    fun `next week starts on the next Monday`() {
        assertDeadline(QuickPickOption.NEXT_WEEK, general, inManila("2026-12-13T21:00"),
            "2026-12-14T18:00")
        assertDeadline(QuickPickOption.NEXT_WEEK, general, inManila("2026-12-14T07:00"),
            "2026-12-21T18:00")
    }

    @Test
    fun `next meeting uses the ISO weekday and skips the current meeting weekday`() {
        assertDeadline(QuickPickOption.NEXT_MEETING_DAY, meeting, inManila("2026-12-14T15:00"),
            "2026-12-15T09:00")
        assertDeadline(QuickPickOption.NEXT_MEETING_DAY, meeting, inManila("2026-12-15T08:00"),
            "2026-12-22T09:00")
    }

    @Test
    fun `next meeting requires a configured weekday`() {
        assertThrows(IllegalArgumentException::class.java) {
            resolveQuickPick(QuickPickOption.NEXT_MEETING_DAY, general, inManila("2026-12-09T08:00"))
        }
    }

    @Test
    fun `tomorrow follows the provided zone near UTC midnight`() {
        val moment = Instant.parse("2026-12-10T01:00:00Z")
        val losAngeles = ZoneId.of("America/Los_Angeles")
        assertDeadline(QuickPickOption.TOMORROW, general, moment.atZone(losAngeles),
            "2026-12-10T18:00")
        assertDeadline(QuickPickOption.TOMORROW, general, moment.atZone(manila),
            "2026-12-11T18:00")
    }

    @Test
    fun `daylight saving transition preserves local deadlines and the full fallback hour`() {
        val newYork = ZoneId.of("America/New_York")
        val beforeChange = LocalDateTime.parse("2026-03-07T19:00").atZone(newYork)
        assertDeadline(QuickPickOption.TOMORROW, meeting, beforeChange, "2026-03-08T09:00")

        val earlyCategory = general.copy(defaultHour = 0)
        val duringChange = LocalDateTime.parse("2026-03-08T01:30").atZone(newYork)
        assertDeadline(QuickPickOption.TODAY, earlyCategory, duringChange, "2026-03-08T03:30")
    }

    private fun inManila(value: String): ZonedDateTime = LocalDateTime.parse(value).atZone(manila)

    private fun assertDeadline(
        option: QuickPickOption,
        category: Category,
        now: ZonedDateTime,
        expected: String,
    ) {
        val expectedMillis = LocalDateTime.parse(expected).atZone(now.zone).toInstant().toEpochMilli()
        assertEquals(expectedMillis, resolveQuickPick(option, category, now))
    }
}
```

## Run the Phase 4 check

1. In Android Studio, sync Gradle and run the **app** configuration. Tap **+** and try entering just a title. The preview shows what will be saved.
2. Create a separate task for each visible quick pick. Compare the preview with the deadline on Home after saving.
3. Use **Custom** to pick a future date, then set a time. Reopen the sheet for another task and use **Change time** to keep the date while changing only the time.
4. Run the unit tests from Android Studio by opening `QuickPickTest.kt` and clicking the green run icon next to the class. You can also run this from PowerShell in the project root.

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

- [ ] **Today**, **Tomorrow**, **This Friday**, **Next week**, and **Tonight** when available save the previewed deadlines.
- [ ] **Custom** opens the date picker before the time picker. Past dates and times cannot be confirmed.
- [ ] Choosing **No deadline** saves an undated task, and choosing **High** shows High priority on Home.
- [ ] After saving in **School**, opening a new sheet starts with **School** selected.
- [ ] Reminder times that have passed are unavailable. The tests in `QuickPickTest.kt` pass.

Reply **done** when the checks pass, or paste the first error from **Build** or **Logcat**.
