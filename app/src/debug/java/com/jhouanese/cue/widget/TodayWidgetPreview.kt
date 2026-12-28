package com.jhouanese.cue.widget

import androidx.compose.runtime.Composable
import androidx.glance.preview.ExperimentalGlancePreviewApi
import androidx.glance.preview.Preview
import com.jhouanese.cue.data.local.TodayCounts
import com.jhouanese.cue.data.local.TodayTask
import com.jhouanese.cue.data.local.TodayTasks
import com.jhouanese.cue.data.local.TodayWindow
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalGlancePreviewApi::class)
@Preview(widthDp = 130, heightDp = 140)
@Preview(widthDp = 290, heightDp = 150)
@Preview(widthDp = 290, heightDp = 350)
@Composable
fun TodayWidgetPreview() {
    val window = TodayWindow(Instant.parse("2026-12-11T10:00:00Z").toEpochMilli(), ZoneOffset.UTC)
    val names = listOf("Review notes", "Submit lab report", "Plan group project with the study team",
        "Return books", "Buy milk", "Call Sam", "Pack for tomorrow")
    val rows = names.mapIndexed { index, title ->
        TodayTask(index + 1L, title, window.now + (index - 1) * 3_600_000L + 1_800_000L,
            if (index % 2 == 0) "#E18831" else "#558BC7")
    }
    TodayWidgetContent(TodayTasks(window, TodayCounts(1, 9, 9), rows.take(1), rows.drop(1)))
}
