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
import com.jhouanese.cue.CueApplication
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.Category
import com.jhouanese.cue.data.local.Priority
import com.jhouanese.cue.domain.util.QuickPickOption
import com.jhouanese.cue.domain.util.presetReminderMinutes
import com.jhouanese.cue.domain.util.resolveQuickPick
import com.jhouanese.cue.ui.components.DeadlineDateDialog
import com.jhouanese.cue.ui.components.DeadlineTimeDialog
import com.jhouanese.cue.ui.components.ReminderTimingChips
import com.jhouanese.cue.ui.components.TaskImageSection
import com.jhouanese.cue.ui.components.rememberTaskImagePicker
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddTaskSheet(
    viewModel: AddTaskViewModel,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onManageCategories: () -> Unit,
) {
    val saveState by viewModel.saveState.collectAsStateWithLifecycle()
    val defaults by viewModel.defaults.collectAsStateWithLifecycle()
    val lastUsedCategoryId = remember { viewModel.lastUsedCategoryId }

    var title by rememberSaveable { mutableStateOf("") }
    var imageName by rememberSaveable { mutableStateOf<String?>(null) }
    val images = (LocalContext.current.applicationContext as CueApplication).images
    fun changeImage(name: String?) {
        if (name != imageName) images.discard(imageName)
        imageName = name
    }
    val imagePicker = rememberTaskImagePicker(::changeImage)
    var selectedCategoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var quickPick by rememberSaveable { mutableStateOf<QuickPickOption?>(QuickPickOption.TODAY) }
    var quickPickTime by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var customDeadline by rememberSaveable { mutableStateOf<Long?>(null) }
    var priority by rememberSaveable { mutableStateOf(Priority.MEDIUM) }
    var editedReminderChoices by rememberSaveable { mutableStateOf<List<Long>?>(null) }
    val reminderChoices = editedReminderChoices ?: defaults.defaultReminders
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
    val zone = ZoneId.systemDefault()
    val deadlineMillis = remember(category, selectedPick, quickPickTime, zone, customDeadline) {
        if (category != null && selectedPick != null) {
            resolveQuickPick(selectedPick, category, Instant.ofEpochMilli(quickPickTime).atZone(zone))
        } else {
            customDeadline
        }
    }
    val now = rememberTaskClock(deadlineMillis, editing = true)
    val nowMillis = now.toInstant().toEpochMilli()
    val today = now.toLocalDate()
    val deadline = remember(deadlineMillis, zone) {
        deadlineMillis?.let { Instant.ofEpochMilli(it).atZone(zone) }
    }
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
        if (saving || saveState == AddTaskSaveState.SAVED) return
        changeImage(null)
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

                TaskImageSection(imageName, imagePicker, enabled = !saving, onRemove = { changeImage(null) })

                Column {
                    FieldLabel(R.string.add_task_category)
                    if (categories.isEmpty()) {
                        TextButton(onClick = onManageCategories) {
                            Text(stringResource(R.string.categories_add))
                        }
                    }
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
                        ReminderTimingChips(
                            deadlineMillis = deadlineMillis,
                            nowMillis = nowMillis,
                            options = remember(defaults.customReminders) {
                                presetReminderMinutes + defaults.customReminders
                            },
                            choices = reminderChoices,
                            enabled = !saving,
                            onChoicesChanged = { editedReminderChoices = it },
                        )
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
                    enabled = title.isNotBlank() && category != null && !deadlinePassed && !saving && !imagePicker.loading,
                    onClick = {
                        category?.let {
                            viewModel.save(title, it.id, deadlineMillis, priority, reminderChoices, imageName)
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
    val date = remember(deadline, locale, datePattern) {
        val localizedPattern = DateFormat.getBestDateTimePattern(locale, datePattern)
        deadline.format(DateTimeFormatter.ofPattern(localizedPattern, locale))
    }
    val time = remember(context, deadline, locale, DateFormat.is24HourFormat(context)) {
        val timeFormat = DateFormat.getTimeFormat(context).apply {
            timeZone = TimeZone.getTimeZone(deadline.zone)
        }
        timeFormat.format(Date.from(deadline.toInstant()))
    }
    return stringResource(R.string.add_task_deadline_preview, date, time)
}
