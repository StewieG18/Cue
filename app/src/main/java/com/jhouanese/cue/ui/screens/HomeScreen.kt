package com.jhouanese.cue.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.TaskListItem
import com.jhouanese.cue.ui.components.CategoryGlyph
import com.jhouanese.cue.ui.components.CompletionCelebration
import com.jhouanese.cue.ui.components.DatabaseCheckButton
import com.jhouanese.cue.ui.components.TaskRow
import com.jhouanese.cue.ui.components.rememberDeadlineFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    addTaskViewModel: AddTaskViewModel,
    onReminderAccess: () -> Unit,
    onManageCategories: () -> Unit,
    onOpenCalendar: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onOpenTask: (Long) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    var addSheetOpen by rememberSaveable { mutableStateOf(false) }
    val addTaskLabel = stringResource(R.string.home_add_task)

    val currentNotice by viewModel.notice.collectAsStateWithLifecycle()
    currentNotice?.let { notice ->
        val message = stringResource(when (notice.kind) {
            HomeNoticeKind.COMPLETED -> R.string.home_task_completed
            HomeNoticeKind.DELETED -> R.string.home_task_deleted
            HomeNoticeKind.SAVE_FAILED -> R.string.home_save_failed
        })
        val undoLabel = if (notice.canUndo) stringResource(R.string.home_undo) else null
        LaunchedEffect(notice) {
            val result = snackbarHost.showSnackbar(
                message = message,
                actionLabel = undoLabel,
                withDismissAction = notice.canUndo,
                duration = if (notice.canUndo) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            viewModel.finishNotice(notice, result == SnackbarResult.ActionPerformed)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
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
                    TextButton(onClick = onReminderAccess) {
                        Text(stringResource(R.string.reminder_access_title))
                    }
                    HomeMoreMenu(onManageCategories, onSettings)
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { addSheetOpen = true }) {
                Text(
                    text = "+",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = addTaskLabel },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            val formatter = rememberDeadlineFormatter(state.localDate, state.zoneId)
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
                    taskSection(R.string.home_overdue, state.overdue, formatter, viewModel, onOpenTask, isOverdue = true)
                    taskSection(R.string.home_today, state.today, formatter, viewModel, onOpenTask)
                    taskSection(R.string.home_upcoming, state.upcoming, formatter, viewModel, onOpenTask)
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(padding), contentAlignment = Alignment.TopCenter) {
            CompletionCelebration(viewModel.completions)
        }
    }

    if (addSheetOpen) {
        AddTaskSheet(
            viewModel = addTaskViewModel,
            categories = state.categories,
            onDismiss = { addSheetOpen = false },
            onManageCategories = onManageCategories,
        )
    }
}

@Composable
private fun HomeMoreMenu(onManageCategories: () -> Unit, onSettings: () -> Unit) {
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
            DropdownMenuItem(
                text = { Text(stringResource(R.string.settings_title)) },
                onClick = {
                    expanded = false
                    onSettings()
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

private fun LazyListScope.taskSection(
    title: Int,
    tasks: List<TaskListItem>,
    formatter: (Long?) -> String,
    viewModel: HomeViewModel,
    onOpenTask: (Long) -> Unit,
    isOverdue: Boolean = false,
) {
    if (tasks.isEmpty()) return
    item(key = "section-$title", contentType = "heading") {
        Text(
            text = stringResource(title),
            modifier = Modifier.padding(top = 8.dp).semantics { heading() },
            color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleLarge,
        )
    }
    items(tasks, key = { it.id }, contentType = { "task" }) { item ->
        TaskRow(
            item = item,
            formatter = formatter,
            isOverdue = isOverdue,
            onOpen = { onOpenTask(item.id) },
            onComplete = { viewModel.completeTask(item.id) },
            onDelete = { viewModel.deleteTask(item.id) },
        )
    }
}
