package com.jhouanese.cue.widget

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.color.ColorProviders
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.jhouanese.cue.CueApplication
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.TodayTask
import com.jhouanese.cue.data.local.TodayTasks
import com.jhouanese.cue.data.local.TodayWindow
import com.jhouanese.cue.data.preferences.CueThemeMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private val small = DpSize(110.dp, 110.dp)
private val medium = DpSize(230.dp, 110.dp)
private val large = DpSize(230.dp, 260.dp)

class TodayWidget : GlanceAppWidget(errorUiLayout = R.layout.today_widget_error) {
    override val sizeMode = SizeMode.Responsive(setOf(small, medium, large))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as CueApplication
        coroutineScope {
            // Suspend for the first read, then share one stream across the responsive layouts.
            val snapshots = WidgetUpdater.changes.map {
                val tasks = try {
                    app.taskRepository.todayTasks()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Log.w("CueWidget", "Could not read today's tasks", error)
                    null
                }
                val next = tasks?.refreshAt ?: TodayWindow(System.currentTimeMillis(), ZoneId.systemDefault()).end
                WidgetUpdater.schedule(app, next)
                tasks
            }.flowOn(Dispatchers.IO).stateIn(this)
            val palettes = widgetPalettes(app)
            provideContent {
                val tasks by snapshots.collectAsState()
                val colors by palettes.collectAsState()
                TodayWidgetContent(tasks, colors)
            }
        }
    }
}

@Composable
internal fun TodayWidgetContent(
    tasks: TodayTasks?,
    colors: ColorProviders = cueWidgetColors(LocalContext.current, CueThemeMode.SYSTEM),
) {
    val size = LocalSize.current
    val compact = size.width < medium.width
    val grouped = !compact && size.height >= large.height
    val context = LocalContext.current
    val home = actionStartActivity(WidgetIntents.home(context))
    val title = context.getString(R.string.home_today)
    val date = tasks?.window?.date?.format(DateTimeFormatter.ofPattern("EEE, MMM d"))
    TaskWidgetFrame(if (compact || date == null) title else "$title  ·  $date", colors, compact) {
        when {
            tasks == null || tasks.counts.total == 0 -> item {
                val message = if (tasks == null) R.string.today_widget_error else R.string.today_widget_empty
                Text(
                    context.getString(message),
                    GlanceModifier.fillMaxWidth().clickable(home).padding(4.dp),
                    style = TextStyle(colors.onSurfaceVariant, 13.sp),
                )
            }
            compact -> {
                item {
                    Column(GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        val due = tasks.counts.dueToday
                        val late = tasks.counts.overdue
                        Text(context.resources.getQuantityString(R.plurals.today_widget_due, due, due),
                            style = TextStyle(colors.onSurface, 12.sp, FontWeight.Medium))
                        Text(context.resources.getQuantityString(R.plurals.today_widget_late, late, late),
                            style = TextStyle(colors.error, 12.sp, FontWeight.Medium))
                    }
                }
                tasks.next?.let { task ->
                    item(task.id) { TaskRow(task, tasks.window, compact = true) }
                }
            }
            else -> {
                val limit = if (grouped) TodayTasks.MAX_ROWS else 3
                val overdue = tasks.overdue.take(limit)
                val today = tasks.upcoming.take(limit - overdue.size)
                if (grouped && overdue.isNotEmpty()) {
                    item { GroupLabel(R.string.home_overdue, colors.error) }
                }
                overdue.forEach { task -> item(task.id) { TaskRow(task, tasks.window) } }
                if (grouped && today.isNotEmpty()) {
                    item { GroupLabel(R.string.home_today, colors.primary) }
                }
                today.forEach { task -> item(task.id) { TaskRow(task, tasks.window) } }
                if (grouped && tasks.counts.total > limit) {
                    item {
                        val more = tasks.counts.total - limit
                        Text(context.resources.getQuantityString(R.plurals.today_widget_more, more, more),
                            GlanceModifier.fillMaxWidth().clickable(home).padding(5.dp),
                            style = TextStyle(colors.primary, 13.sp, FontWeight.Medium))
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskRow(task: TodayTask, window: TodayWindow, compact: Boolean = false) {
    val late = task.deadlineMillis < window.now
    val time = if (late) LocalContext.current.getString(R.string.home_overdue) else
        Instant.ofEpochMilli(task.deadlineMillis).atZone(window.zone).format(DateTimeFormatter.ofPattern("h:mm a"))
    WidgetTaskRow(task.id, task.title, task.colorHex, time, late, compact)
}
