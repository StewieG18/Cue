package com.jhouanese.cue.ui.screens

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhouanese.cue.data.local.TaskListItem
import com.jhouanese.cue.data.repository.TaskRepository
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

internal data class CalendarUiState(
    val selected: LocalDate,
    val today: LocalDate,
    val zone: ZoneId,
    val dates: Map<LocalDate, List<TaskListItem>>,
)

@OptIn(ExperimentalCoroutinesApi::class)
internal class CalendarViewModel(
    repository: TaskRepository,
    private val savedState: SavedStateHandle,
    timeChanges: Flow<Unit>,
) : ViewModel() {
    private val selectedDay = savedState.getStateFlow<Long?>(SELECTED_DAY, null)
    private val clock = timeChanges.map {
        val now = ZonedDateTime.now()
        now.toLocalDate() to now.zone
    }.distinctUntilChanged()

    val state = clock.flatMapLatest { (today, zone) ->
        val selected = selectedDay.map { it?.let(LocalDate::ofEpochDay) ?: today }
        val months = selected.map { YearMonth.from(it) }.distinctUntilChanged()
        months.flatMapLatest { month ->
            val dates = repository.observeMonth(month, zone).map { items ->
                items.groupBy { Instant.ofEpochMilli(checkNotNull(it.deadlineMillis)).atZone(zone).toLocalDate() }
            }
            combine(dates, selected.filter { YearMonth.from(it) == month }) { byDate, day ->
                CalendarUiState(day, today, zone, byDate)
            }
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun selectDay(date: LocalDate) {
        savedState[SELECTED_DAY] = date.toEpochDay()
    }

    private companion object {
        const val SELECTED_DAY = "selected_calendar_day"
    }
}
