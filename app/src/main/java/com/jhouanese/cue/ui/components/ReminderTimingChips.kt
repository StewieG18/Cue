package com.jhouanese.cue.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import com.jhouanese.cue.R
import com.jhouanese.cue.domain.util.ReminderTiming
import com.jhouanese.cue.domain.util.reminderTriggerMillis

@get:StringRes
internal val ReminderTiming.labelResource: Int
    get() = when (this) {
        ReminderTiming.DAY_BEFORE -> R.string.add_task_reminder_day
        ReminderTiming.THREE_HOURS_BEFORE -> R.string.add_task_reminder_hours
        ReminderTiming.AT_DEADLINE -> R.string.add_task_reminder_at
    }

@Composable
internal fun reminderTimingLabel(minutes: Long): String {
    val preset = ReminderTiming.entries.firstOrNull { it.minutesBefore == minutes }
    if (preset != null) return stringResource(preset.labelResource)
    val (resource, value) = when {
        minutes % 1_440 == 0L -> R.plurals.reminder_days_before to (minutes / 1_440).toInt()
        minutes % 60 == 0L -> R.plurals.reminder_hours_before to (minutes / 60).toInt()
        else -> R.plurals.reminder_minutes_before to minutes.toInt()
    }
    return pluralStringResource(resource, value, value)
}

@Composable
internal fun ReminderTimingChips(
    deadlineMillis: Long,
    nowMillis: Long,
    options: List<Long>,
    choices: List<Long>,
    enabled: Boolean,
    onChoicesChanged: (List<Long>) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (timing in options) {
            val available = timing.reminderTriggerMillis(deadlineMillis) > nowMillis
            FilterChip(
                selected = available && timing in choices,
                enabled = enabled && available,
                onClick = {
                    onChoicesChanged(if (timing in choices) choices - timing else choices + timing)
                },
                label = { Text(reminderTimingLabel(timing)) },
            )
        }
    }
}
