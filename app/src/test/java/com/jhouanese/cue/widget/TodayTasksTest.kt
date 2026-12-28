package com.jhouanese.cue.widget

import com.jhouanese.cue.data.local.TodayCounts
import com.jhouanese.cue.data.local.TodayTask
import com.jhouanese.cue.data.local.TodayTasks
import com.jhouanese.cue.data.local.TodayWindow
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TodayTasksTest {
    private val now = Instant.parse("2026-03-08T12:00:00Z").toEpochMilli()
    private val window = TodayWindow(now, ZoneOffset.UTC)

    @Test fun usesLocalMidnightsAcrossClockChanges() {
        val zone = ZoneId.of("America/New_York")
        val spring = TodayWindow(now, zone)
        val fall = TodayWindow(Instant.parse("2026-11-01T12:00:00Z").toEpochMilli(), zone)
        assertEquals(23 * 3_600_000L, spring.end - spring.start)
        assertEquals(25 * 3_600_000L, fall.end - fall.start)
        assertEquals(Instant.parse("2026-03-09T04:00:00Z").toEpochMilli(), spring.end)
    }

    @Test fun emptyRollsAtMidnight() {
        val empty = TodayTasks(window, TodayCounts(0, 0, 0), emptyList(), emptyList())
        assertNull(empty.next)
        assertEquals(window.end, empty.refreshAt)
    }

    @Test fun upcomingStillVisibleWithFullOverdueList() {
        val overdue = (1L..7L).map { TodayTask(it, "Late", now - 10 + it, "#555555") }
        val upcoming = TodayTask(8, "Next", now + 100, "#008800")
        val tasks = TodayTasks(window, TodayCounts(7, 8, 8), overdue, listOf(upcoming))
        assertEquals(upcoming, tasks.next)
        assertEquals(now + 101, tasks.refreshAt)
        val onlyOverdue = tasks.copy(counts = TodayCounts(7, 7, 7), upcoming = emptyList())
        assertEquals(overdue.first(), onlyOverdue.next)
        assertEquals(window.end, onlyOverdue.refreshAt)
    }
}
