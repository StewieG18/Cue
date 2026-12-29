package com.jhouanese.cue.data.local

data class OpenWidgetTask(
    val id: Long,
    val title: String,
    val deadlineMillis: Long?,
    val colorHex: String,
)

data class OpenWidgetSummary(val total: Int, val nextDeadline: Long?) {
    val lastPage: Int get() = (total - 1).coerceAtLeast(0) / AllTasksPage.PAGE_SIZE
}

data class AllTasksPage(
    val window: TodayWindow,
    val summary: OpenWidgetSummary,
    val page: Int,
    val rows: List<OpenWidgetTask>,
) {
    // Both widgets share one alarm, even if the next deadline is on a different page.
    val refreshAt = window.refreshAt(summary.nextDeadline)

    enum class Section { OVERDUE, TODAY, TOMORROW, UPCOMING, NO_DEADLINE }

    fun section(task: OpenWidgetTask): Section {
        val deadline = task.deadlineMillis ?: return Section.NO_DEADLINE
        return when {
            deadline < window.now -> Section.OVERDUE
            deadline < window.end -> Section.TODAY
            deadline < window.tomorrowEnd -> Section.TOMORROW
            else -> Section.UPCOMING
        }
    }

    companion object {
        // Glance serializes every row in a RemoteViews update, including off-screen rows.
        const val PAGE_SIZE = 24
    }
}
