package com.jhouanese.cue.domain.util

import com.jhouanese.cue.data.local.Reminder
import java.util.concurrent.TimeUnit

enum class ReminderTiming(val minutesBefore: Long) {
    DAY_BEFORE(1_440),
    THREE_HOURS_BEFORE(180),
    AT_DEADLINE(0),
}

internal val presetReminderMinutes = ReminderTiming.entries.map { it.minutesBefore }
internal const val MAX_REMINDER_MINUTES = Int.MAX_VALUE.toLong()

internal fun Long.reminderTriggerMillis(deadlineMillis: Long): Long =
    deadlineMillis - TimeUnit.MINUTES.toMillis(this)

internal fun selectedReminderTimings(
    deadlineMillis: Long,
    reminders: List<Reminder>,
): List<Long> {
    return reminders.filterNot { it.isSnooze }
        .map { TimeUnit.MILLISECONDS.toMinutes(deadlineMillis - it.triggerMillis) }
        .distinct()
        .sortedDescending()
}
