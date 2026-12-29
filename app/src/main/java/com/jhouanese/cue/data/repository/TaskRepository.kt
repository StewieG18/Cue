package com.jhouanese.cue.data.repository

import androidx.room.withTransaction
import com.jhouanese.cue.data.images.TaskImageStore
import com.jhouanese.cue.data.local.AllTasksPage
import com.jhouanese.cue.data.local.AppDatabase
import com.jhouanese.cue.data.local.Category
import com.jhouanese.cue.data.local.Reminder
import com.jhouanese.cue.data.local.Subtask
import com.jhouanese.cue.data.local.Task
import com.jhouanese.cue.data.local.TaskSnapshot
import com.jhouanese.cue.data.local.TaskWithCategory
import com.jhouanese.cue.data.local.TodayTasks
import com.jhouanese.cue.data.local.TodayWindow
import com.jhouanese.cue.domain.model.TaskDetailsDraft
import com.jhouanese.cue.domain.util.presetReminderMinutes
import com.jhouanese.cue.domain.util.reminderTriggerMillis
import com.jhouanese.cue.domain.util.selectedReminderTimings
import com.jhouanese.cue.notifications.ReminderNotifications
import com.jhouanese.cue.notifications.ReminderScheduler
import java.time.Instant
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface CategoryRemoval {
    data object EmptyOnly : CategoryRemoval
    data class MoveTasks(val destinationId: Long) : CategoryRemoval
    data object DeleteTasks : CategoryRemoval
}

enum class TaskEditResult {
    SAVED,
    COMPLETED,
    DEADLINE_PASSED,
    MISSING,
    CATEGORY_MISSING,
}

class TaskRepository(
    private val database: AppDatabase,
    private val scheduler: ReminderScheduler,
    private val notifications: ReminderNotifications,
    private val onTasksChanged: suspend () -> Unit,
    internal val images: TaskImageStore,
    private val defaultReminders: () -> List<Long> = { presetReminderMinutes },
) {
    private val taskDao = database.taskDao()
    private val categoryDao = database.categoryDao()
    private val reminderDao = database.reminderDao()
    private val subtaskDao = database.subtaskDao()
    private val reminderChanges = Mutex()

    val tasks: Flow<List<TaskWithCategory>> = taskDao.observeAllWithCategory()
    val categories: Flow<List<Category>> = categoryDao.observeAll().distinctUntilChanged()
    val openItems = taskDao.observeOpenItems().distinctUntilChanged()
    val searchItems = taskDao.observeSearchItems().distinctUntilChanged()
    val categoryCounts = taskDao.observeCategoryCounts()
        .map { counts -> counts.associate { it.categoryId to it.taskCount } }
        .distinctUntilChanged()

    fun observeMonth(month: YearMonth, zone: ZoneId) = taskDao.observeMonth(
        month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli(),
        month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli(),
    ).distinctUntilChanged()

    fun observeOverdue(nowMillis: Long = System.currentTimeMillis()): Flow<List<TaskWithCategory>> {
        return taskDao.observeOverdue(nowMillis)
    }

    fun observeToday(
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Flow<List<TaskWithCategory>> {
        return taskDao.observeToday(nowMillis, tomorrowStartMillis(nowMillis, zoneId))
    }

    fun observeUpcoming(
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Flow<List<TaskWithCategory>> {
        return taskDao.observeUpcoming(tomorrowStartMillis(nowMillis, zoneId))
    }

    fun observeByCategory(categoryId: Long): Flow<List<TaskWithCategory>> {
        return taskDao.observeByCategory(categoryId)
    }

    fun searchByTitle(query: String): Flow<List<TaskWithCategory>> {
        val fragment = query.trim()
        return tasks.map { items -> items.filter { it.task.title.contains(fragment, ignoreCase = true) } }
            .flowOn(Dispatchers.Default)
    }

    fun observeDone(): Flow<List<TaskWithCategory>> = taskDao.observeDone()

    suspend fun todayTasks(
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): TodayTasks = database.withTransaction {
        val window = TodayWindow(nowMillis, zone)
        val counts = taskDao.todayCounts(window.start, window.now, window.end)
        val overdue = taskDao.openDueBetween(Long.MIN_VALUE, window.now, TodayTasks.MAX_ROWS)
        // Keep the next upcoming task for Small even if overdue tasks fill Large.
        val remaining = (TodayTasks.MAX_ROWS - overdue.size).coerceAtLeast(1)
        val upcoming = taskDao.openDueBetween(window.now, window.end, remaining)
        TodayTasks(window, counts, overdue, upcoming)
    }

    suspend fun allTasksPage(
        requestedPage: Int,
        window: TodayWindow = TodayWindow(System.currentTimeMillis(), ZoneId.systemDefault()),
    ): AllTasksPage = database.withTransaction {
        val summary = taskDao.openWidgetSummary(window.now)
        val page = requestedPage.coerceIn(0, summary.lastPage)
        val rows = taskDao.openWidgetTasks(AllTasksPage.PAGE_SIZE, page * AllTasksPage.PAGE_SIZE)
        AllTasksPage(window, summary, page, rows)
    }

    fun observeTask(taskId: Long): Flow<TaskWithCategory?> = taskDao.observeById(taskId)

    fun observeSubtasks(taskId: Long): Flow<List<Subtask>> = subtaskDao.observeForTask(taskId)

    fun observeReminders(taskId: Long): Flow<List<Reminder>> = reminderDao.observeForTask(taskId)

    suspend fun addSubtask(subtask: Subtask) {
        subtaskDao.insert(subtask)
    }

    suspend fun updateSubtask(subtask: Subtask) = subtaskDao.update(subtask)

    suspend fun deleteSubtask(subtask: Subtask) = subtaskDao.delete(subtask)

    suspend fun saveCategory(category: Category): Boolean {
        val saved = if (category.id == 0L) {
            categoryDao.insert(category) > 0L
        } else {
            categoryDao.update(category) > 0
        }
        if (saved) onTasksChanged()
        return saved
    }

    suspend fun setCategoryDefaultTime(categoryId: Long, time: LocalTime): Boolean {
        return categoryDao.updateDefaultTime(categoryId, time.hour, time.minute) > 0
    }

    suspend fun deleteCategory(category: Category, removal: CategoryRemoval): Boolean = changeReminders {
        var deletedImages = emptyList<String>()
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
                    deletedImages = taskDao.imageNamesForCategory(category.id)
                    val reminders = reminderDao.getForCategory(category.id)
                    taskDao.deleteForCategory(category.id)
                    taskIds to reminders
                }
            }
            categoryDao.delete(category)
            result
        } ?: return@changeReminders false

        val (deletedTaskIds, deletedReminders) = deletedRecords
        deletedImages.forEach(images::discard)
        val remindersByTask = deletedReminders.groupBy { it.taskId }
        deletedTaskIds.forEach { cancelReminders(it, remindersByTask[it].orEmpty()) }
        onTasksChanged()
        true
    }

    suspend fun addTask(task: Task): Long {
        val triggers = task.deadlineMillis?.let { deadline ->
            defaultReminders().map { it.reminderTriggerMillis(deadline) }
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
            onTasksChanged()
            taskId
        }

    suspend fun addTasks(tasks: List<Task>) {
        database.withTransaction {
            tasks.forEach { taskDao.insert(it) }
        }
        onTasksChanged()
    }

    suspend fun updateTask(task: Task) = changeReminders {
        val previous = taskDao.findSnapshot(task.id) ?: return@changeReminders
        updateTaskAndAlarms(previous, task)
    }

    internal suspend fun saveTaskDetails(
        taskId: Long,
        original: TaskDetailsDraft,
        draft: TaskDetailsDraft,
    ): TaskEditResult = changeReminders {
        val previous = taskDao.findSnapshot(taskId) ?: return@changeReminders TaskEditResult.MISSING
        val task = previous.task
        val now = System.currentTimeMillis()
        val deadline = if (draft.deadlineMillis != original.deadlineMillis) draft.deadlineMillis else task.deadlineMillis
        if (deadline != null && deadline != task.deadlineMillis && deadline < now) {
            return@changeReminders TaskEditResult.DEADLINE_PASSED
        }
        val categoryId = draft.categoryId.takeIf { it != original.categoryId } ?: task.categoryId
        if (categoryDao.findById(categoryId) == null) return@changeReminders TaskEditResult.CATEGORY_MISSING

        val isDone = draft.isDone.takeIf { it != original.isDone } ?: task.isDone
        val updated = task.copy(
            title = draft.title.trim().takeIf { draft.title != original.title } ?: task.title,
            notes = draft.notes.takeIf { it != original.notes } ?: task.notes,
            imageName = if (draft.imageName != original.imageName) draft.imageName else task.imageName,
            deadlineMillis = deadline,
            categoryId = categoryId,
            priority = draft.priority.takeIf { it != original.priority } ?: task.priority,
            isDone = isDone,
            completedAt = if (isDone == task.isDone) task.completedAt else now.takeIf { isDone },
        )
        val reminderChoices = draft.reminderMinutes.takeIf {
            deadline != task.deadlineMillis || it != original.reminderMinutes
        }
        updateTaskAndAlarms(previous, updated, reminderChoices) {
            if (draft.subtasks != original.subtasks) {
                val edited = draft.subtasks.associateBy { it.id }
                val before = original.subtasks.associateBy { it.id }
                previous.subtasks.filter { it.id in before }.forEach { subtask ->
                    val change = edited[subtask.id]
                    if (change == null) subtaskDao.delete(subtask)
                    else if (change.isDone != before.getValue(subtask.id).isDone) {
                        subtaskDao.update(subtask.copy(isDone = change.isDone))
                    }
                }
                draft.subtasks.filter { it.id < 0 }.forEach {
                    subtaskDao.insert(Subtask(taskId = taskId, title = it.title, isDone = it.isDone))
                }
            }
        }
        if (isDone && !task.isDone) TaskEditResult.COMPLETED else TaskEditResult.SAVED
    }

    private suspend fun updateTaskAndAlarms(
        previous: TaskSnapshot,
        task: Task,
        reminderChoices: List<Long>? = null,
        saveSubtasks: suspend () -> Unit = {},
    ) {
        val oldDeadline = previous.task.deadlineMillis
        val newDeadline = task.deadlineMillis
        val deadlineChanged = oldDeadline != newDeadline
        val regularReminders = previous.reminders.filterNot { it.isSnooze }
        val oldTriggers = regularReminders.map { it.triggerMillis }.toSet()
        val desiredTriggers = if (newDeadline != null && (deadlineChanged || reminderChoices != null)) {
            val choices = reminderChoices ?: if (oldDeadline == null) defaultReminders()
                else selectedReminderTimings(oldDeadline, regularReminders)
            choices
                .map { it.reminderTriggerMillis(newDeadline) }
                .toSet()
        } else {
            emptySet()
        }
        val removed = when {
            deadlineChanged -> previous.reminders
            newDeadline != null && reminderChoices != null -> {
                regularReminders.filter { it.triggerMillis !in desiredTriggers }
            }
            else -> emptyList()
        }
        val now = System.currentTimeMillis()
        val newTriggers = desiredTriggers.filter { it > now && (deadlineChanged || it !in oldTriggers) }
        val added = database.withTransaction {
            if (task != previous.task) taskDao.update(task)
            saveSubtasks()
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
        if (task.imageName != previous.task.imageName) images.discard(previous.task.imageName)
        if (task != previous.task) onTasksChanged()
    }

    suspend fun deleteTask(task: Task) {
        deletePermanently(task.id)
    }

    suspend fun deletePermanently(taskId: Long) {
        val snapshot = deleteTaskWithUndo(taskId) ?: return
        images.discard(snapshot.task.imageName)
    }

    suspend fun completeTask(taskId: Long, completedAt: Long): Boolean = changeReminders {
        completeTaskAndCancelAlarms(taskId, completedAt)
    }

    suspend fun undoCompletion(taskId: Long, completedAt: Long) = changeReminders {
        if (taskDao.undoCompletion(taskId, completedAt) > 0) {
            scheduler.reschedule(reminderDao.getForTask(taskId))
            onTasksChanged()
        }
    }

    suspend fun reopenTask(taskId: Long) = changeReminders {
        if (taskDao.reopen(taskId) > 0) {
            scheduler.reschedule(reminderDao.getForTask(taskId))
            onTasksChanged()
        }
    }

    suspend fun deleteTaskWithUndo(taskId: Long): TaskSnapshot? = changeReminders {
        val snapshot = database.withTransaction {
            taskDao.findSnapshot(taskId)?.also { taskDao.delete(it.task) }
        }
        if (snapshot != null) {
            cancelReminders(taskId, snapshot.reminders)
            onTasksChanged()
        }
        snapshot
    }

    suspend fun restoreTask(snapshot: TaskSnapshot) = changeReminders {
        database.withTransaction {
            taskDao.insert(snapshot.task)
            snapshot.reminders.forEach { reminderDao.insert(it) }
            snapshot.subtasks.forEach { subtaskDao.insert(it) }
        }
        if (!snapshot.task.isDone) scheduler.reschedule(snapshot.reminders)
        onTasksChanged()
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

        val pendingSnoozes = snapshot.reminders.filter { it.triggerMillis > now && it.isSnooze }
        val snoozeTime = now + TimeUnit.MINUTES.toMillis(minutes)
        val snooze = database.withTransaction {
            pendingSnoozes.forEach { reminderDao.delete(it) }
            val pending = Reminder(taskId = reminder.taskId, triggerMillis = snoozeTime, isSnooze = true)
            pending.copy(id = reminderDao.insert(pending))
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

    private suspend fun completeTaskAndCancelAlarms(taskId: Long, completedAt: Long): Boolean {
        val markedDone = taskDao.markDone(taskId, completedAt) > 0
        if (markedDone) {
            cancelReminders(taskId, reminderDao.getForTask(taskId))
            onTasksChanged()
        }
        return markedDone
    }

    private fun cancelReminders(taskId: Long, reminders: List<Reminder>) {
        reminders.forEach { scheduler.cancel(it.id) }
        notifications.cancel(taskId)
    }

    private suspend fun matchingReminder(reminderId: Long, triggerMillis: Long): Reminder? {
        return reminderDao.findById(reminderId)?.takeIf { it.triggerMillis == triggerMillis }
    }

    private fun tomorrowStartMillis(nowMillis: Long, zoneId: ZoneId): Long {
        return Instant.ofEpochMilli(nowMillis)
            .atZone(zoneId)
            .toLocalDate()
            .plusDays(1)
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()
    }
}
