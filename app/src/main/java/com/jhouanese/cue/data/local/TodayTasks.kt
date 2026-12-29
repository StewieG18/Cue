package com.jhouanese.cue.data.local

import java.time.Instant
import java.time.ZoneId

data class TodayTask(
    val id: Long,
    val title: String,
    val deadlineMillis: Long,
    val colorHex: String,
)

data class TodayCounts(val overdue: Int, val dueToday: Int, val total: Int)

/** Calendar boundaries are local midnights. A day need not be 24 hours long. */
data class TodayWindow(val now: Long, val zone: ZoneId) {
    val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val tomorrowEnd = date.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()

    fun refreshAt(nextDeadline: Long?): Long =
        if (nextDeadline != null && nextDeadline < end) nextDeadline + 1 else end
}

data class TodayTasks(
    val window: TodayWindow,
    val counts: TodayCounts,
    val overdue: List<TodayTask>,
    val upcoming: List<TodayTask>,
) {
    val next = upcoming.firstOrNull() ?: overdue.firstOrNull()
    val refreshAt = window.refreshAt(upcoming.firstOrNull()?.deadlineMillis)

    companion object {
        const val MAX_ROWS = 7
    }
}
