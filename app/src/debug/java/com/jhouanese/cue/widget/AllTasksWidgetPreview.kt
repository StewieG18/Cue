package com.jhouanese.cue.widget

import androidx.compose.runtime.Composable
import androidx.glance.preview.ExperimentalGlancePreviewApi
import androidx.glance.preview.Preview
import com.jhouanese.cue.data.local.AllTasksPage
import com.jhouanese.cue.data.local.OpenWidgetSummary
import com.jhouanese.cue.data.local.OpenWidgetTask
import com.jhouanese.cue.data.local.TodayWindow
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalGlancePreviewApi::class)
@Preview(widthDp = 130, heightDp = 200)
@Preview(widthDp = 290, heightDp = 360)
@Composable
fun AllTasksWidgetPreview() {
    val now = Instant.parse("2026-12-11T10:00:00Z").toEpochMilli()
    val window = TodayWindow(now, ZoneOffset.UTC)
    val rows = listOf(
        OpenWidgetTask(1, "Return library books", now - 900_000, "#E18831"),
        OpenWidgetTask(2, "Submit lab report", now + 3_600_000, "#558BC7"),
        OpenWidgetTask(3, "Plan group project with the study team", window.end + 36_000_000, "#558BC7"),
        OpenWidgetTask(4, "Call Sam", window.tomorrowEnd + 36_000_000, "#E18831"),
        OpenWidgetTask(5, "Organize photos", null, "#E18831"),
    )
    AllTasksWidgetContent(AllTasksPage(window, OpenWidgetSummary(rows.size, rows[1].deadlineMillis), 0, rows))
}
