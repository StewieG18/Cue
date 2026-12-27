package com.jhouanese.cue.domain.util

import com.jhouanese.cue.data.local.Category
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

enum class QuickPickOption {
    TODAY,
    TONIGHT,
    TOMORROW,
    THIS_FRIDAY,
    NEXT_WEEK,
    NEXT_MEETING_DAY,
}

fun resolveQuickPick(option: QuickPickOption, category: Category, now: ZonedDateTime): Long {
    val today = now.toLocalDate()
    val defaultTime = LocalTime.of(category.defaultHour, category.defaultMinute)
    val zone = now.zone

    val deadline = when (option) {
        QuickPickOption.TODAY -> {
            val defaultDeadline = today.atTime(defaultTime).atZone(zone)
            if (defaultDeadline.isBefore(now)) now.plusHours(1) else defaultDeadline
        }
        QuickPickOption.TONIGHT -> today.atTime(20, 0).atZone(zone)
        QuickPickOption.TOMORROW -> today.plusDays(1).atTime(defaultTime).atZone(zone)
        QuickPickOption.THIS_FRIDAY -> today.with(TemporalAdjusters.next(DayOfWeek.FRIDAY))
            .atTime(defaultTime).atZone(zone)
        QuickPickOption.NEXT_WEEK -> today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
            .atTime(defaultTime).atZone(zone)
        QuickPickOption.NEXT_MEETING_DAY -> {
            val weekday = DayOfWeek.of(requireNotNull(category.meetingDayOfWeek))
            today.with(TemporalAdjusters.next(weekday)).atTime(defaultTime).atZone(zone)
        }
    }

    return deadline.toInstant().toEpochMilli()
}
