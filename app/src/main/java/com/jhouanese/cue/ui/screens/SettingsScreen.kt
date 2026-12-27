package com.jhouanese.cue.ui.screens

import android.text.format.DateFormat
import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jhouanese.cue.R
import com.jhouanese.cue.data.preferences.CueThemeMode
import com.jhouanese.cue.domain.util.MAX_REMINDER_MINUTES
import com.jhouanese.cue.domain.util.presetReminderMinutes
import com.jhouanese.cue.ui.components.CategoryGlyph
import com.jhouanese.cue.ui.components.CueScreenBar
import com.jhouanese.cue.ui.components.CueTimeDialog
import com.jhouanese.cue.ui.components.reminderTimingLabel
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
internal fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val categoryState by viewModel.categories.collectAsStateWithLifecycle()
    val saveFailed by viewModel.saveFailed.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var editingCategoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var addingReminder by rememberSaveable { mutableStateOf(false) }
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
            contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SettingsHeading(stringResource(R.string.settings_theme))
                Column(Modifier.fillMaxWidth().selectableGroup()) {
                    CueThemeMode.entries.forEach { mode ->
                        val label = when (mode) {
                            CueThemeMode.SYSTEM -> R.string.settings_theme_system
                            CueThemeMode.LIGHT -> R.string.settings_theme_light
                            CueThemeMode.DARK -> R.string.settings_theme_dark
                        }
                        val selected = preferences.theme == mode
                        SettingRow(
                            title = stringResource(label),
                            modifier = Modifier.selectable(
                                selected, role = Role.RadioButton, onClick = { viewModel.setTheme(mode) },
                            ),
                            trailing = { RadioButton(selected, onClick = null) },
                        )
                    }
                }
            }
            item {
                SettingsDivider()
                DefaultRemindersSection(
                    selected = preferences.defaultReminders,
                    custom = preferences.customReminders,
                    onCheckedChange = viewModel::setDefaultReminder,
                    onAdd = { addingReminder = true },
                )
            }
            item {
                SettingsDivider()
                SettingsHeading(stringResource(R.string.settings_default_times))
                if (categories?.isEmpty() == true) {
                    Text(stringResource(R.string.categories_empty), modifier = Modifier.padding(horizontal = 16.dp))
                }
                if (categories == null) CircularProgressIndicator(Modifier.padding(horizontal = 16.dp))
            }
            items(categories.orEmpty(), key = { it.id }) { category ->
                val time = LocalTime.of(category.defaultHour, category.defaultMinute).format(timeFormat)
                SettingRow(
                    title = category.name,
                    subtitle = time,
                    modifier = Modifier.clickable(role = Role.Button) { editingCategoryId = category.id },
                    leading = { CategoryGlyph(category, Modifier.size(20.dp)) },
                )
            }
        }
    }

    if (addingReminder) {
        CustomReminderDialog(
            existing = presetReminderMinutes + preferences.customReminders,
            onDismiss = { addingReminder = false },
            onAdd = {
                viewModel.addCustomReminder(it)
                addingReminder = false
            },
        )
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
private fun DefaultRemindersSection(
    selected: List<Long>,
    custom: List<Long>,
    onCheckedChange: (Long, Boolean) -> Unit,
    onAdd: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        SettingsHeading(stringResource(R.string.settings_default_reminders))
        Text(
            stringResource(R.string.settings_new_tasks),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        (presetReminderMinutes + custom).forEach { minutes ->
            SettingSwitchRow(
                title = reminderTimingLabel(minutes),
                checked = minutes in selected,
                onCheckedChange = { checked -> onCheckedChange(minutes, checked) },
            )
            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
        }
        SettingRow(
            title = stringResource(R.string.settings_add_custom_reminder),
            modifier = Modifier.clickable(role = Role.Button, onClick = onAdd),
            trailing = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    SettingRow(
        title = title,
        subtitle = subtitle,
        modifier = Modifier.toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange),
        trailing = { Switch(checked = checked, onCheckedChange = null) },
    )
}

@Composable
private fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

private enum class ReminderUnit(val minutes: Long, val label: Int) {
    MINUTES(1, R.string.reminder_unit_minutes),
    HOURS(60, R.string.reminder_unit_hours),
    DAYS(1_440, R.string.reminder_unit_days),
}

@Composable
private fun CustomReminderDialog(existing: List<Long>, onDismiss: () -> Unit, onAdd: (Long) -> Unit) {
    var value by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf(ReminderUnit.MINUTES) }
    val max = MAX_REMINDER_MINUTES / unit.minutes
    val minutes = value.toLongOrNull()?.takeIf { it in 1..max }?.times(unit.minutes)
    val error = when {
        value.isEmpty() -> null
        minutes == null -> stringResource(R.string.reminder_amount_range, max)
        minutes in existing -> stringResource(R.string.reminder_already_exists)
        else -> null
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_add_custom_reminder)) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).selectableGroup()) {
                OutlinedTextField(
                    value = value,
                    onValueChange = { if (it.length <= MAX_REMINDER_MINUTES.toString().length && it.all(Char::isDigit)) value = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.reminder_amount)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { message -> { Text(message) } },
                )
                ReminderUnit.entries.forEach { option ->
                    val selected = option == unit
                    SettingRow(
                        title = stringResource(option.label),
                        modifier = Modifier.selectable(selected, role = Role.RadioButton) { unit = option },
                        trailing = { RadioButton(selected, onClick = null) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = minutes != null && error == null, onClick = { minutes?.let(onAdd) }) {
                Text(stringResource(R.string.reminder_add_action))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.add_task_cancel)) } },
    )
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
}

@Composable
private fun SettingsHeading(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp).semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
    )
}

@Preview(name = "Default reminders — narrow, large text", widthDp = 320, fontScale = 1.5f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DefaultRemindersPreview() {
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface {
            DefaultRemindersSection(
                selected = listOf(1_440L, 30L),
                custom = listOf(30L),
                onCheckedChange = { _, _ -> },
                onAdd = {},
            )
        }
    }
}
