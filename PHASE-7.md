# Cue · Phase 7 — Calendar, search, and settings

Use the calendar and magnifier buttons at the top of Home. The calendar uses the device time zone and the locale’s first day of the week. A dot marks any day with a deadline, including completed tasks. Tap a day to see its tasks, or tap **Today** to jump back. Search matches part of a title and includes completed tasks. Both screens open the same Task details editor.

Open **⋮ → Settings** to choose System, Light, or Dark. **Default reminders** controls the choices preselected on new deadlines. Unselect all three to start with no reminders. **Default time by category** changes the time offered by quick picks for that category, including General, School, Meeting, and any category you add. Saved task deadlines and reminders change only when you edit the task itself.

A brief check mark plays when Cue saves a completion on Home or in Task details. Home still offers **Undo**. Calendar days announce the full date and task count and reserve at least 48 dp for taps. On very narrow screens, the month grid scrolls horizontally to preserve those targets. [Compose accessibility defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults)

## Files to add or edit

Use **Project** view in Android Studio to follow these paths. Phase 7 uses the current Room schema, dependencies, and permissions.

| Path | Change |
| --- | --- |
| `app/src/main/AndroidManifest.xml` | Allow the window to resize when the keyboard appears. |
| `app/src/main/java/com/jhouanese/cue/CueApplication.kt` | Share preferences and provide the saved reminder defaults to the repository. |
| `app/src/main/java/com/jhouanese/cue/MainActivity.kt` | Read the theme preference and match system bar icon colors. |
| `app/src/main/java/com/jhouanese/cue/data/local/CategoryDao.kt` | Update the default time without rewriting other category fields. |
| `app/src/main/java/com/jhouanese/cue/data/repository/TaskRepository.kt` | Use reminder preferences and support title search across Unicode text. |
| `app/src/main/java/com/jhouanese/cue/ui/theme/Theme.kt` | Support System, Light, and Dark while keeping dynamic colors. |
| `app/src/main/java/com/jhouanese/cue/ui/navigation/CueNavHost.kt` | Wire Calendar, Search, and Settings into the existing task editor. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/HomeViewModel.kt` | Send an animation event when a task completion is saved. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/HomeScreen.kt` | Add Calendar, Search, Settings, and completion feedback. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/AddTaskViewModel.kt` | Expose the reminder defaults to the sheet. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/AddTaskSheet.kt` | Preselect the configured reminders for new tasks. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/TaskDetailsViewModel.kt` | Expose the configured defaults and emit completion feedback. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/TaskDetailsScreen.kt` | Use reminder defaults for a first deadline and show completion feedback. |
| `app/src/main/java/com/jhouanese/cue/ui/components/TaskRow.kt` | Share a read-only task list row between Calendar and Search. |
| `app/src/main/java/com/jhouanese/cue/ui/components/ReminderTimingChips.kt` | Share the regular reminder labels with Settings. |
| `app/src/main/java/com/jhouanese/cue/data/preferences/CueSettings.kt` | Read and save the local theme and reminder choices. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/CalendarViewModel.kt` | Load tasks for the selected calendar month. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/CalendarScreen.kt` | Draw the month grid and selected day’s task list. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/SearchViewModel.kt` | Keep the title query and its matching tasks in sync. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/SearchScreen.kt` | Display the title field and search results. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/SettingsViewModel.kt` | Apply theme, reminder, and default-time changes. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/SettingsScreen.kt` | Draw the preferences screen. |
| `app/src/main/java/com/jhouanese/cue/ui/components/CompletionCelebration.kt` | Animate a brief check mark after completion. |
| `app/src/main/java/com/jhouanese/cue/ui/components/CueScreenBar.kt` | Draw a titled app bar with an accessible Back button. |
| `app/src/main/res/drawable/ic_search.xml` | Draw the search icon. |
| `app/src/main/res/drawable/ic_arrow_back.xml` | Draw a direction-aware navigation arrow. |
| `app/src/main/res/values/phase_seven_strings.xml` | Supply text and pluralized date labels for the new screens. |

## Edit the existing files

### `app/src/main/AndroidManifest.xml`

Add the following attribute to the `.MainActivity` element so the search field and list can respond when the keyboard opens.

```xml
            android:windowSoftInputMode="adjustResize"
```

### `app/src/main/java/com/jhouanese/cue/CueApplication.kt`

Add the `CueSettings` import. Add these properties at the top of `CueApplication` so the screens use the same preference file that already stores the last category.

```kotlin
import com.jhouanese.cue.data.preferences.CueSettings
```

```kotlin
    internal val preferences by lazy { getSharedPreferences("cue_preferences", MODE_PRIVATE) }
    internal val settings by lazy { CueSettings(preferences) }
```

Replace the `taskRepository` property to pass in the current reminder defaults.

```kotlin
    val taskRepository by lazy {
        TaskRepository(AppDatabase.getInstance(this), reminderScheduler, reminderNotifications) {
            settings.state.value.defaultReminders
        }
    }
```

### `app/src/main/java/com/jhouanese/cue/MainActivity.kt`

Add these imports. Inside `setContent`, replace the `CueTheme {` line with the block below. Keep the `CueNavHost` call inside the theme.

```kotlin
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jhouanese.cue.ui.theme.cueUsesDarkTheme
```

```kotlin
            val preferences by cueApplication.settings.state.collectAsStateWithLifecycle()
            val dark = cueUsesDarkTheme(preferences.theme)
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            CueTheme(mode = preferences.theme) {
```

### `app/src/main/java/com/jhouanese/cue/data/local/CategoryDao.kt`

Add this query after `update`.

```kotlin
    @Query("UPDATE categories SET defaultHour = :hour, defaultMinute = :minute WHERE id = :categoryId")
    suspend fun updateDefaultTime(categoryId: Long, hour: Int, minute: Int): Int
```

### `app/src/main/java/com/jhouanese/cue/data/repository/TaskRepository.kt`

Add these imports and add the new callback to the constructor after `notifications`.

```kotlin
import java.time.LocalTime
import kotlinx.coroutines.flow.map
```

```kotlin
    private val defaultReminders: () -> List<ReminderTiming> = { ReminderTiming.entries },
```

Replace `searchByTitle`. This keeps the existing task order and matches case in titles with accented characters as well as ASCII.

```kotlin
    fun searchByTitle(query: String): Flow<List<TaskWithCategory>> {
        val fragment = query.trim()
        return tasks.map { items -> items.filter { it.task.title.contains(fragment, ignoreCase = true) } }
    }
```

Insert `setCategoryDefaultTime` before `deleteCategory`. In `addTask`, use `defaultReminders().map { it.triggerMillis(deadline) }` to calculate the initial triggers.

```kotlin
    suspend fun setCategoryDefaultTime(categoryId: Long, time: LocalTime): Boolean {
        return categoryDao.updateDefaultTime(categoryId, time.hour, time.minute) > 0
    }
```

In `updateTaskAndAlarms`, replace the `desiredTriggers` declaration with this block. When a task gets its first deadline, Cue uses the app defaults. When a saved deadline moves, Cue carries forward that task’s selected regular reminders.

```kotlin
        val desiredTriggers = if (newDeadline != null && (deadlineChanged || reminderChoices != null)) {
            val choices = reminderChoices ?: if (oldDeadline == null) defaultReminders()
                else selectedReminderTimings(oldDeadline, oldTriggers)
            choices
                .map { it.triggerMillis(newDeadline) }
                .toSet()
        } else {
            emptySet()
        }
```

### `app/src/main/java/com/jhouanese/cue/ui/theme/Theme.kt`

Add the import below. Replace the declaration and first line of `CueTheme` with these two lines. Keep the existing color scheme selection. Add `cueUsesDarkTheme` below `CueTheme`.

```kotlin
import com.jhouanese.cue.data.preferences.CueThemeMode
```

```kotlin
fun CueTheme(mode: CueThemeMode = CueThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val darkTheme = cueUsesDarkTheme(mode)
```

```kotlin
@Composable
internal fun cueUsesDarkTheme(mode: CueThemeMode): Boolean = when (mode) {
    CueThemeMode.SYSTEM -> isSystemInDarkTheme()
    CueThemeMode.LIGHT -> false
    CueThemeMode.DARK -> true
}
```

### `app/src/main/java/com/jhouanese/cue/ui/navigation/CueNavHost.kt`

Remove `import android.content.Context` and add these imports.

```kotlin
import androidx.lifecycle.createSavedStateHandle
import com.jhouanese.cue.ui.screens.CalendarScreen
import com.jhouanese.cue.ui.screens.CalendarViewModel
import com.jhouanese.cue.ui.screens.SearchScreen
import com.jhouanese.cue.ui.screens.SearchViewModel
import com.jhouanese.cue.ui.screens.SettingsScreen
import com.jhouanese.cue.ui.screens.SettingsViewModel
```

Add the shared navigation callbacks after `val repository` and before `NavHost`.

```kotlin
    val openTask: (Long) -> Unit = { taskId ->
        navController.navigate("task/$taskId") { launchSingleTop = true }
    }
    val goBack: () -> Unit = { navController.popBackStack() }
```

Replace the initializer for `addTaskViewModel` inside the Home destination.

```kotlin
            val addTaskViewModel: AddTaskViewModel = viewModel {
                AddTaskViewModel(
                    repository,
                    application.preferences,
                    application.settings,
                )
            }
```

In `HomeScreen`, replace the old `onOpenTask` callback at the end of the call with these four arguments. Keep the Reminders and Categories callbacks above them.

```kotlin
                onOpenCalendar = {
                    navController.navigate("calendar") { launchSingleTop = true }
                },
                onSearch = {
                    navController.navigate("search") { launchSingleTop = true }
                },
                onSettings = {
                    navController.navigate("settings") { launchSingleTop = true }
                },
                onOpenTask = openTask,
```

Insert these destinations before `composable("categories")`. Change `onBack` in the Categories and Reminders destinations to `onBack = goBack`.

```kotlin
        composable("calendar") {
            val model: CalendarViewModel = viewModel { CalendarViewModel(repository, createSavedStateHandle()) }
            CalendarScreen(model, onBack = goBack, onOpenTask = openTask)
        }
        composable("search") {
            val model: SearchViewModel = viewModel { SearchViewModel(repository, createSavedStateHandle()) }
            SearchScreen(model, onBack = goBack, onOpenTask = openTask)
        }
        composable("settings") {
            val model: SettingsViewModel = viewModel { SettingsViewModel(application.settings, repository) }
            SettingsScreen(model, onBack = goBack)
        }
```

Inside the Task details destination, keep the `taskId` lookup and replace the ViewModel initializer and screen call with this block.

```kotlin
            val detailsViewModel: TaskDetailsViewModel = viewModel {
                TaskDetailsViewModel(repository, taskId, application.settings)
            }
            TaskDetailsScreen(detailsViewModel, onBack = goBack)
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/HomeViewModel.kt`

Add the flow imports below. Add the completion flow below `categoryFilter`. In the successful `if (repository.completeTask(taskId, completedAt))` block, add `mutableCompletions.tryEmit(Unit)` before `enqueue`.

```kotlin
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
```

```kotlin
    private val mutableCompletions = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val completions = mutableCompletions.asSharedFlow()
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/HomeScreen.kt`

Add these imports and the three callback parameters before `onOpenTask`.

```kotlin
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import com.jhouanese.cue.ui.components.CompletionCelebration
```

```kotlin
    onOpenCalendar: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
```

At the start of the top bar’s `actions`, before Reminders, insert the following icon buttons. Change the `HomeMoreMenu` call to `HomeMoreMenu(onManageCategories, onSettings)`.

```kotlin
                    IconButton(onClick = onOpenCalendar) {
                        Icon(
                            painterResource(R.drawable.ic_category_event),
                            contentDescription = stringResource(R.string.calendar_title),
                        )
                    }
                    IconButton(onClick = onSearch) {
                        Icon(
                            painterResource(R.drawable.ic_search),
                            contentDescription = stringResource(R.string.search_title),
                        )
                    }
```

At the end of the `Scaffold` content lambda, after the task-list `Column`, add this decorative layer.

```kotlin
        Box(Modifier.fillMaxWidth().padding(padding), contentAlignment = Alignment.TopCenter) {
            CompletionCelebration(viewModel.completions)
        }
```

Change the `HomeMoreMenu` signature to `private fun HomeMoreMenu(onManageCategories: () -> Unit, onSettings: () -> Unit)`. In `DropdownMenu`, insert this item before `DatabaseCheckButton`.

```kotlin
            DropdownMenuItem(
                text = { Text(stringResource(R.string.settings_title)) },
                onClick = {
                    expanded = false
                    onSettings()
                },
            )
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/AddTaskViewModel.kt`

Add these imports and replace the class declaration through the first property with this block. In `save`, replace the old preference write with `preferences.edit { putLong(LAST_USED_CATEGORY, categoryId) }`.

```kotlin
import androidx.core.content.edit
import com.jhouanese.cue.data.preferences.CueSettings
```

```kotlin
class AddTaskViewModel internal constructor(
    private val repository: TaskRepository,
    private val preferences: SharedPreferences,
    settings: CueSettings,
) : ViewModel() {
    internal val defaults = settings.state
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/AddTaskSheet.kt`

Collect defaults immediately after `val saveState`. Replace the old `var reminderChoices` with the two lines below. Change `onChoicesChanged` in `ReminderTimingChips` to `onChoicesChanged = { editedReminderChoices = it }`.

```kotlin
    val defaults by viewModel.defaults.collectAsStateWithLifecycle()
```

```kotlin
    var editedReminderChoices by rememberSaveable { mutableStateOf<List<ReminderTiming>?>(null) }
    val reminderChoices = editedReminderChoices ?: defaults.defaultReminders
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/TaskDetailsViewModel.kt`

Add these imports. Add `settings: CueSettings,` after `taskId` and insert the following properties before `val state`.

```kotlin
import com.jhouanese.cue.data.preferences.CueSettings
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
```

```kotlin
    val defaults = settings.state
    private val mutableCompletions = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val completions = mutableCompletions.asSharedFlow()
```

Replace `setDone` with this version to report a completion only when Room saves it.

```kotlin
    fun setDone(done: Boolean) = write {
        if (done) {
            if (repository.completeTask(taskId, System.currentTimeMillis())) {
                mutableCompletions.tryEmit(Unit)
                mutableMessage.value = R.string.home_task_completed
            }
        } else {
            repository.reopenTask(taskId)
        }
    }
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/TaskDetailsScreen.kt`

Add these imports. Collect defaults inside `TaskDetailsEditor`, after `subtaskTitle`. Replace `savedReminderChoices` with the two lines below.

```kotlin
import androidx.compose.foundation.layout.imePadding
import com.jhouanese.cue.ui.components.CompletionCelebration
```

```kotlin
    val defaults by viewModel.defaults.collectAsStateWithLifecycle()
```

```kotlin
    val savedReminderChoices = if (task.deadlineMillis == null) defaults.defaultReminders
        else selectedReminderTimings(task.deadlineMillis, details.reminders.map { it.triggerMillis })
```

Add `.imePadding()` to the `LazyColumn` modifier in `TaskDetailsEditor`. After that `LazyColumn`, inside the same `Scaffold` content lambda, add the animation layer.

```kotlin
        Box(Modifier.fillMaxWidth().padding(padding), contentAlignment = Alignment.TopCenter) {
            CompletionCelebration(viewModel.completions)
        }
```

### `app/src/main/java/com/jhouanese/cue/ui/components/TaskRow.kt`

Add these imports. Insert `TaskSummaryRow` before `CategoryChip`. Search and Calendar share the category badge and date formatting used on Home.

```kotlin
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
```

```kotlin
@Composable
internal fun TaskSummaryRow(
    item: TaskWithCategory,
    localDate: LocalDate,
    zoneId: ZoneId,
    onOpen: () -> Unit,
) {
    val task = item.task
    val openLabel = stringResource(R.string.task_open_details)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClickLabel = openLabel, onClick = onOpen)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(task.title, style = MaterialTheme.typography.titleMedium)
            Text(
                deadlineLabel(task.deadlineMillis, localDate, zoneId),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryChip(item.category)
                if (task.isDone) {
                    Text(
                        stringResource(R.string.details_completed),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}
```

### `app/src/main/java/com/jhouanese/cue/ui/components/ReminderTimingChips.kt`

Add `import androidx.annotation.StringRes` and put this property above `ReminderTimingChips`. Remove the old `val label = when (timing)` block inside its loop and change the `FilterChip` label to `label = { Text(stringResource(timing.labelResource)) }`.

```kotlin
@get:StringRes
internal val ReminderTiming.labelResource: Int
    get() = when (this) {
        ReminderTiming.DAY_BEFORE -> R.string.add_task_reminder_day
        ReminderTiming.THREE_HOURS_BEFORE -> R.string.add_task_reminder_hours
        ReminderTiming.AT_DEADLINE -> R.string.add_task_reminder_at
    }
```

## Complete source for the new files

### `app/src/main/java/com/jhouanese/cue/data/preferences/CueSettings.kt`

```kotlin
package com.jhouanese.cue.data.preferences

import android.content.SharedPreferences
import androidx.core.content.edit
import com.jhouanese.cue.domain.util.ReminderTiming
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class CueThemeMode {
    SYSTEM, LIGHT, DARK,
}

internal data class CuePreferences(
    val theme: CueThemeMode,
    val defaultReminders: List<ReminderTiming>,
)

internal class CueSettings(private val preferences: SharedPreferences) {
    private val current = MutableStateFlow(read())
    val state = current.asStateFlow()

    fun setTheme(theme: CueThemeMode) {
        preferences.edit { putString(THEME, theme.name) }
        current.update { it.copy(theme = theme) }
    }

    fun toggleDefaultReminder(timing: ReminderTiming) {
        val selected = current.value.defaultReminders
        val updated = ReminderTiming.entries.filter { choice ->
            if (choice == timing) choice !in selected else choice in selected
        }
        preferences.edit { putStringSet(REMINDERS, updated.map(ReminderTiming::name).toSet()) }
        current.update { it.copy(defaultReminders = updated) }
    }

    private fun read(): CuePreferences {
        val theme = preferences.getString(THEME, null)
        val reminders = preferences.getStringSet(REMINDERS, null)
        return CuePreferences(
            theme = CueThemeMode.entries.firstOrNull { it.name == theme } ?: CueThemeMode.SYSTEM,
            defaultReminders = ReminderTiming.entries.filter { reminders == null || it.name in reminders },
        )
    }

    private companion object {
        const val THEME = "theme"
        const val REMINDERS = "default_reminders"
    }
}
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/CalendarViewModel.kt`

```kotlin
package com.jhouanese.cue.ui.screens

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhouanese.cue.data.local.TaskWithCategory
import com.jhouanese.cue.data.repository.TaskRepository
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

internal data class CalendarUiState(
    val selected: LocalDate,
    val today: LocalDate,
    val zone: ZoneId,
    val dates: Map<LocalDate, List<TaskWithCategory>>,
)

internal class CalendarViewModel(
    repository: TaskRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val selectedDay = savedState.getStateFlow<Long?>(SELECTED_DAY, null)
    private val clock = flow {
        while (true) {
            val now = ZonedDateTime.now()
            emit(now.toLocalDate() to now.zone)
            delay(5_000)
        }
    }.distinctUntilChanged()

    val state = combine(repository.tasks, selectedDay, clock) { tasks, epochDay, (today, zone) ->
        val selected = epochDay?.let(LocalDate::ofEpochDay) ?: today
        val month = YearMonth.from(selected)
        val byDate = tasks.mapNotNull { item ->
            val deadline = item.task.deadlineMillis ?: return@mapNotNull null
            val date = Instant.ofEpochMilli(deadline).atZone(zone).toLocalDate()
            if (YearMonth.from(date) == month) date to item else null
        }.groupBy({ it.first }, { it.second })
        CalendarUiState(selected, today, zone, byDate)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun selectDay(date: LocalDate) {
        savedState[SELECTED_DAY] = date.toEpochDay()
    }

    private companion object {
        const val SELECTED_DAY = "selected_calendar_day"
    }
}
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/CalendarScreen.kt`

```kotlin
package com.jhouanese.cue.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jhouanese.cue.R
import com.jhouanese.cue.ui.components.CueScreenBar
import com.jhouanese.cue.ui.components.TaskSummaryRow
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
internal fun CalendarScreen(
    viewModel: CalendarViewModel,
    onBack: () -> Unit,
    onOpenTask: (Long) -> Unit,
) {
    val currentState by viewModel.state.collectAsStateWithLifecycle()
    val state = currentState
    val locale = LocalConfiguration.current.locales[0]
    val fullDate = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale) }

    Scaffold(topBar = { CueScreenBar(stringResource(R.string.calendar_title), onBack) }) { padding ->
        if (state == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val tasks = state.dates[state.selected].orEmpty()
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item("month") { CalendarMonth(state, locale, fullDate, viewModel::selectDay) }
                item("selected-day") {
                    Text(
                        state.selected.format(fullDate),
                        modifier = Modifier.padding(horizontal = 8.dp).semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                if (tasks.isEmpty()) {
                    item("empty") {
                        Text(
                            stringResource(R.string.calendar_empty_day),
                            modifier = Modifier.padding(horizontal = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(tasks, key = { it.task.id }) { item ->
                    Box(Modifier.padding(horizontal = 8.dp)) {
                        TaskSummaryRow(item, state.today, state.zone, onOpen = { onOpenTask(item.task.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarMonth(
    state: CalendarUiState,
    locale: Locale,
    fullDate: DateTimeFormatter,
    onSelect: (LocalDate) -> Unit,
) {
    val month = YearMonth.from(state.selected)
    val firstDay = month.atDay(1)
    val firstWeekday = WeekFields.of(locale).firstDayOfWeek
    val offset = (firstDay.dayOfWeek.value - firstWeekday.value + 7) % 7
    val weeks = (offset + month.lengthOfMonth() + 6) / 7
    val monthFormat = remember(locale) { DateTimeFormatter.ofPattern("LLLL yyyy", locale) }
    val dayFormat = remember(locale) { java.text.NumberFormat.getIntegerInstance(locale) }

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CalendarArrow(previous = true, onClick = { onSelect(month.minusMonths(1).atDay(1)) })
            Text(
                month.format(monthFormat),
                modifier = Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            CalendarArrow(previous = false, onClick = { onSelect(month.plusMonths(1).atDay(1)) })
        }
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val gridWidth = maxWidth.coerceIn(336.dp, 476.dp)
            Box(Modifier.horizontalScroll(rememberScrollState())) {
                Column(Modifier.width(gridWidth).selectableGroup()) {
                    Row(Modifier.fillMaxWidth()) {
                        repeat(7) { index ->
                            val weekday = firstWeekday.plus(index.toLong())
                            Text(
                                weekday.getDisplayName(TextStyle.SHORT, locale),
                                modifier = Modifier.weight(1f).clearAndSetSemantics { },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    repeat(weeks) { week ->
                        Row(Modifier.fillMaxWidth()) {
                            repeat(7) { weekday ->
                                val number = week * 7 + weekday - offset + 1
                                if (number in 1..month.lengthOfMonth()) {
                                    val date = month.atDay(number)
                                    CalendarDay(
                                        modifier = Modifier.weight(1f),
                                        number = dayFormat.format(number),
                                        date = date,
                                        taskCount = state.dates[date]?.size ?: 0,
                                        fullDate = fullDate,
                                        selected = date == state.selected,
                                        today = date == state.today,
                                        onClick = { onSelect(date) },
                                    )
                                } else {
                                    Box(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
        TextButton(
            onClick = { onSelect(state.today) },
            modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.home_today)) }
    }
}

@Composable
private fun CalendarArrow(previous: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(
            painterResource(R.drawable.ic_arrow_back),
            contentDescription = stringResource(if (previous) R.string.calendar_previous else R.string.calendar_next),
            modifier = Modifier.rotate(if (previous) 0f else 180f),
        )
    }
}

@Composable
private fun CalendarDay(
    modifier: Modifier,
    number: String,
    date: LocalDate,
    taskCount: Int,
    fullDate: DateTimeFormatter,
    selected: Boolean,
    today: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val label = pluralStringResource(R.plurals.calendar_day_label, taskCount, date.format(fullDate), taskCount)
    Box(
        modifier.heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.size(40.dp).background(
                when {
                    selected -> colors.primaryContainer
                    today -> colors.surfaceContainerHighest
                    else -> colors.surface
                },
                CircleShape,
            ).clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            Text(number, color = if (selected) colors.onPrimaryContainer else colors.onSurface)
            if (taskCount > 0) {
                Box(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).size(5.dp)
                        .background(if (selected) colors.onPrimaryContainer else colors.primary, CircleShape),
                )
            }
        }
    }
}
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/SearchViewModel.kt`

```kotlin
package com.jhouanese.cue.ui.screens

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhouanese.cue.data.local.TaskWithCategory
import com.jhouanese.cue.data.repository.TaskRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

internal data class SearchResults(
    val query: String,
    val tasks: List<TaskWithCategory>? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
internal class SearchViewModel(
    repository: TaskRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    val query = savedState.getStateFlow(QUERY, "")

    val results = query.flatMapLatest { text ->
        if (text.isBlank()) flowOf(SearchResults(text, emptyList()))
        else repository.searchByTitle(text)
            .map { SearchResults(text, it) }
            .onStart { emit(SearchResults(text)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchResults(query.value))

    fun search(text: String) {
        savedState[QUERY] = text
    }

    private companion object {
        const val QUERY = "task_search_query"
    }
}
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/SearchScreen.kt`

```kotlin
package com.jhouanese.cue.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jhouanese.cue.R
import com.jhouanese.cue.ui.components.CueScreenBar
import com.jhouanese.cue.ui.components.TaskSummaryRow
import java.time.ZonedDateTime

@Composable
internal fun SearchScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit,
    onOpenTask: (Long) -> Unit,
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        if (query.isBlank()) focus.requestFocus()
    }

    Scaffold(topBar = { CueScreenBar(stringResource(R.string.search_title), onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::search,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                    .focusRequester(focus),
                label = { Text(stringResource(R.string.search_title_hint)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        TextButton(onClick = { viewModel.search("") }) {
                            Text(stringResource(R.string.search_clear))
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            )
            val tasks = results.tasks.takeIf { results.query == query }
            when {
                query.isBlank() -> SearchMessage(R.string.search_prompt)
                tasks == null -> CircularProgressIndicator(Modifier.padding(16.dp))
                tasks.isEmpty() -> SearchMessage(R.string.search_empty)
                else -> {
                    val now = ZonedDateTime.now()
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(tasks, key = { it.task.id }) { item ->
                            TaskSummaryRow(item, now.toLocalDate(), now.zone, onOpen = {
                                focusManager.clearFocus()
                                onOpenTask(item.task.id)
                            })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchMessage(message: Int) {
    Text(
        stringResource(message),
        modifier = Modifier.padding(16.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/SettingsViewModel.kt`

```kotlin
package com.jhouanese.cue.ui.screens

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhouanese.cue.data.preferences.CueSettings
import com.jhouanese.cue.data.preferences.CueThemeMode
import com.jhouanese.cue.data.repository.TaskRepository
import com.jhouanese.cue.domain.util.ReminderTiming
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

    fun toggleDefaultReminder(timing: ReminderTiming) = settings.toggleDefaultReminder(timing)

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
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/SettingsScreen.kt`

```kotlin
package com.jhouanese.cue.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jhouanese.cue.R
import com.jhouanese.cue.data.preferences.CueThemeMode
import com.jhouanese.cue.domain.util.ReminderTiming
import com.jhouanese.cue.ui.components.CategoryGlyph
import com.jhouanese.cue.ui.components.CueScreenBar
import com.jhouanese.cue.ui.components.CueTimeDialog
import com.jhouanese.cue.ui.components.labelResource
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
internal fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val categoryState by viewModel.categories.collectAsStateWithLifecycle()
    val saveFailed by viewModel.saveFailed.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var editingCategoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    val categories = categoryState
    val editingCategory = categories?.firstOrNull { it.id == editingCategoryId }
    val timePattern = if (DateFormat.is24HourFormat(LocalContext.current)) "HH:mm" else "h:mm a"
    val locale = LocalConfiguration.current.locales[0]
    val timeFormat = remember(timePattern, locale) { DateTimeFormatter.ofPattern(timePattern, locale) }
    val error = stringResource(R.string.category_save_failed)

    LaunchedEffect(saveFailed) {
        if (saveFailed) {
            snackbar.showSnackbar(error)
            viewModel.clearSaveError()
        }
    }

    Scaffold(
        topBar = { CueScreenBar(stringResource(R.string.settings_title), onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                SettingsHeading(stringResource(R.string.settings_theme))
                FlowRow(
                    modifier = Modifier.selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CueThemeMode.entries.forEach { mode ->
                        val label = when (mode) {
                            CueThemeMode.SYSTEM -> R.string.settings_theme_system
                            CueThemeMode.LIGHT -> R.string.settings_theme_light
                            CueThemeMode.DARK -> R.string.settings_theme_dark
                        }
                        val selected = preferences.theme == mode
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Text(
                                text = stringResource(label),
                                modifier = Modifier.heightIn(min = 48.dp)
                                    .selectable(selected, role = Role.RadioButton, onClick = { viewModel.setTheme(mode) })
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }
            item {
                HorizontalDivider(Modifier.padding(bottom = 12.dp))
                SettingsHeading(stringResource(R.string.settings_default_reminders))
                Text(stringResource(R.string.settings_new_tasks), style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReminderTiming.entries.forEach { timing ->
                        FilterChip(
                            modifier = Modifier.heightIn(min = 48.dp),
                            selected = timing in preferences.defaultReminders,
                            onClick = { viewModel.toggleDefaultReminder(timing) },
                            label = { Text(stringResource(timing.labelResource)) },
                        )
                    }
                }
            }
            item {
                HorizontalDivider(Modifier.padding(bottom = 12.dp))
                SettingsHeading(stringResource(R.string.settings_default_times))
                if (categories?.isEmpty() == true) Text(stringResource(R.string.categories_empty))
                if (categories == null) CircularProgressIndicator()
            }
            items(categories.orEmpty(), key = { it.id }) { category ->
                val time = LocalTime.of(category.defaultHour, category.defaultMinute).format(timeFormat)
                val rowLabel = stringResource(R.string.settings_category_time, category.name, time)
                Surface(
                    onClick = { editingCategoryId = category.id },
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = rowLabel },
                ) {
                    Row(
                        modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CategoryGlyph(category, Modifier.size(20.dp))
                        Text(category.name, modifier = Modifier.weight(1f))
                        Text(time, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (editingCategory != null) {
        CueTimeDialog(
            initialTime = LocalTime.of(editingCategory.defaultHour, editingCategory.defaultMinute),
            onDismiss = { editingCategoryId = null },
            onTimeSelected = {
                viewModel.setDefaultTime(editingCategory.id, it)
                editingCategoryId = null
            },
        )
    }
}

@Composable
private fun SettingsHeading(text: String) {
    Text(
        text,
        modifier = Modifier.padding(bottom = 6.dp).semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
    )
}
```

### `app/src/main/java/com/jhouanese/cue/ui/components/CompletionCelebration.kt`

```kotlin
package com.jhouanese.cue.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

@Composable
internal fun CompletionCelebration(completions: Flow<Unit>, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    val colors = MaterialTheme.colorScheme
    LaunchedEffect(completions) {
        completions.collectLatest {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(220))
            delay(320)
            progress.animateTo(0f, tween(200))
        }
    }
    Canvas(
        modifier = modifier.size(64.dp).graphicsLayer {
            alpha = progress.value
            scaleX = 0.72f + progress.value * 0.28f
            scaleY = scaleX
        },
    ) {
        val unit = size.minDimension
        drawCircle(colors.primaryContainer, unit * 0.31f)
        drawCircle(colors.tertiary, unit * 0.045f, Offset(unit * 0.10f, unit * 0.27f))
        drawCircle(colors.primary, unit * 0.035f, Offset(unit * 0.88f, unit * 0.27f))
        drawCircle(colors.tertiary, unit * 0.03f, Offset(unit * 0.93f, unit * 0.64f))
        val start = Offset(unit * 0.35f, unit * 0.51f)
        val bend = Offset(unit * 0.46f, unit * 0.62f)
        val end = Offset(unit * 0.65f, unit * 0.41f)
        drawLine(colors.onPrimaryContainer, start, bend, unit * 0.055f, StrokeCap.Round)
        drawLine(colors.onPrimaryContainer, bend, end, unit * 0.055f, StrokeCap.Round)
    }
}
```

### `app/src/main/java/com/jhouanese/cue/ui/components/CueScreenBar.kt`

```kotlin
package com.jhouanese.cue.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.jhouanese.cue.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CueScreenBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.reminder_back),
                )
            }
        },
    )
}
```

### `app/src/main/res/drawable/ic_search.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:pathData="M15.5,15.5L21,21M17,10.5A6.5,6.5 0,1 1,4 10.5A6.5,6.5 0,1 1,17 10.5"
        android:strokeColor="#FF000000"
        android:strokeLineCap="round"
        android:strokeWidth="2" />
</vector>
```

### `app/src/main/res/drawable/ic_arrow_back.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:autoMirrored="true"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:pathData="M20,12H4M11,5L4,12L11,19"
        android:strokeColor="#FF000000"
        android:strokeLineCap="round"
        android:strokeLineJoin="round"
        android:strokeWidth="2" />
</vector>
```

### `app/src/main/res/values/phase_seven_strings.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="calendar_title">Calendar</string>
    <string name="calendar_previous">Previous month</string>
    <string name="calendar_next">Next month</string>
    <string name="calendar_empty_day">No tasks due on this day.</string>
    <plurals name="calendar_day_label">
        <item quantity="one">%1$s, %2$d task</item>
        <item quantity="other">%1$s, %2$d tasks</item>
    </plurals>
    <string name="search_title">Search</string>
    <string name="search_title_hint">Task title</string>
    <string name="search_prompt">Type a task title to search.</string>
    <string name="search_empty">No matching tasks.</string>
    <string name="search_clear">Clear</string>
    <string name="settings_title">Settings</string>
    <string name="settings_theme">Theme</string>
    <string name="settings_theme_system">System</string>
    <string name="settings_theme_light">Light</string>
    <string name="settings_theme_dark">Dark</string>
    <string name="settings_default_reminders">Default reminders</string>
    <string name="settings_new_tasks">Preselected for new deadlines.</string>
    <string name="settings_default_times">Default time by category</string>
    <string name="settings_category_time">%1$s, default time %2$s</string>
    <string name="task_open_details">Open task details</string>
</resources>
```

## Run checklist

1. Create two tasks with different titles and deadlines. Open **Calendar**, select each marked day, and open a task from the list. Try the previous and next month buttons and **Today**.
2. Open **Search**, enter part of a task title, and open a result. Try **Clear** and a query with no matches.
3. Open **⋮ → Settings**. Change the School time, leave only **At deadline** selected, then return to Home and add a School task with **Tomorrow**. Check the due time and reminder choices. Reopen the app to confirm the preferences persisted.
4. Complete an open task. Watch for the brief check mark and try **Undo** on Home.
5. Repeat Calendar, Search, Settings, and Task details in **Light** and **Dark**. Choose **System** to use your device theme.

Reply **done** when you’re ready for Phase 8, or paste any error you see.
