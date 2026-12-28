package com.jhouanese.cue.widget

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProviders
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.jhouanese.cue.CueApplication
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.TodayTask
import com.jhouanese.cue.data.local.TodayTasks
import com.jhouanese.cue.data.local.TodayWindow
import com.jhouanese.cue.notifications.ReminderIntents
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
            // Recolor active widgets without querying Room or changing the next alarm.
            val palettes = WidgetUpdater.themeChanges.map {
                cueWidgetColors(app, app.settings.state.value.theme)
            }.flowOn(Dispatchers.Default).stateIn(this)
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
    GlanceTheme(colors = colors) {
        Column(
            GlanceModifier.fillMaxSize().appWidgetBackground().background(colors.background)
                .cornerRadius(22.dp).padding(horizontal = if (compact) 6.dp else 10.dp, vertical = 5.dp),
        ) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val title = context.getString(R.string.home_today)
                val date = tasks?.window?.date?.format(DateTimeFormatter.ofPattern("EEE, MMM d"))
                Text(
                    if (compact || date == null) title else "$title  ·  $date",
                    modifier = GlanceModifier.defaultWeight().clickable(home).padding(4.dp),
                    style = TextStyle(colors.onSurface, (if (compact) 15 else 16).sp, FontWeight.Bold),
                    maxLines = 1,
                )
                Image(
                    ImageProvider(R.drawable.ic_add), context.getString(R.string.home_add_task),
                    modifier = GlanceModifier.size(32.dp).cornerRadius(16.dp)
                        .background(colors.primaryContainer)
                        .clickable(actionStartActivity(WidgetIntents.home(context, add = true)))
                        .padding(5.dp),
                    colorFilter = ColorFilter.tint(colors.onPrimaryContainer),
                )
            }
            // Keep the header reachable while the body can scroll on short hosts or large fonts.
            LazyColumn(GlanceModifier.fillMaxWidth().defaultWeight()) {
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
    }
}

@Composable
private fun GroupLabel(label: Int, color: ColorProvider) {
    Text(LocalContext.current.getString(label),
        GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp),
        style = TextStyle(color, 12.sp, FontWeight.Bold))
}

@Composable
private fun TaskRow(task: TodayTask, window: TodayWindow, compact: Boolean = false) {
    val context = LocalContext.current
    val colors = GlanceTheme.colors
    val late = task.deadlineMillis < window.now
    val time = if (late) context.getString(R.string.home_overdue) else
        Instant.ofEpochMilli(task.deadlineMillis).atZone(window.zone).format(DateTimeFormatter.ofPattern("h:mm a"))
    val timeStyle = TextStyle(if (late) colors.error else colors.onSurfaceVariant, 12.sp)
    val titleStyle = TextStyle(colors.onSurface, (if (compact) 12 else 14).sp, FontWeight.Medium)
    val dot = runCatching { ColorProvider(Color(task.colorHex.toColorInt())) }.getOrDefault(colors.primary)
    val open = actionStartActivity(ReminderIntents.openTask(context, task.id))
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Image(
            ImageProvider(R.drawable.ic_widget_circle),
            context.getString(R.string.home_complete_named_task, task.title),
            modifier = GlanceModifier.size(if (compact) 30.dp else 36.dp)
                .clickable(actionRunCallback<CompleteTaskAction>(actionParametersOf(CompleteTaskAction.TaskId to task.id)))
                .padding(if (compact) 6.dp else 8.dp),
            colorFilter = ColorFilter.tint(colors.primary),
        )
        if (compact) {
            Column(GlanceModifier.defaultWeight().clickable(open).padding(vertical = 2.dp)) {
                Text(task.title, style = titleStyle, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("● ", style = TextStyle(dot, 10.sp))
                    Text(time, style = timeStyle)
                }
            }
        } else {
            Row(GlanceModifier.defaultWeight().clickable(open).padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(task.title, GlanceModifier.defaultWeight(), style = titleStyle, maxLines = 1)
                Text("●", GlanceModifier.padding(horizontal = 5.dp), style = TextStyle(dot, 10.sp))
                Text(time, style = timeStyle, maxLines = 1)
            }
        }
    }
}
