package com.jhouanese.cue.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.Category
import com.jhouanese.cue.data.local.Priority
import com.jhouanese.cue.data.local.TaskListItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date
import java.util.TimeZone
import kotlinx.coroutines.launch

@Composable
fun TaskRow(
    item: TaskListItem,
    formatter: (Long?) -> String,
    isOverdue: Boolean,
    onOpen: () -> Unit,
    onComplete: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val completeLabel = stringResource(R.string.home_complete_named_task, item.title)
    val deleteLabel = stringResource(R.string.home_delete_named_task, item.title)
    val swipeScope = rememberCoroutineScope()
    val swipeState = remember {
        SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled) { distance -> distance * 0.5f }
    }

    SwipeToDismissBox(
        state = swipeState,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .semantics {
                customActions = listOf(CustomAccessibilityAction(deleteLabel) {
                    onDelete()
                    true
                })
            },
        backgroundContent = {
            val direction by remember(swipeState) { derivedStateOf { swipeState.dismissDirection } }
            if (direction != SwipeToDismissBoxValue.Settled) {
                val isDelete = direction == SwipeToDismissBoxValue.EndToStart
                Box(
                    modifier = Modifier.fillMaxSize()
                        .background(if (isDelete) colors.errorContainer else colors.secondaryContainer)
                        .padding(horizontal = 20.dp),
                    contentAlignment = if (isDelete) Alignment.CenterEnd else Alignment.CenterStart,
                ) {
                    Text(
                        text = stringResource(if (isDelete) R.string.home_delete else R.string.home_complete),
                        color = if (isDelete) colors.onErrorContainer else colors.onSecondaryContainer,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        },
        onDismiss = { direction ->
            when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> onComplete()
                SwipeToDismissBoxValue.EndToStart -> onDelete()
                SwipeToDismissBoxValue.Settled -> Unit
            }
            swipeScope.launch { swipeState.snapTo(SwipeToDismissBoxValue.Settled) }
        },
    ) {
        Surface(
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth(),
            color = colors.surfaceContainerLow,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp, end = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Checkbox(
                    checked = item.isDone,
                    onCheckedChange = { onComplete() },
                    modifier = Modifier.semantics { contentDescription = completeLabel },
                )
                Column(
                    modifier = Modifier.weight(1f).padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = remember(formatter, item.deadlineMillis) { formatter(item.deadlineMillis) },
                        color = if (isOverdue) colors.error else colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        CategoryChip(item.category)
                        val priorityLabel = when (item.priority) {
                            Priority.LOW -> R.string.home_priority_low
                            Priority.MEDIUM -> R.string.home_priority_medium
                            Priority.HIGH -> R.string.home_priority_high
                        }
                        Text(
                            text = stringResource(priorityLabel),
                            color = if (item.priority == Priority.HIGH) colors.error else colors.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TaskSummaryRow(
    item: TaskListItem,
    formatter: (Long?) -> String,
    onOpen: () -> Unit,
) {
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
            Text(item.title, style = MaterialTheme.typography.titleMedium)
            Text(
                remember(formatter, item.deadlineMillis) { formatter(item.deadlineMillis) },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryChip(item.category)
                if (item.isDone) {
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

@Composable
internal fun CategoryChip(category: Category) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.background(colors.surfaceContainerHighest, CircleShape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CategoryGlyph(category, Modifier.size(14.dp))
        Text(category.name, color = colors.onSurface, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun rememberDeadlineFormatter(localDate: LocalDate, zoneId: ZoneId): (Long?) -> String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val resources = LocalResources.current
    val use24Hour = DateFormat.is24HourFormat(context)
    return remember(context, configuration, localDate, zoneId, use24Hour) {
        val locale = configuration.locales[0]
        val dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        val timeFormat = DateFormat.getTimeFormat(context).apply { timeZone = TimeZone.getTimeZone(zoneId) }
        val tomorrow = localDate.plusDays(1)
        val todayLabel = resources.getString(R.string.home_today)
        val tomorrowLabel = resources.getString(R.string.home_tomorrow)
        val noDeadline = resources.getString(R.string.home_no_deadline)
        val dateLabels = android.util.LruCache<LocalDate, String>(32)
        val format: (Long?) -> String = { millis ->
            if (millis == null) noDeadline else {
                val date = when (val day = Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()) {
                    localDate -> todayLabel
                    tomorrow -> tomorrowLabel
                    else -> dateLabels.get(day) ?: day.format(dateFormat).also { dateLabels.put(day, it) }
                }
                resources.getString(R.string.home_deadline, date, timeFormat.format(Date(millis)))
            }
        }
        format
    }
}
