package com.jhouanese.cue.domain.util

import com.jhouanese.cue.data.local.Category
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class QuickPickTest {
    private val manila = ZoneId.of("Asia/Manila")
    private val general = Category(name = "General", colorHex = "#546E7A", iconName = "label",
        defaultHour = 18, defaultMinute = 0)
    private val school = general.copy(name = "School", defaultHour = 23, defaultMinute = 59)
    private val meeting = general.copy(name = "Meeting", defaultHour = 9, defaultMinute = 0,
        meetingDayOfWeek = DayOfWeek.TUESDAY.value)

    @Test
    fun `today uses each category default time`() {
        val now = inManila("2026-12-09T08:00")
        assertDeadline(QuickPickOption.TODAY, general, now, "2026-12-09T18:00")
        assertDeadline(QuickPickOption.TODAY, school, now, "2026-12-09T23:59")
        assertDeadline(QuickPickOption.TODAY, meeting, now, "2026-12-09T09:00")
    }

    @Test
    fun `today keeps a default time that has exactly arrived`() {
        assertDeadline(QuickPickOption.TODAY, general, inManila("2026-12-09T18:00"),
            "2026-12-09T18:00")
    }

    @Test
    fun `today moves one hour ahead after the default has passed`() {
        assertDeadline(QuickPickOption.TODAY, general, inManila("2026-12-09T18:12:35"),
            "2026-12-09T19:12:35")
        assertDeadline(QuickPickOption.TODAY, general, inManila("2026-12-09T23:50"),
            "2026-12-10T00:50")
    }

    @Test
    fun `tonight resolves to 8 PM on the same date even after the cutoff`() {
        assertDeadline(QuickPickOption.TONIGHT, school, inManila("2026-12-09T17:00"),
            "2026-12-09T20:00")
        assertDeadline(QuickPickOption.TONIGHT, school, inManila("2026-12-09T21:05"),
            "2026-12-09T20:00")
    }

    @Test
    fun `tomorrow uses the local calendar date and category time`() {
        assertDeadline(QuickPickOption.TOMORROW, school, inManila("2026-12-10T00:15"),
            "2026-12-11T23:59")
    }

    @Test
    fun `this Friday is the upcoming Friday and skips the current Friday`() {
        assertDeadline(QuickPickOption.THIS_FRIDAY, school, inManila("2026-12-10T14:00"),
            "2026-12-11T23:59")
        assertDeadline(QuickPickOption.THIS_FRIDAY, school, inManila("2026-12-11T08:00"),
            "2026-12-18T23:59")
    }

    @Test
    fun `next week starts on the next Monday`() {
        assertDeadline(QuickPickOption.NEXT_WEEK, general, inManila("2026-12-13T21:00"),
            "2026-12-14T18:00")
        assertDeadline(QuickPickOption.NEXT_WEEK, general, inManila("2026-12-14T07:00"),
            "2026-12-21T18:00")
    }

    @Test
    fun `next meeting uses the ISO weekday and skips the current meeting weekday`() {
        assertDeadline(QuickPickOption.NEXT_MEETING_DAY, meeting, inManila("2026-12-14T15:00"),
            "2026-12-15T09:00")
        assertDeadline(QuickPickOption.NEXT_MEETING_DAY, meeting, inManila("2026-12-15T08:00"),
            "2026-12-22T09:00")
    }

    @Test
    fun `next meeting requires a configured weekday`() {
        assertThrows(IllegalArgumentException::class.java) {
            resolveQuickPick(QuickPickOption.NEXT_MEETING_DAY, general, inManila("2026-12-09T08:00"))
        }
    }

    @Test
    fun `tomorrow follows the provided zone near UTC midnight`() {
        val moment = Instant.parse("2026-12-10T01:00:00Z")
        val losAngeles = ZoneId.of("America/Los_Angeles")
        assertDeadline(QuickPickOption.TOMORROW, general, moment.atZone(losAngeles),
            "2026-12-10T18:00")
        assertDeadline(QuickPickOption.TOMORROW, general, moment.atZone(manila),
            "2026-12-11T18:00")
    }

    @Test
    fun `daylight saving transition preserves local deadlines and the full fallback hour`() {
        val newYork = ZoneId.of("America/New_York")
        val beforeChange = LocalDateTime.parse("2026-03-07T19:00").atZone(newYork)
        assertDeadline(QuickPickOption.TOMORROW, meeting, beforeChange, "2026-03-08T09:00")

        val earlyCategory = general.copy(defaultHour = 0)
        val duringChange = LocalDateTime.parse("2026-03-08T01:30").atZone(newYork)
        assertDeadline(QuickPickOption.TODAY, earlyCategory, duringChange, "2026-03-08T03:30")
    }

    private fun inManila(value: String): ZonedDateTime = LocalDateTime.parse(value).atZone(manila)

    private fun assertDeadline(
        option: QuickPickOption,
        category: Category,
        now: ZonedDateTime,
        expected: String,
    ) {
        val expectedMillis = LocalDateTime.parse(expected).atZone(now.zone).toInstant().toEpochMilli()
        assertEquals(expectedMillis, resolveQuickPick(option, category, now))
    }
}
