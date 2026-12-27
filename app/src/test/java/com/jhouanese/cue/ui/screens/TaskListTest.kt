package com.jhouanese.cue.ui.screens

import com.jhouanese.cue.data.local.Category
import com.jhouanese.cue.data.local.Priority
import com.jhouanese.cue.data.local.TaskListItem
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskListTest {
    private val category = Category(1, "School", "#3949AB", "school", null, 23, 59)
    private val now = ZonedDateTime.parse("2026-12-11T15:21:00+08:00[Asia/Manila]")
    private val millis = now.toInstant().toEpochMilli()
    private val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli()

    private fun item(id: Long, due: Long?, title: String = "Assignment") =
        TaskListItem(id, title, due, Priority.MEDIUM, false, category.id, category)

    @Test
    fun equalDeadlinesMoveTogetherAndKeepTheirOrder() {
        val items = HomeItems(
            listOf(
                item(1, millis - 1), item(3, millis), item(2, millis),
                item(4, midnight - 1), item(5, midnight), item(6, null),
            ),
            listOf(category), category.id,
        )
        val atDeadline = items.sections(now)
        assertEquals(listOf(1L), atDeadline.overdue.map { it.id })
        assertEquals(listOf(3L, 2L, 4L), atDeadline.today.map { it.id })
        assertEquals(listOf(5L, 6L), atDeadline.upcoming.map { it.id })
        assertEquals(millis + 1, atDeadline.nextUpdateMillis)
        val after = items.sections(now.plusNanos(1_000_000))
        assertEquals(listOf(1L, 3L, 2L), after.overdue.map { it.id })
        assertEquals(midnight, after.nextUpdateMillis)
        val tomorrow = items.sections(now.toLocalDate().plusDays(1).atStartOfDay(now.zone))
        assertEquals(listOf(5L), tomorrow.today.map { it.id })
        assertEquals(listOf(6L), tomorrow.upcoming.map { it.id })
    }

    @Test
    fun noTimedTasksWaitUntilMidnight() {
        val empty = HomeItems(emptyList(), listOf(category), null).sections(now)
        assertTrue(empty.isEmpty)
        assertEquals(midnight, empty.nextUpdateMillis)
        val undated = HomeItems(listOf(item(1, null)), listOf(category), null).sections(now)
        assertEquals(1, undated.upcoming.size)
        assertEquals(midnight, undated.nextUpdateMillis)
    }

    @Test
    fun sectionBoundariesUseLocalMidnightOnShortDays() {
        val spring = ZonedDateTime.parse("2026-03-08T00:00:00-05:00[America/New_York]")
        val end = spring.plusHours(23).toInstant().toEpochMilli()
        val state = HomeItems(listOf(item(1, end)), listOf(category), null).sections(spring)
        assertEquals(end, state.nextUpdateMillis)
        assertTrue(state.today.isEmpty())
        assertEquals(1, state.upcoming.size)
    }

    @Test
    fun splittingLargeSortedListDoesNotVisitEveryItem() {
        var reads = 0
        val source = object : AbstractList<TaskListItem>() {
            override val size = 100_000
            override fun get(index: Int): TaskListItem {
                reads++
                return item(index.toLong(), millis + (index - 50_000) * 60_000L)
            }
        }
        val state = HomeItems(source, listOf(category), null).sections(now)
        assertEquals(50_000, state.overdue.size)
        assertTrue("Inspected $reads rows", reads < 40)
    }

    @Test
    fun readerOnlyTicksAtTheDeadlineAndEditorTracksRelativeReminderTimes() {
        assertNull(nextFormUpdate(millis, null, editing = false))
        assertNull(nextFormUpdate(millis, millis - 1, editing = false))
        assertEquals(millis + 1, nextFormUpdate(millis, millis, editing = false))
        val deadline = millis + 3_600_432L
        assertEquals(millis + 433, nextFormUpdate(millis, deadline, editing = true))
        assertEquals(millis + 60_001, nextFormUpdate(millis + 433, deadline, editing = true))
    }

    @Test
    fun searchPreservesUnicodeCompletedItemsAndLiteralCharacters() {
        val done = item(1, null, "École 100%").copy(isDone = true)
        val open = item(2, millis, "École project")
        val items = listOf(open, done)
        assertEquals(items, items.matchingTitles("  école "))
        assertEquals(listOf(done), items.matchingTitles("%"))
        assertTrue(items.matchingTitles("  ").isEmpty())
    }
}
