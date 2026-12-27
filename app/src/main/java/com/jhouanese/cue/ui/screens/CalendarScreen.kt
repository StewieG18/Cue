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
import com.jhouanese.cue.ui.components.rememberDeadlineFormatter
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
            val formatter = rememberDeadlineFormatter(state.today, state.zone)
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
                items(tasks, key = { it.id }, contentType = { "task" }) { item ->
                    Box(Modifier.padding(horizontal = 8.dp)) {
                        TaskSummaryRow(item, formatter, onOpen = { onOpenTask(item.id) })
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
                                    val date = remember(month, number) { month.atDay(number) }
                                    CalendarDay(
                                        modifier = Modifier.weight(1f),
                                        number = remember(dayFormat, number) { dayFormat.format(number) },
                                        date = date,
                                        taskCount = state.dates[date]?.size ?: 0,
                                        fullDate = fullDate,
                                        selected = date == state.selected,
                                        today = date == state.today,
                                        onClick = remember(date, onSelect) { { onSelect(date) } },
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
