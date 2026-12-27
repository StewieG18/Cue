# Cue · Phase 5 — Reminders and notifications

Open **Reminders** from Cue Home. Tap **Allow notifications** on Android 13 and newer, then approve the Android prompt. Tap **Open exact alarm settings** on Android 12 and newer if exact access is off. Cue uses inexact alarms while exact access is unavailable. Android can deliver those alerts later than the selected time. [Notification permission](https://developer.android.com/develop/ui/compose/notifications/notification-permission), [Alarm scheduling](https://developer.android.com/develop/background-work/services/alarms)

When a task is saved, Cue keeps the selected reminder timestamps in Room and registers them with Android. The default choices are 1 day before, 3 hours before, and at the deadline. Timestamps that have already passed are skipped.

## Files to add or edit

Use **Project** view in Android Studio so the paths match this guide.

| Path | Change |
| --- | --- |
| `gradle/libs.versions.toml` | Declare the AndroidX Core dependency for `NotificationCompat`. |
| `app/build.gradle.kts` | Add the Core dependency to the app module. |
| `app/src/main/AndroidManifest.xml` | Declare notification and alarm access, the application class, and both receivers. |
| `app/src/main/java/com/jhouanese/cue/CueApplication.kt` | Share the repository, scheduler, and notification channel across activities and receivers. |
| `app/src/main/java/com/jhouanese/cue/data/local/ReminderDao.kt` | Query saved reminders by ID, task, or future trigger. |
| `app/src/main/java/com/jhouanese/cue/data/local/TaskDao.kt` | Look up a task for delivery and provide a Flow for the notification preview. |
| `app/src/main/java/com/jhouanese/cue/data/repository/TaskRepository.kt` | Coordinate Room writes with registering and canceling alarms. |
| `app/src/main/java/com/jhouanese/cue/notifications/ReminderIntents.kt` | Define the Android intents for alarms, notification actions, and task opening. |
| `app/src/main/java/com/jhouanese/cue/notifications/ReminderScheduler.kt` | Register, cancel, and reschedule alarms with `AlarmManager`. |
| `app/src/main/java/com/jhouanese/cue/notifications/ReminderNotifications.kt` | Create the channel and post notifications with `NotificationCompat`. |
| `app/src/main/java/com/jhouanese/cue/notifications/ReminderReceiver.kt` | Handle alarms, notification actions, reboot, and changes to exact access. |
| `app/src/main/java/com/jhouanese/cue/MainActivity.kt` | Pass the notification’s task ID to navigation and refresh future alarms on resume. |
| `app/src/main/java/com/jhouanese/cue/ui/navigation/CueNavHost.kt` | Add the reminder access and task preview destinations. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/HomeScreen.kt` | Add the **Reminders** button. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/ReminderAccessScreen.kt` | Show permission status and open the Android settings. |
| `app/src/main/java/com/jhouanese/cue/ui/screens/ReminderTaskScreen.kt` | Show the task when the notification is tapped. Phase 6 adds task editing. |
| `app/src/main/res/drawable/ic_reminder_notification.xml` | Supply Android’s required monochrome notification icon. |
| `app/src/main/res/values/reminder_strings.xml` | Add channel, action, and settings labels. |
| `app/src/debug/java/com/jhouanese/cue/DatabaseCheckActivity.kt` | Use the shared repository and add controls to schedule and move a test deadline. |
| `app/src/debug/res/values/database_check_strings.xml` | Add the labels for the new test controls. |

## How reminders work

- On Android 12 and newer, Cue checks `canScheduleExactAlarms()` before using `setExactAndAllowWhileIdle()`. With access off, it uses `setAndAllowWhileIdle()`. Android can cancel exact alarms when access is revoked, so Cue checks again when you reopen it. A grant also triggers a system broadcast so Cue can refresh saved alarms. [Exact alarm access](https://developer.android.com/develop/background-work/services/alarms#exact-permission)
- Each reminder’s ID supplies the `PendingIntent` request code. The intent URI also includes the full Room ID. Cue posts one notification per task and checks Room when an alarm arrives, so an obsolete alarm can’t announce a deleted or completed task. [AlarmManager reference](https://developer.android.com/reference/android/app/AlarmManager)
- **Mark done** completes the task and cancels its future alarms. **Snooze 10 min** and **Snooze 1 hour** save a new trigger for that task so the snooze can survive a reboot. A new snooze replaces the task’s pending snooze. Tapping the notification text opens the task preview.
- Completing or deleting a task cancels its alarms. Undo registers the restored task’s future alarms. When its deadline is edited, Cue moves the saved regular reminder choices to the new deadline and clears pending snoozes. If the task is getting a deadline for the first time, Cue uses the default choices.
- Android clears registered alarms at reboot. `ReminderRestoreReceiver` reads the pending reminders for open tasks from Room after boot and registers them again. Phase 5 uses the existing schema and keeps existing task data. [Restart alarms after reboot](https://developer.android.com/develop/background-work/services/alarms#boot)

## Edit the existing files

### `gradle/libs.versions.toml`

Under `[versions]`, add the Core version already resolved by the app. Then add its alias under `[libraries]`.

```toml
core = "1.18.0"
```

```toml
androidx-core = { module = "androidx.core:core", version.ref = "core" }
```

### `app/build.gradle.kts`

Inside `dependencies`, add this line after `implementation(libs.androidx.activity.compose)`.

```kotlin
    implementation(libs.androidx.core)
```

### `app/src/main/AndroidManifest.xml`

Add these permission lines immediately after the opening `<manifest>` tag.

```xml
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />
    <uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />
```

Add `android:name=".CueApplication"` to the opening `<application>` tag. Put the following receivers after the `MainActivity` entry and before `</application>`.

```xml
        <receiver
            android:name=".notifications.ReminderReceiver"
            android:exported="false" />
        <receiver
            android:name=".notifications.ReminderRestoreReceiver"
            android:exported="false">
            <intent-filter>
                <action android:name="android.intent.action.BOOT_COMPLETED" />
                <action android:name="android.intent.action.MY_PACKAGE_REPLACED" />
                <action android:name="android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" />
            </intent-filter>
        </receiver>
```

### `app/src/main/java/com/jhouanese/cue/data/local/ReminderDao.kt`

Insert these queries after `observeForTask` and before the first `@Insert`.

```kotlin
    @Query("SELECT * FROM reminders WHERE taskId = :taskId")
    suspend fun getForTask(taskId: Long): List<Reminder>

    @Query("SELECT * FROM reminders WHERE id = :reminderId")
    suspend fun findById(reminderId: Long): Reminder?

    @Query(
        """
        SELECT reminders.* FROM reminders
        INNER JOIN tasks ON tasks.id = reminders.taskId
        WHERE tasks.isDone = 0 AND reminders.triggerMillis > :nowMillis
        ORDER BY reminders.triggerMillis
        """,
    )
    suspend fun getFutureForOpenTasks(nowMillis: Long): List<Reminder>

    @Query("DELETE FROM reminders WHERE taskId = :taskId")
    suspend fun deleteForTask(taskId: Long)
```

### `app/src/main/java/com/jhouanese/cue/data/local/TaskDao.kt`

Insert these methods after `observeDone` and before the transaction annotation on `findSnapshot`.

```kotlin
    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :taskId")
    fun observeById(taskId: Long): Flow<TaskWithCategory?>

    @Query("SELECT * FROM tasks WHERE id = :taskId")
    suspend fun findById(taskId: Long): Task?
```

On `undoCompletion`, add `: Int` as the return type. Room returns the number of rows changed.

```kotlin
    suspend fun undoCompletion(taskId: Long, completedAt: Long): Int
```

### `app/src/main/java/com/jhouanese/cue/data/repository/TaskRepository.kt`

Add these imports.

```kotlin
import com.jhouanese.cue.domain.util.ReminderTiming
import com.jhouanese.cue.notifications.ReminderNotifications
import com.jhouanese.cue.notifications.ReminderScheduler
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
```

Replace the class declaration and the DAO properties above `val tasks` with this block. The mutex lets one reminder change finish before the next one begins.

```kotlin
class TaskRepository(
    private val database: AppDatabase,
    private val scheduler: ReminderScheduler,
    private val notifications: ReminderNotifications,
) {
    private val taskDao = database.taskDao()
    private val categoryDao = database.categoryDao()
    private val reminderDao = database.reminderDao()
    private val reminderChanges = Mutex()
```

Replace the old `addTask` and `addTaskWithReminders` methods with this block, keeping the existing `addTasks` immediately below it.

```kotlin
    fun observeTask(taskId: Long): Flow<TaskWithCategory?> = taskDao.observeById(taskId)

    suspend fun addTask(task: Task): Long {
        val triggers = task.deadlineMillis?.let { deadline ->
            ReminderTiming.entries.map { it.triggerMillis(deadline) }
        }.orEmpty()
        return addTaskWithReminders(task, triggers)
    }

    suspend fun addTaskWithReminders(task: Task, triggerTimesMillis: List<Long>): Long =
        changeReminders {
            val now = System.currentTimeMillis()
            val deadline = task.deadlineMillis
            val (taskId, reminders) = database.withTransaction {
                val id = taskDao.insert(task)
                val triggers = triggerTimesMillis.distinct().filter { deadline != null && it in now + 1..deadline }
                id to insertReminders(id, triggers)
            }
            if (!task.isDone) scheduler.reschedule(reminders)
            taskId
        }
```

Replace the methods from `updateTask` through `restoreTask` with this block. The existing `tomorrowStartMillis` function goes immediately below it.

```kotlin
    suspend fun updateTask(task: Task) = changeReminders {
        val previous = taskDao.findSnapshot(task.id) ?: return@changeReminders
        val deadlineChanged = previous.task.deadlineMillis != task.deadlineMillis
        val reminders = database.withTransaction {
            taskDao.update(task)
            if (deadlineChanged) {
                reminderDao.deleteForTask(task.id)
                insertReminders(task.id, revisedTriggerTimes(previous, task.deadlineMillis))
            } else {
                previous.reminders
            }
        }
        if (deadlineChanged || task.isDone != previous.task.isDone) {
            cancelReminders(task.id, previous.reminders)
            if (!task.isDone) scheduler.reschedule(reminders)
        }
    }

    suspend fun deleteTask(task: Task) {
        deleteTaskWithUndo(task.id)
    }

    suspend fun completeTask(taskId: Long, completedAt: Long): Boolean = changeReminders {
        completeTaskAndCancelAlarms(taskId, completedAt)
    }

    suspend fun undoCompletion(taskId: Long, completedAt: Long) = changeReminders {
        if (taskDao.undoCompletion(taskId, completedAt) > 0) {
            scheduler.reschedule(reminderDao.getForTask(taskId))
        }
    }

    suspend fun deleteTaskWithUndo(taskId: Long): TaskSnapshot? = changeReminders {
        val snapshot = database.withTransaction {
            taskDao.findSnapshot(taskId)?.also { taskDao.delete(it.task) }
        }
        if (snapshot != null) cancelReminders(taskId, snapshot.reminders)
        snapshot
    }

    suspend fun restoreTask(snapshot: TaskSnapshot) = changeReminders {
        database.withTransaction {
            taskDao.insert(snapshot.task)
            val subtaskDao = database.subtaskDao()
            snapshot.reminders.forEach { reminderDao.insert(it) }
            snapshot.subtasks.forEach { subtaskDao.insert(it) }
        }
        if (!snapshot.task.isDone) scheduler.reschedule(snapshot.reminders)
    }

    suspend fun rescheduleFutureReminders() = changeReminders {
        scheduler.reschedule(reminderDao.getFutureForOpenTasks(System.currentTimeMillis()))
    }

    suspend fun deliverReminder(reminderId: Long, triggerMillis: Long) = changeReminders {
        val reminder = matchingReminder(reminderId, triggerMillis) ?: return@changeReminders
        val task = taskDao.findById(reminder.taskId) ?: return@changeReminders
        if (task.isDone) return@changeReminders

        if (reminder.triggerMillis > System.currentTimeMillis()) {
            scheduler.schedule(reminder)
        } else {
            notifications.show(task, reminder)
        }
    }

    suspend fun completeFromReminder(reminderId: Long, triggerMillis: Long) = changeReminders {
        val reminder = matchingReminder(reminderId, triggerMillis) ?: return@changeReminders
        completeTaskAndCancelAlarms(reminder.taskId, System.currentTimeMillis())
    }

    suspend fun snoozeReminder(reminderId: Long, triggerMillis: Long, minutes: Long) = changeReminders {
        val reminder = matchingReminder(reminderId, triggerMillis) ?: return@changeReminders
        val snapshot = taskDao.findSnapshot(reminder.taskId) ?: return@changeReminders
        val now = System.currentTimeMillis()
        if (snapshot.task.isDone || triggerMillis > now) return@changeReminders

        val regularTimes = snapshot.task.deadlineMillis?.let { deadline ->
            ReminderTiming.entries.map { it.triggerMillis(deadline) }
        }.orEmpty()
        val pendingSnoozes = snapshot.reminders.filter {
            it.triggerMillis > now && it.triggerMillis !in regularTimes
        }
        val snoozeTime = now + TimeUnit.MINUTES.toMillis(minutes)
        val snooze = database.withTransaction {
            pendingSnoozes.forEach { reminderDao.delete(it) }
            insertReminders(reminder.taskId, listOf(snoozeTime)).single()
        }
        pendingSnoozes.forEach { scheduler.cancel(it.id) }
        scheduler.schedule(snooze)
        notifications.cancel(reminder.taskId)
    }

    private suspend fun <T> changeReminders(action: suspend () -> T): T {
        return withContext(Dispatchers.IO + NonCancellable) {
            reminderChanges.withLock { action() }
        }
    }

    private suspend fun insertReminders(taskId: Long, triggerTimes: List<Long>): List<Reminder> {
        return triggerTimes.map { triggerMillis ->
            val reminder = Reminder(taskId = taskId, triggerMillis = triggerMillis)
            reminder.copy(id = reminderDao.insert(reminder))
        }
    }

    private fun revisedTriggerTimes(previous: TaskSnapshot, newDeadline: Long?): List<Long> {
        if (newDeadline == null) return emptyList()

        val oldDeadline = previous.task.deadlineMillis
        val oldTriggers = previous.reminders.map { it.triggerMillis }.toSet()
        val now = System.currentTimeMillis()
        return ReminderTiming.entries
            .filter { oldDeadline == null || it.triggerMillis(oldDeadline) in oldTriggers }
            .map { it.triggerMillis(newDeadline) }
            .filter { it > now }
    }

    private suspend fun completeTaskAndCancelAlarms(taskId: Long, completedAt: Long): Boolean {
        val markedDone = taskDao.markDone(taskId, completedAt) > 0
        if (markedDone) cancelReminders(taskId, reminderDao.getForTask(taskId))
        return markedDone
    }

    private fun cancelReminders(taskId: Long, reminders: List<Reminder>) {
        reminders.forEach { scheduler.cancel(it.id) }
        notifications.cancel(taskId)
    }

    private suspend fun matchingReminder(reminderId: Long, triggerMillis: Long): Reminder? {
        return reminderDao.findById(reminderId)?.takeIf { it.triggerMillis == triggerMillis }
    }
```

### `app/src/main/java/com/jhouanese/cue/MainActivity.kt`

Remove the imports for `AppDatabase` and `TaskRepository`. Add these imports.

```kotlin
import android.content.Intent
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.jhouanese.cue.notifications.ReminderIntents
import kotlinx.coroutines.launch
```

Replace the `repository` property just inside `MainActivity` with these two properties.

```kotlin
    private val cueApplication get() = application as CueApplication
    private var notificationTaskId by mutableStateOf<Long?>(null)
```

Replace the body of `onCreate` with the body shown below. Then add the other lifecycle methods and the companion object immediately after `onCreate`.

```kotlin
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            readNotificationIntent(intent)
        } else {
            notificationTaskId = savedInstanceState.getLong(STATE_PENDING_TASK).takeIf { it > 0 }
        }

        setContent {
            CueTheme {
                CueNavHost(
                    application = cueApplication,
                    notificationTaskId = notificationTaskId,
                    onTaskOpened = { notificationTaskId = null },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            try {
                cueApplication.taskRepository.rescheduleFutureReminders()
            } catch (exception: SQLiteException) {
                Log.e("CueReminders", "Could not refresh saved reminder alarms", exception)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readNotificationIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        notificationTaskId?.let { outState.putLong(STATE_PENDING_TASK, it) }
    }

    private fun readNotificationIntent(intent: Intent) {
        if (intent.action == ReminderIntents.OPEN_TASK) {
            notificationTaskId = intent.getLongExtra(ReminderIntents.TASK_ID, 0L).takeIf { it > 0 }
        }
    }

    private companion object {
        const val STATE_PENDING_TASK = "pending_notification_task"
    }
```

### `app/src/main/java/com/jhouanese/cue/ui/navigation/CueNavHost.kt`

Remove the imports for `LocalContext` and `TaskRepository`. Add these imports.

```kotlin
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.jhouanese.cue.CueApplication
import com.jhouanese.cue.ui.screens.ReminderAccessScreen
import com.jhouanese.cue.ui.screens.ReminderTaskScreen
```

Change the `CueNavHost` signature to accept the application, the incoming task ID, and an acknowledgment callback. Keep the nav controller line and replace the old `applicationContext` variable with the repository line below.

```kotlin
fun CueNavHost(
    application: CueApplication,
    notificationTaskId: Long?,
    onTaskOpened: () -> Unit,
) {
    val navController = rememberNavController()
    val repository = application.taskRepository
```

Inside the home destination’s `AddTaskViewModel` call, change `applicationContext.getSharedPreferences` to `application.getSharedPreferences`. Replace the old `HomeScreen(homeViewModel, addTaskViewModel)` call with this one.

```kotlin
            HomeScreen(homeViewModel, addTaskViewModel, onReminderAccess = {
                navController.navigate("reminder_access") { launchSingleTop = true }
            })
```

Directly after the home destination’s closing brace, insert the new destinations inside `NavHost`.

```kotlin
        composable("reminder_access") {
            ReminderAccessScreen(
                scheduler = application.reminderScheduler,
                notifications = application.reminderNotifications,
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = "task/{taskId}",
            arguments = listOf(navArgument("taskId") { type = NavType.LongType }),
        ) { entry ->
            ReminderTaskScreen(
                repository = repository,
                taskId = checkNotNull(entry.arguments).getLong("taskId"),
                onBack = { navController.popBackStack() },
            )
        }
```

After the closing brace of `NavHost`, insert this effect before the final brace of `CueNavHost`.

```kotlin
    LaunchedEffect(notificationTaskId) {
        if (notificationTaskId != null) {
            navController.navigate("task/$notificationTaskId") {
                popUpTo("home")
                launchSingleTop = true
            }
            onTaskOpened()
        }
    }
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/HomeScreen.kt`

Add `import androidx.compose.material3.TextButton`. Change the Home screen signature to accept an action that opens reminder access.

```kotlin
fun HomeScreen(
    viewModel: HomeViewModel,
    addTaskViewModel: AddTaskViewModel,
    onReminderAccess: () -> Unit,
) {
```

Replace the `actions` argument of `TopAppBar` inside `HomeScreen` with this block.

```kotlin
                actions = {
                    TextButton(onClick = onReminderAccess) {
                        Text(stringResource(R.string.reminder_access_title))
                    }
                    DatabaseCheckButton()
                },
```

### `app/src/debug/res/values/database_check_strings.xml`

Add these lines directly after `database_check_open_home`.

```xml
    <string name="database_check_reminder_task">Cue reminder test</string>
    <string name="database_check_schedule_reminder">Add a 2-minute reminder test</string>
    <string name="database_check_move_reminder">Move test deadline 2 minutes later</string>
```

### `app/src/debug/java/com/jhouanese/cue/DatabaseCheckActivity.kt`

Remove the `AppDatabase` import. Replace the activity’s repository property with this line.

```kotlin
    private val repository get() = (application as CueApplication).taskRepository
```

Inside `DatabaseCheckScreen`, add these lines directly after `val sampleTitle`.

```kotlin
    val reminderTestTitle = stringResource(R.string.database_check_reminder_task)
    val reminderTestTask = tasks.map { it.task }
        .filter { it.title == reminderTestTitle && !it.isDone && it.deadlineMillis != null }
        .maxByOrNull { it.id }
```

Inside `LazyColumn`, add these two items after the **Open Cue Home** button’s item and before the `if (saveFailed)` item.

```kotlin
        item {
            Button(
                enabled = sampleCategory != null && !saving,
                onClick = {
                    saveExamples { categoryId ->
                        val nowMillis = System.currentTimeMillis()
                        repository.addTask(
                            Task(
                                title = reminderTestTitle,
                                categoryId = categoryId,
                                deadlineMillis = nowMillis + Duration.ofMinutes(2).toMillis(),
                                createdAt = nowMillis,
                            ),
                        )
                    }
                },
            ) {
                Text(stringResource(R.string.database_check_schedule_reminder))
            }
        }
        item {
            OutlinedButton(
                enabled = reminderTestTask != null && !saving,
                onClick = {
                    val task = reminderTestTask ?: return@OutlinedButton
                    val deadline = checkNotNull(task.deadlineMillis)
                    saveExamples {
                        val shiftedDeadline = maxOf(deadline, System.currentTimeMillis()) +
                            Duration.ofMinutes(2).toMillis()
                        repository.updateTask(task.copy(deadlineMillis = shiftedDeadline))
                    }
                },
            ) {
                Text(stringResource(R.string.database_check_move_reminder))
            }
        }
```

## Complete source for the new files

### `app/src/main/java/com/jhouanese/cue/CueApplication.kt`

```kotlin
package com.jhouanese.cue

import android.app.Application
import com.jhouanese.cue.data.local.AppDatabase
import com.jhouanese.cue.data.repository.TaskRepository
import com.jhouanese.cue.notifications.ReminderNotifications
import com.jhouanese.cue.notifications.ReminderScheduler

class CueApplication : Application() {
    val reminderScheduler by lazy { ReminderScheduler(this) }
    val reminderNotifications by lazy { ReminderNotifications(this) }
    val taskRepository by lazy {
        TaskRepository(AppDatabase.getInstance(this), reminderScheduler, reminderNotifications)
    }

    override fun onCreate() {
        super.onCreate()
        reminderNotifications.createChannel()
    }
}
```

### `app/src/main/java/com/jhouanese/cue/notifications/ReminderIntents.kt`

```kotlin
package com.jhouanese.cue.notifications

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.jhouanese.cue.MainActivity

internal object ReminderIntents {
    const val ALARM = "com.jhouanese.cue.action.REMINDER"
    const val MARK_DONE = "com.jhouanese.cue.action.MARK_DONE"
    const val SNOOZE_TEN = "com.jhouanese.cue.action.SNOOZE_TEN"
    const val SNOOZE_HOUR = "com.jhouanese.cue.action.SNOOZE_HOUR"
    const val OPEN_TASK = "com.jhouanese.cue.action.OPEN_TASK"
    const val REMINDER_ID = "reminder_id"
    const val TRIGGER_MILLIS = "trigger_millis"
    const val TASK_ID = "task_id"

    fun reminder(context: Context, action: String, reminderId: Long): Intent {
        return Intent(context, ReminderReceiver::class.java)
            .setAction(action)
            .setData(Uri.parse("cue://reminder/$reminderId"))
            .putExtra(REMINDER_ID, reminderId)
    }

    fun openTask(context: Context, taskId: Long): Intent {
        return Intent(context, MainActivity::class.java)
            .setAction(OPEN_TASK)
            .setData(Uri.parse("cue://task/$taskId"))
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(TASK_ID, taskId)
    }
}
```

### `app/src/main/java/com/jhouanese/cue/notifications/ReminderScheduler.kt`

```kotlin
package com.jhouanese.cue.notifications

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.util.Log
import com.jhouanese.cue.data.local.Reminder

class ReminderScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExactly(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
    }

    @SuppressLint("ScheduleExactAlarm")
    fun schedule(reminder: Reminder) {
        if (reminder.triggerMillis <= System.currentTimeMillis()) return

        val intent = ReminderIntents.reminder(context, ReminderIntents.ALARM, reminder.id)
            .putExtra(ReminderIntents.TRIGGER_MILLIS, reminder.triggerMillis)
        val operation = PendingIntent.getBroadcast(
            context,
            reminder.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            if (canScheduleExactly()) {
                try {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        reminder.triggerMillis,
                        operation,
                    )
                    return
                } catch (exception: SecurityException) {
                    Log.w("CueAlarms", "Exact alarm access changed while scheduling", exception)
                }
            }
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerMillis, operation)
        } catch (exception: IllegalStateException) {
            Log.e("CueAlarms", "Android could not register reminder ${reminder.id}", exception)
        }
    }

    fun cancel(reminderId: Long) {
        val operation = PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            ReminderIntents.reminder(context, ReminderIntents.ALARM, reminderId),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(operation)
        operation.cancel()
    }

    fun reschedule(reminders: List<Reminder>) {
        reminders.forEach(::schedule)
    }
}
```

### `app/src/main/java/com/jhouanese/cue/notifications/ReminderNotifications.kt`

```kotlin
package com.jhouanese.cue.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.Reminder
import com.jhouanese.cue.data.local.Task

class ReminderNotifications(private val context: Context) {
    private val systemNotifications = context.getSystemService(NotificationManager::class.java)
    private val compatNotifications = NotificationManagerCompat.from(context)

    fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.reminder_channel_description)
        }
        systemNotifications.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun areNotificationsEnabled(): Boolean {
        return hasNotificationPermission() && compatNotifications.areNotificationsEnabled() &&
            systemNotifications.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    @SuppressLint("MissingPermission")
    fun show(task: Task, reminder: Reminder) {
        if (!areNotificationsEnabled()) return

        val openTask = PendingIntent.getActivity(
            context,
            task.id.toInt(),
            ReminderIntents.openTask(context, task.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_reminder_notification)
            .setContentTitle(task.title)
            .setContentText(context.getString(R.string.reminder_notification_text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(openTask)
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.reminder_mark_done), action(ReminderIntents.MARK_DONE, reminder))
            .addAction(0, context.getString(R.string.reminder_snooze_ten), action(ReminderIntents.SNOOZE_TEN, reminder))
            .addAction(0, context.getString(R.string.reminder_snooze_hour), action(ReminderIntents.SNOOZE_HOUR, reminder))
            .build()
        try {
            compatNotifications.notify(task.id.toString(), NOTIFICATION_ID, notification)
        } catch (exception: SecurityException) {
            Log.w("CueNotifications", "Notification access changed before posting", exception)
        }
    }

    fun cancel(taskId: Long) {
        compatNotifications.cancel(taskId.toString(), NOTIFICATION_ID)
    }

    private fun action(action: String, reminder: Reminder): PendingIntent {
        val intent = ReminderIntents.reminder(context, action, reminder.id)
            .putExtra(ReminderIntents.TRIGGER_MILLIS, reminder.triggerMillis)
        return PendingIntent.getBroadcast(
            context,
            reminder.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_ID = "cue_deadline_reminders"
        private const val NOTIFICATION_ID = 1
    }
}
```

### `app/src/main/java/com/jhouanese/cue/notifications/ReminderReceiver.kt`

```kotlin
package com.jhouanese.cue.notifications

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.jhouanese.cue.CueApplication
import com.jhouanese.cue.data.repository.TaskRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(ReminderIntents.REMINDER_ID, 0L)
        val triggerMillis = intent.getLongExtra(ReminderIntents.TRIGGER_MILLIS, 0L)
        if (reminderId <= 0 || triggerMillis <= 0) return

        val action = intent.action
        runReminderWork(context) { repository ->
            when (action) {
                ReminderIntents.ALARM -> repository.deliverReminder(reminderId, triggerMillis)
                ReminderIntents.MARK_DONE -> repository.completeFromReminder(reminderId, triggerMillis)
                ReminderIntents.SNOOZE_TEN -> repository.snoozeReminder(reminderId, triggerMillis, 10)
                ReminderIntents.SNOOZE_HOUR -> repository.snoozeReminder(reminderId, triggerMillis, 60)
            }
        }
    }
}

class ReminderRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            -> runReminderWork(context) { it.rescheduleFutureReminders() }
        }
    }
}

private fun BroadcastReceiver.runReminderWork(
    context: Context,
    work: suspend (TaskRepository) -> Unit,
) {
    val pending = goAsync()
    val application = context.applicationContext as CueApplication
    CoroutineScope(Dispatchers.IO).launch {
        try {
            work(application.taskRepository)
        } catch (exception: Exception) {
            Log.e("CueReminders", "The reminder receiver could not finish its work", exception)
        } finally {
            pending.finish()
        }
    }
}
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/ReminderAccessScreen.kt`

```kotlin
package com.jhouanese.cue.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jhouanese.cue.R
import com.jhouanese.cue.notifications.ReminderNotifications
import com.jhouanese.cue.notifications.ReminderScheduler

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReminderAccessScreen(
    scheduler: ReminderScheduler,
    notifications: ReminderNotifications,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var notificationPermission by remember { mutableStateOf(notifications.hasNotificationPermission()) }
    var notificationsEnabled by remember { mutableStateOf(notifications.areNotificationsEnabled()) }
    var exactAlarmsAllowed by remember { mutableStateOf(scheduler.canScheduleExactly()) }
    var settingsFailed by remember { mutableStateOf(false) }

    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationPermission = notifications.hasNotificationPermission()
        notificationsEnabled = notifications.areNotificationsEnabled()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationPermission = notifications.hasNotificationPermission()
        notificationsEnabled = notifications.areNotificationsEnabled()
        exactAlarmsAllowed = scheduler.canScheduleExactly()
    }

    fun openSettings(intent: Intent) {
        settingsFailed = false
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            settingsFailed = true
        } catch (_: SecurityException) {
            settingsFailed = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.reminder_access_title)) },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text(stringResource(R.string.reminder_back)) }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.reminder_notifications_heading),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(stringResource(
                if (notificationsEnabled) R.string.reminder_notifications_on else R.string.reminder_notifications_off,
            ))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationPermission) {
                Button(onClick = { permissionRequest.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                    Text(stringResource(R.string.reminder_allow_notifications))
                }
            }
            if (!notificationsEnabled) {
                TextButton(
                    onClick = {
                        openSettings(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                    },
                ) {
                    Text(stringResource(R.string.reminder_notification_settings))
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Text(stringResource(R.string.reminder_exact_heading), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(if (exactAlarmsAllowed) R.string.reminder_exact_on else R.string.reminder_exact_off))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !exactAlarmsAllowed) {
                Button(
                    onClick = {
                        openSettings(Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.fromParts("package", context.packageName, null),
                        ))
                    },
                ) {
                    Text(stringResource(R.string.reminder_allow_exact))
                }
            }
            if (settingsFailed) {
                Text(
                    text = stringResource(R.string.reminder_settings_failed),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
```

### `app/src/main/java/com/jhouanese/cue/ui/screens/ReminderTaskScreen.kt`

```kotlin
package com.jhouanese.cue.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.TaskWithCategory
import com.jhouanese.cue.data.repository.TaskRepository
import java.util.Date
import kotlinx.coroutines.flow.map

private data class TaskLookup(val result: TaskWithCategory?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReminderTaskScreen(repository: TaskRepository, taskId: Long, onBack: () -> Unit) {
    val lookup by remember(repository, taskId) {
        repository.observeTask(taskId).map(::TaskLookup)
    }.collectAsStateWithLifecycle(initialValue = null)
    val item = lookup?.result

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.reminder_task_heading)) },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text(stringResource(R.string.reminder_back)) }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                lookup == null -> CircularProgressIndicator()
                item == null -> Text(stringResource(R.string.reminder_task_unavailable))
                else -> {
                    val context = LocalContext.current
                    val deadline = item.task.deadlineMillis?.let(::Date)
                    Text(item.task.title, style = MaterialTheme.typography.headlineSmall)
                    Text(item.category.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (deadline == null) stringResource(R.string.home_no_deadline)
                        else stringResource(
                            R.string.add_task_deadline_preview,
                            DateFormat.getMediumDateFormat(context).format(deadline),
                            DateFormat.getTimeFormat(context).format(deadline),
                        ),
                    )
                    if (item.task.isDone) Text(stringResource(R.string.home_task_completed))
                    if (item.task.notes.isNotBlank()) Text(item.task.notes)
                }
            }
        }
    }
}
```

### `app/src/main/res/drawable/ic_reminder_notification.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="M12,2a2,2 0,0 1,2 2v0.35A6.75,6.75 0,0 1,18.75 11v4.25l1.75,1.75V19H3.5v-2l1.75,-1.75V11A6.75,6.75 0,0 1,10 4.35V4a2,2 0,0 1,2 -2zM9.5,20.5h5a2.5,2.5 0,0 1,-5 0z" />
</vector>
```

### `app/src/main/res/values/reminder_strings.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="reminder_channel_name">Deadline reminders</string>
    <string name="reminder_channel_description">Alerts for Cue tasks and snoozed reminders</string>
    <string name="reminder_notification_text">Task deadline reminder</string>
    <string name="reminder_mark_done">Mark done</string>
    <string name="reminder_snooze_ten">Snooze 10 min</string>
    <string name="reminder_snooze_hour">Snooze 1 hour</string>
    <string name="reminder_access_title">Reminders</string>
    <string name="reminder_back">Back</string>
    <string name="reminder_notifications_heading">Notifications</string>
    <string name="reminder_notifications_on">Cue can show deadline notifications.</string>
    <string name="reminder_notifications_off">Allow notifications to see Cue’s alerts.</string>
    <string name="reminder_allow_notifications">Allow notifications</string>
    <string name="reminder_notification_settings">Notification settings</string>
    <string name="reminder_exact_heading">Exact alarms</string>
    <string name="reminder_exact_on">Exact alarm access is on.</string>
    <string name="reminder_exact_off">Cue uses inexact reminders. Android may deliver them later than the selected time.</string>
    <string name="reminder_allow_exact">Open exact alarm settings</string>
    <string name="reminder_settings_failed">Couldn’t open these settings on this device.</string>
    <string name="reminder_task_heading">Task</string>
    <string name="reminder_task_unavailable">This task is no longer available.</string>
</resources>
```

## Run the Phase 5 check

1. Run the **app** debug build and open **Reminders**. Allow notifications, then open Android’s exact alarm settings and grant Cue access for the timed test.
2. Return to Home and open **Database check**. Tap **Add a 2-minute reminder test** once. You can also use **+ → Custom** to create a task due a few minutes ahead, with **At deadline** selected.
3. Return to Android Home with the system Home button. When the notification arrives, tap its title to open the matching task. On another test reminder, try a snooze or **Mark done**.
4. Add a new test reminder and tap **Move test deadline 2 minutes later** to give yourself time to reboot. Restart the emulator or phone, then unlock it before the new deadline. The future reminder should appear without opening Cue again.

- [ ] **Reminders** shows the notification and exact alarm statuses.
- [ ] A test notification arrives at its scheduled time with **Mark done**, **Snooze 10 min**, and **Snooze 1 hour**.
- [ ] Tapping the notification opens that task.
- [ ] Completing or deleting a task before its reminder cancels the alarm.
- [ ] The future reminder is registered again after a reboot.

Reply **done** when the checks pass, or paste the first error from **Build** or **Logcat**.
