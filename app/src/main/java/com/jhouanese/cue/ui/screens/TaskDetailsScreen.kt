package com.jhouanese.cue.ui.screens

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.Priority
import com.jhouanese.cue.data.local.Subtask
import com.jhouanese.cue.domain.util.presetReminderMinutes
import com.jhouanese.cue.ui.components.CategoryChip
import com.jhouanese.cue.ui.components.CategoryGlyph
import com.jhouanese.cue.ui.components.CompletionCelebration
import com.jhouanese.cue.ui.components.DeadlineDateDialog
import com.jhouanese.cue.ui.components.DeadlineTimeDialog
import com.jhouanese.cue.ui.components.ReminderTimingChips
import com.jhouanese.cue.ui.components.TaskImagePicker
import com.jhouanese.cue.ui.components.TaskImageSection
import com.jhouanese.cue.ui.components.rememberTaskImagePicker
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TaskDetailsScreen(viewModel: TaskDetailsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val deleted by viewModel.deleted.collectAsStateWithLifecycle()
    val imagePicker = rememberTaskImagePicker(viewModel::changeImage)
    val snackbar = remember { SnackbarHostState() }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val details = state
    val edit by viewModel.editSession.collectAsStateWithLifecycle()
    val canSave by remember(viewModel) { derivedStateOf { edit?.draft?.title?.isNotBlank() == true } }
    val isEditing = details?.isEditing == true && details.task != null

    fun cancelEdit() {
        if (busy) return
        if (edit?.hasChanges == true) confirmDiscard = true else viewModel.discardDraft()
    }
    BackHandler(enabled = isEditing || busy) { if (isEditing) cancelEdit() }
    LaunchedEffect(deleted) { if (deleted) onBack() }

    message?.let { messageId ->
        val text = stringResource(messageId)
        LaunchedEffect(messageId) {
            snackbar.showSnackbar(text)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            DetailsAppBar(
                isEditing = isEditing,
                hasTask = details?.task != null,
                busy = busy,
                onBack = onBack,
                onCancel = ::cancelEdit,
                onEdit = viewModel::startEditing,
                onDelete = { confirmDelete = true },
                onSave = viewModel::save,
                canSave = canSave && !imagePicker.loading,
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                details?.task == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (details == null) CircularProgressIndicator()
                    else Text(stringResource(R.string.reminder_task_unavailable))
                }
                isEditing -> TaskDetailsEditor(details, viewModel, busy, imagePicker)
                else -> TaskDetailsReader(details, busy, viewModel::checkSubtask)
            }
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                CompletionCelebration(viewModel.completions)
            }
        }
    }

    if (confirmDiscard && isEditing) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.details_discard_title)) },
            text = { Text(stringResource(R.string.details_discard_body)) },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; viewModel.discardDraft() }) {
                    Text(stringResource(R.string.details_discard))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) {
                    Text(stringResource(R.string.details_keep_editing))
                }
            },
        )
    }
    if (confirmDelete && details?.task != null && !isEditing) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.details_delete_title)) },
            text = { Text(stringResource(R.string.details_delete_body)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; viewModel.deleteTask() }) {
                    Text(stringResource(R.string.home_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.add_task_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailsAppBar(
    isEditing: Boolean,
    hasTask: Boolean,
    busy: Boolean,
    onBack: () -> Unit,
    onCancel: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSave: () -> Unit,
    canSave: Boolean,
) {
    TopAppBar(
        title = { Text(stringResource(if (isEditing) R.string.details_edit_task else R.string.details_title)) },
        navigationIcon = {
            IconButton(onClick = if (isEditing) onCancel else onBack, enabled = !busy) {
                Icon(
                    painterResource(if (isEditing) R.drawable.ic_close else R.drawable.ic_arrow_back),
                    contentDescription = stringResource(if (isEditing) R.string.add_task_cancel else R.string.reminder_back),
                )
            }
        },
        actions = {
            if (isEditing) {
                TextButton(enabled = canSave && !busy, onClick = onSave) {
                    Text(stringResource(R.string.details_save_action))
                }
            } else if (hasTask) {
                IconButton(onClick = onEdit, enabled = !busy) {
                    Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.details_edit_task))
                }
                IconButton(onClick = onDelete, enabled = !busy) {
                    Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.details_delete_task))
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
    imagePicker: TaskImagePicker,
) {
    val item = checkNotNull(details.task)
    val task = item.task
    val session by viewModel.editSession.collectAsStateWithLifecycle()
    val draft by remember(viewModel) { derivedStateOf { session?.draft } }
    val deadlineMillis by remember(viewModel) { derivedStateOf { draft?.deadlineMillis } }
    val selectedId by remember(viewModel) { derivedStateOf { draft?.categoryId } }
    val subtasks by remember(viewModel) { derivedStateOf { draft?.subtasks.orEmpty() } }
    var pickingDate by rememberSaveable(task.id) { mutableStateOf(false) }
    var dateForTimePicker by rememberSaveable(task.id) { mutableStateOf<Long?>(null) }
    val defaults by viewModel.defaults.collectAsStateWithLifecycle()
    val selectedCategory = details.categories.firstOrNull { it.id == selectedId }
        ?: item.category
    val now = rememberTaskClock(deadlineMillis, editing = true)
    val nowMillis = now.toInstant().toEpochMilli()

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            val title = draft?.title.orEmpty()
            OutlinedTextField(
                value = title,
                onValueChange = { value -> viewModel.changeDraft { copy(title = value) } },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.add_task_title)) },
                isError = title.isBlank(),
                supportingText = if (title.isBlank()) {
                    { Text(stringResource(R.string.details_title_required)) }
                } else null,
                singleLine = true,
            )
        }
        item {
            OutlinedTextField(
                value = draft?.notes.orEmpty(),
                onValueChange = { value -> viewModel.changeDraft { copy(notes = value) } },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.details_notes)) },
                minLines = 3,
                maxLines = 8,
            )
        }
        item {
            TaskImageSection(draft?.imageName, imagePicker, enabled = !busy,
                onRemove = { viewModel.changeImage(null) })
        }
        item {
            Column {
                Text(stringResource(R.string.add_task_category), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    details.categories.forEach { category ->
                        FilterChip(
                            selected = selectedId == category.id,
                            enabled = !busy,
                            onClick = { viewModel.changeDraft { copy(categoryId = category.id) } },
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
                            selected = choice == draft?.priority,
                            enabled = !busy,
                            onClick = { viewModel.changeDraft { copy(priority = choice) } },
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
                        TextButton(onClick = { viewModel.changeDraft { copy(deadlineMillis = null) } }, enabled = !busy) {
                            Text(stringResource(R.string.details_clear_deadline))
                        }
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                    value = draft?.isDone == true,
                    enabled = !busy,
                    role = Role.Checkbox,
                    onValueChange = { value -> viewModel.changeDraft { copy(isDone = value) } },
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Checkbox(checked = draft?.isDone == true, onCheckedChange = null, enabled = !busy)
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
        items(subtasks, key = { "subtask-${it.id}" }, contentType = { "subtask" }) { subtask ->
            val checkboxLabel = stringResource(R.string.details_subtask_check, subtask.title)
            val deleteLabel = stringResource(R.string.details_subtask_delete, subtask.title)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = subtask.isDone,
                    onCheckedChange = { checked ->
                        viewModel.changeDraft {
                            copy(subtasks = subtasks.map { if (it.id == subtask.id) it.copy(isDone = checked) else it })
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.semantics { contentDescription = checkboxLabel },
                )
                Text(subtask.title, modifier = Modifier.weight(1f))
                TextButton(
                    onClick = { viewModel.changeDraft { copy(subtasks = subtasks.filterNot { it.id == subtask.id }) } },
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
                    value = session?.subtaskTitle.orEmpty(),
                    onValueChange = viewModel::changeSubtaskTitle,
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    label = { Text(stringResource(R.string.details_subtask_title)) },
                    singleLine = true,
                )
                TextButton(
                    onClick = viewModel::addSubtask,
                    enabled = !session?.subtaskTitle.isNullOrBlank() && !busy,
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
                val choices = draft?.reminderMinutes.orEmpty()
                ReminderTimingChips(
                    deadlineMillis = draftDeadline,
                    nowMillis = nowMillis,
                    options = remember(defaults.customReminders, choices) {
                        (presetReminderMinutes + defaults.customReminders + choices).distinct()
                    },
                    choices = choices,
                    enabled = !busy,
                    onChoicesChanged = { choices -> viewModel.changeDraft { copy(reminderMinutes = choices.sortedDescending()) } },
                )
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
                viewModel.changeDraft { copy(deadlineMillis = it) }
                dateForTimePicker = null
            },
        )
    }
}

@Composable
private fun TaskDetailsReader(
    details: TaskDetailsState,
    busy: Boolean,
    onCheckSubtask: (Subtask, Boolean) -> Unit,
) {
    val item = checkNotNull(details.task)
    val task = item.task
    val now = rememberTaskClock(task.deadlineMillis?.takeUnless { task.isDone }, editing = false)
    val colors = MaterialTheme.colorScheme
    val priorityLabel = when (task.priority) {
        Priority.LOW -> R.string.home_priority_low
        Priority.MEDIUM -> R.string.home_priority_medium
        Priority.HIGH -> R.string.home_priority_high
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(task.title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CategoryChip(item.category)
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (task.priority == Priority.HIGH) colors.errorContainer else colors.secondaryContainer,
                    ) {
                        Text(
                            stringResource(priorityLabel),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DetailsSectionHeading(R.string.add_task_deadline)
                val deadline = task.deadlineMillis
                Text(deadline?.let { detailsDeadline(it, now) } ?: stringResource(R.string.home_no_deadline))
                if (deadline != null && deadline < now.toInstant().toEpochMilli() && !task.isDone) {
                    Text(stringResource(R.string.home_overdue), color = colors.error, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DetailsSectionHeading(R.string.details_notes)
                if (task.notes.isBlank()) Text(stringResource(R.string.details_no_notes), color = colors.onSurfaceVariant)
                else Text(task.notes)
            }
        }
        if (task.imageName != null) {
            item { TaskImageSection(task.imageName) }
        }
        item { DetailsSectionHeading(R.string.details_subtasks, divider = true) }
        if (details.subtasks.isEmpty()) {
            item { Text(stringResource(R.string.details_no_subtasks), color = colors.onSurfaceVariant) }
        }
        items(details.subtasks, key = { "subtask-${it.id}" }) { subtask ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                    value = subtask.isDone,
                    enabled = !busy,
                    role = Role.Checkbox,
                    onValueChange = { onCheckSubtask(subtask, it) },
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Checkbox(checked = subtask.isDone, onCheckedChange = null, enabled = !busy)
                Text(subtask.title)
            }
        }
        item { DetailsSectionHeading(R.string.add_task_reminders, divider = true) }
        if (details.reminders.isEmpty()) {
            item { Text(stringResource(R.string.details_no_reminders), color = colors.onSurfaceVariant) }
        }
        items(details.reminders, key = { "reminder-${it.id}" }) { reminder ->
            Text(detailsDateTime(reminder.triggerMillis))
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HorizontalDivider()
                Text(
                    stringResource(R.string.details_created_on, detailsDateTime(task.createdAt)),
                    color = colors.onSurfaceVariant,
                )
                if (task.isDone) {
                    Text(
                        task.completedAt?.let { stringResource(R.string.details_completed_on, detailsDateTime(it)) }
                            ?: stringResource(R.string.details_completed),
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailsSectionHeading(label: Int, divider: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (divider) HorizontalDivider()
        Text(stringResource(label), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    }
}

@Composable
private fun detailsDeadline(millis: Long, now: ZonedDateTime): String {
    val context = LocalContext.current
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    return remember(context, millis, locale, now.zone, now.year, DateFormat.is24HourFormat(context)) {
        val date = Instant.ofEpochMilli(millis).atZone(now.zone)
        val skeleton = if (date.year == now.year) "EEEMMMd" else "yEEEMMMd"
        val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
        resources.getString(
            R.string.details_date_time,
            date.format(DateTimeFormatter.ofPattern(pattern, locale)),
            DateFormat.getTimeFormat(context).format(Date(millis)),
        )
    }
}

@Composable
private fun detailsDateTime(millis: Long): String {
    val context = LocalContext.current
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    return remember(context, millis, locale, ZoneId.systemDefault(), DateFormat.is24HourFormat(context)) {
        val date = Date(millis)
        resources.getString(
            R.string.details_date_time,
            DateFormat.getMediumDateFormat(context).format(date),
            DateFormat.getTimeFormat(context).format(date),
        )
    }
}
