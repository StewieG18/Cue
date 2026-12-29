package com.jhouanese.cue.widget

import com.jhouanese.cue.data.local.AllTasksPage
import com.jhouanese.cue.data.local.AllTasksPage.Section
import com.jhouanese.cue.data.local.OpenWidgetSummary
import com.jhouanese.cue.data.local.OpenWidgetTask
import com.jhouanese.cue.data.local.TodayWindow
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class AllTasksPageTest {
    private val now = Instant.parse("2026-03-07T19:30:00Z").toEpochMilli()
    private val window = TodayWindow(now, ZoneId.of("America/New_York"))

    @Test fun sectionsUseLocalTimeIncludingTheShortDayAfterSpringForward() {
        val page = AllTasksPage(window, OpenWidgetSummary(0, null), 0, emptyList())
        fun section(at: Long?) = page.section(OpenWidgetTask(1, "Test", at, "#123456"))
        assertEquals(Section.OVERDUE, section(now - 1))
        assertEquals(Section.TODAY, section(now))
        assertEquals(Section.TODAY, section(window.end - 1))
        assertEquals(Section.TOMORROW, section(window.end))
        val monday = Instant.parse("2026-03-09T04:00:00Z").toEpochMilli()
        assertEquals(Section.TOMORROW, section(monday - 1))
        assertEquals(Section.UPCOMING, section(monday))
        assertEquals(Section.NO_DEADLINE, section(null))
    }

    @Test fun pagingIncludesEveryPartialPageWithoutAnExtraEmptyPage() {
        val size = AllTasksPage.PAGE_SIZE
        fun lastPage(count: Int) = OpenWidgetSummary(count, null).lastPage
        assertEquals(0, lastPage(0))
        assertEquals(0, lastPage(size))
        assertEquals(1, lastPage(size + 1))
        assertEquals(1, lastPage(2 * size))
        assertEquals(2, lastPage(2 * size + 1))
    }

    @Test fun nextDeadlineOnAnotherPageStillSchedulesTheSharedRefresh() {
        val undated = OpenWidgetTask(35, "No deadline", null, "#123456")
        fun refresh(next: Long?) = AllTasksPage(window, OpenWidgetSummary(35, next), 1, listOf(undated)).refreshAt
        assertEquals(now + 1, refresh(now))
        assertEquals(window.end, refresh(window.end))
        assertEquals(window.end, refresh(null))
    }
}
