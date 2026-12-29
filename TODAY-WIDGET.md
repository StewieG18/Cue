# Cue home screen widgets

## Try it on the emulator

1. Run the **app** configuration once, then press Android’s Home button.
2. Long-press an empty area on the launcher. Choose **Widgets**, search for **Cue**, and expand **Cue**.
3. Drag **All tasks** or **Today** onto an empty area. Some launchers offer **Add** when you tap the preview.
4. Long-press the widget and drag its handles to resize it. Tap outside the frame to finish.

## All tasks

The default size is 4×3. Scroll through **Overdue**, **Today**, **Tomorrow**, **Upcoming** and **No deadline**. Empty groups disappear. Wider widgets show an open count. Narrow widgets put the deadline below the title.

When more than 24 tasks are open, use the bottom arrows to switch pages. Each widget remembers its own page. Cue sends only one page to the launcher at a time to keep updates small.

In either widget, tap the circle to complete a task and cancel its reminders, a title to open task details, the header for Home, or **+** to add a task.

## Today

| Approximate grid | Content |
| --- | --- |
| 2×2 | Open tasks due on this calendar date, overdue count in red, and the next upcoming task. When there is no upcoming task today, the earliest overdue task is shown. |
| 4×2 | Today, local date, and up to three rows in deadline order. |
| 4×4 | Up to seven rows in **Overdue** and **Today** groups. **+N more** opens Home. |

A task due earlier today counts toward both the calendar-date count and the overdue count in Small. The larger lists show it once under Overdue. Undated tasks appear in All tasks. If there are no open deadlines before tomorrow, the widget shows **Nothing due today 🎉**.

The launcher reports available space in dp. **SizeMode.Responsive** uses 110×110, 230×110 and 230×260 dp as the three layout sizes. The grid dimensions can vary with the launcher and display settings. The title gets the remaining row width and Glance truncates it with an ellipsis. The list scrolls below the header if the host is short or the font is large.

## Widget files

The Kotlin paths below start at `app/src/main/java/com/jhouanese/cue/` unless marked otherwise.

| File | Role |
| --- | --- |
| [widget/TodayWidget.kt](app/src/main/java/com/jhouanese/cue/widget/TodayWidget.kt) | Glance entry point, three layouts |
| [widget/AllTasksWidget.kt](app/src/main/java/com/jhouanese/cue/widget/AllTasksWidget.kt) | Open tasks and page controls |
| [widget/TaskWidgetFrame.kt](app/src/main/java/com/jhouanese/cue/widget/TaskWidgetFrame.kt) | Shared header, task rows and tap targets |
| [data/local/AllTasksPage.kt](app/src/main/java/com/jhouanese/cue/data/local/AllTasksPage.kt) | Date groups, page boundaries and next refresh |
| [res/xml/all_tasks_widget_info.xml](app/src/main/res/xml/all_tasks_widget_info.xml) | All tasks provider and [preview](app/src/main/res/layout/all_tasks_widget_preview.xml) |
| [widget/TodayWidgetReceiver.kt](app/src/main/java/com/jhouanese/cue/widget/TodayWidgetReceiver.kt) | Widget lifecycle and clock, boot and app update broadcasts |
| [widget/CompleteTaskAction.kt](app/src/main/java/com/jhouanese/cue/widget/CompleteTaskAction.kt) | The circle’s ActionCallback |
| [widget/WidgetIntents.kt](app/src/main/java/com/jhouanese/cue/widget/WidgetIntents.kt) | Explicit Home and Add Task intents |
| [widget/WidgetUpdater.kt](app/src/main/java/com/jhouanese/cue/widget/WidgetUpdater.kt) | Refresh all widget instances and arm the next alarm |
| [widget/WidgetTheme.kt](app/src/main/java/com/jhouanese/cue/widget/WidgetTheme.kt) | Apply Cue’s saved theme to each widget size |
| [data/local/TodayTasks.kt](app/src/main/java/com/jhouanese/cue/data/local/TodayTasks.kt) | The Room projections, local day and next refresh time |
| [res/xml/today_widget_info.xml](app/src/main/res/xml/today_widget_info.xml) | 4×2 starting size, minimum resize dimensions, both resize axes, description and periodic updates disabled |
| [Loading](app/src/main/res/layout/today_widget_loading.xml), [error](app/src/main/res/layout/today_widget_error.xml), [picker preview](app/src/main/res/layout/today_widget_preview.xml) | Launcher RemoteViews layouts |
| [res/drawable/ic_widget_circle.xml](app/src/main/res/drawable/ic_widget_circle.xml) | Tintable circle for marking tasks done |
| [Debug preview](app/src/debug/java/com/jhouanese/cue/widget/TodayWidgetPreview.kt) | Sample tasks for Studio |
| [TodayTasksTest](app/src/test/java/com/jhouanese/cue/widget/TodayTasksTest.kt) | Midnight, daylight saving, no tasks and a full overdue list |

## Gradle and theme

These entries are already applied. [AndroidX lists Glance 1.2.0 as stable](https://developer.android.com/jetpack/androidx/releases/glance). Cue keeps minSdk 26. In [gradle/libs.versions.toml](gradle/libs.versions.toml) the lines belong under the existing headings.

```toml
[versions]
glance = "1.2.0"

[libraries]
androidx-glance-appwidget = { module = "androidx.glance:glance-appwidget", version.ref = "glance" }
androidx-glance-material3 = { module = "androidx.glance:glance-material3", version.ref = "glance" }
androidx-glance-appwidget-preview = { module = "androidx.glance:glance-appwidget-preview", version.ref = "glance" }
androidx-glance-preview = { module = "androidx.glance:glance-preview", version.ref = "glance" }
```

Inside the existing `dependencies` block in [app/build.gradle.kts](app/build.gradle.kts) the two preview dependencies are debug-only.

```kotlin
implementation(libs.androidx.glance.appwidget)
implementation(libs.androidx.glance.material3)
debugImplementation(libs.androidx.glance.appwidget.preview)
debugImplementation(libs.androidx.glance.preview)
```

Open **Cue → ⋮ → Settings → Theme**. A single choice controls the app and all installed widgets. **Light** and **Dark** stay fixed even when the phone uses the opposite mode. **System** follows Android’s day and night setting.

[Theme.kt](app/src/main/java/com/jhouanese/cue/ui/theme/Theme.kt) provides the same Material 3 palette to the app and [GlanceTheme](https://developer.android.com/develop/ui/compose/glance/theme). Both use Material You on Android 12 and later and Cue’s fallback palettes on older devices. The widget uses Cue’s screen background and keeps category dots and overdue labels distinct.

[CueSettings.kt](app/src/main/java/com/jhouanese/cue/data/preferences/CueSettings.kt) notifies the application only when the selected mode changes. [WidgetUpdater.kt](app/src/main/java/com/jhouanese/cue/widget/WidgetUpdater.kt) refreshes installed widgets off the main thread. A running widget session updates its colors independently of task data, so a theme change needs no additional Room query or alarm scheduling in that session. In System mode Android 12 and later receive both palettes and can switch between them while Cue is closed. Older Android versions receive the current palette when a widget renders or Cue observes a system mode change.

## Room and sorting

### All tasks

`TaskRepository.allTasksPage` reads the open count and the next deadline, then fetches the selected page within the same transaction. The next refresh covers deadlines on other pages. The widget skips notes and reference images.

```sql
SELECT t.id, substr(t.title, 1, 160) AS title, t.deadlineMillis, c.colorHex
FROM tasks AS t JOIN categories AS c ON c.id = t.categoryId
WHERE t.isDone = 0
ORDER BY t.deadlineMillis IS NULL, t.deadlineMillis,
         CASE t.priority WHEN 'HIGH' THEN 0 WHEN 'MEDIUM' THEN 1 ELSE 2 END, t.id
LIMIT :limit OFFSET :offset
```

### Today

[TaskDao.kt](app/src/main/java/com/jhouanese/cue/data/local/TaskDao.kt) adds two suspend queries. [TaskRepository.todayTasks](app/src/main/java/com/jhouanese/cue/data/repository/TaskRepository.kt) runs them in one read transaction. The counts cover all matching tasks even when only seven titles are fetched. Titles passed to the launcher are capped at 160 characters. The saved titles stay intact.

```sql
SELECT COUNT(CASE WHEN deadlineMillis < :now THEN 1 END) AS overdue,
       COUNT(CASE WHEN deadlineMillis >= :start THEN 1 END) AS dueToday,
       COUNT(*) AS total
FROM tasks
WHERE isDone = 0 AND deadlineMillis < :end
```

Here `:start` is local midnight, `:now` is the current instant and `:end` is the start of tomorrow in `ZoneId.systemDefault()`. Calendar arithmetic handles 23-hour and 25-hour days. SQL excludes null deadlines when comparing them with the cutoff.

```sql
SELECT t.id, substr(t.title, 1, 160) AS title, t.deadlineMillis, c.colorHex
FROM tasks AS t JOIN categories AS c ON c.id = t.categoryId
WHERE t.isDone = 0 AND t.deadlineMillis >= :start AND t.deadlineMillis < :end
ORDER BY t.deadlineMillis ASC,
         CASE t.priority WHEN 'HIGH' THEN 0 WHEN 'MEDIUM' THEN 1 ELSE 2 END, t.id
LIMIT :limit
```

The repository uses this indexed range query twice. First it loads overdue tasks from `Long.MIN_VALUE` up to, but excluding, now. Then it loads tasks from now through the last millisecond before tomorrow. The second query always reserves at least one row for Small, even with seven overdue tasks. High priority wins tied deadlines, followed by Medium and Low. Task ID breaks any remaining ties.

`provideGlance` suspends for the first Room read and uses `collectAsState()` for subsequent updates because [Glance can reuse an active widget session](https://developer.android.com/reference/kotlin/androidx/glance/appwidget/GlanceAppWidget) after `updateAll`. The three layouts share one stream per widget session. No ViewModel or new database migration is involved.

## Taps and navigation

- **Circle** runs `actionRunCallback<CompleteTaskAction>` with the task ID. `TaskRepository.completeTask` checks that the row is still open, records completion in Room, calls the existing `ReminderScheduler.cancel` for each reminder, cancels the displayed notification, then triggers the shared refresh. An old or double-tapped row only refreshes if it was already done. The stored reminder choices remain available for undo.
- **Task title, category dot or time** runs `actionStartActivity(ReminderIntents.openTask(context, task.id))`. The existing [ReminderIntents](app/src/main/java/com/jhouanese/cue/notifications/ReminderIntents.kt) helper attaches a Long extra called `task_id` and a distinct `cue://task/{id}` URI so Android can distinguish the pending intents.
- **Header** returns to Home. **+** returns to Home and opens the same Add Task sheet as the floating button.

[MainActivity.kt](app/src/main/java/com/jhouanese/cue/MainActivity.kt) calls `readLaunchIntent` on first creation and from `onNewIntent` when Cue is running. Pending actions survive activity recreation. The relevant method reads the extra only for the expected action.

```kotlin
private fun readLaunchIntent(intent: Intent) {
    notificationTaskId = if (intent.action == ReminderIntents.OPEN_TASK) {
        intent.getLongExtra(ReminderIntents.TASK_ID, 0L).takeIf { it > 0 }
    } else null
    widgetAction = intent.action?.takeIf { it == WidgetIntents.HOME || it == WidgetIntents.ADD }
}
```

[CueNavHost.kt](app/src/main/java/com/jhouanese/cue/ui/navigation/CueNavHost.kt) owns the saveable sheet flag and passes it and its setter to [HomeScreen.kt](app/src/main/java/com/jhouanese/cue/ui/screens/HomeScreen.kt). The existing details destination accepts the ID. Each launch request is consumed once.

```kotlin
LaunchedEffect(notificationTaskId, widgetAction) {
    if (notificationTaskId != null) {
        addSheetOpen = false
        navController.navigate("task/$notificationTaskId") {
            popUpTo("home")
            launchSingleTop = true
        }
        onLaunchHandled()
    } else if (widgetAction != null) {
        navController.popBackStack("home", inclusive = false)
        addSheetOpen = widgetAction == WidgetIntents.ADD
        onLaunchHandled()
    }
}
```

## Refresh points

[CueApplication.kt](app/src/main/java/com/jhouanese/cue/CueApplication.kt) passes `onTasksChanged = { WidgetUpdater.requestRefresh(this) }` to [TaskRepository](app/src/main/java/com/jhouanese/cue/data/repository/TaskRepository.kt). The helper skips work when neither widget is installed. Otherwise it sends an explicit broadcast to Cue’s private receiver so task saves can return without waiting for Glance. The receiver runs `WidgetUpdater.refresh`, which signals any running sessions and calls `updateAll(context)` for each installed widget type.

[app/proguard-rules.pro](app/proguard-rules.pro) keeps the TodayWidget and AllTasksWidget class names stable so Glance can find widgets already on the home screen across APK updates. It also preserves the no-argument constructor WorkManager needs to create `OverwritingInputMerger` before a widget session can start.

| Repository function | Position of the call to `onTasksChanged()` |
| --- | --- |
| `addTaskWithReminders`, `addTasks` | After the insert transaction and any alarm scheduling |
| `updateTaskAndAlarms` | After an edit or deadline change and reminder reconciliation, when the task changed |
| `completeTaskAndCancelAlarms` | After successful completion and cancellation, including notification and widget actions |
| `undoCompletion`, `reopenTask` | After reopening and restoring alarms |
| `deleteTaskWithUndo`, `restoreTask` | After deletion and cancellation, or after restoring the snapshot and its alarms |
| `saveCategory`, `deleteCategory` | After a successful category write, move or removal that can affect dots or rows |

[AndroidManifest.xml](app/src/main/AndroidManifest.xml) declares both non-exported providers with `APPWIDGET_UPDATE` and `android.appwidget.provider` metadata. The separate clock receiver listens for boot, app replacement, date, clock, time zone, locale and exact-alarm access changes. The name, description, empty state and count labels live in [strings.xml](app/src/main/res/values/strings.xml).

One non-waking RTC alarm targets the next local midnight or the first deadline that will become overdue, whichever comes first, so the widget can roll over at the right time without periodic polling or waking a sleeping device. Each refresh recalculates the boundary. The alarm is cancelled when the last widget is removed.

Cue already declares `SCHEDULE_EXACT_ALARM` and `RECEIVE_BOOT_COMPLETED`. No additional permission is needed. Without exact-alarm access the widget schedules an inexact alarm. Android may defer the refresh during idle or when that access is off. The existing reminder scheduler keeps its original behavior.

## Preview in Android Studio

Select the **debug** build variant, sync Gradle and open [AllTasksWidgetPreview.kt](app/src/debug/java/com/jhouanese/cue/widget/AllTasksWidgetPreview.kt) or [TodayWidgetPreview.kt](app/src/debug/java/com/jhouanese/cue/widget/TodayWidgetPreview.kt). Select **Split** or **Design** and build or refresh the previews. The files use [Glance’s Preview annotation](https://developer.android.com/reference/kotlin/androidx/glance/preview/Preview) with sample data. The picker has its own XML preview on Android 12 and newer. Older launchers can display the app icon. Check taps and broadcasts with the actual launcher.

## Test checklist

- Place both widgets. Create tasks for tomorrow, next week and one with no deadline. Only All tasks should show those three. Complete the undated task and check it leaves the open list.
- With 25 open tasks, scroll through the first 24 and tap the next arrow. Complete the last task and verify the first page returns. Add one more task and check the widget stays on page one. Remove one widget and check the other still updates.

### Today and shared actions

1. Add Today, resize to about 2×2, 4×2 and 4×4 and try a large system font. Check that the time, category dot and circle remain visible. With eight matching tasks, Large should show seven rows and **+1 more**.
2. Save a task due today in Cue. Press Android Home and check the widget without reopening Cue. Edit its deadline, delete it and undo. With an empty list, check **Nothing due today 🎉** and **+**.
3. Add a future reminder, then tap the circle. The task should leave all Today widgets, appear as completed in Cue and have no active reminder alarm. Undo completion in Cue and check the row returns.
4. Tap two different rows with Cue closed and again with Cue already open. Verify the correct details each time. Tap the header to return to Home.
5. Tap **+**. Confirm the normal Add Task sheet opens once and stays dismissed after cancellation.
6. Choose Light in Cue with Android in dark mode, then Dark with Android in light mode. Verify that both the app and Today follow Cue. Choose System and toggle Android’s mode while on the launcher. Check the background, text, red overdue labels and category dots.
7. Change the emulator date or time zone across midnight. Check the date, groups and next task, then restore the original settings.
8. Restart the emulator and unlock it. Confirm the widget repopulates, the actions work and the next refresh is scheduled.

Run the build and local checks from the project root in PowerShell.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:compileReleaseKotlin
```
