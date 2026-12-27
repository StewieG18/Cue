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
