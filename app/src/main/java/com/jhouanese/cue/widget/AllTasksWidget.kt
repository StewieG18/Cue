package com.jhouanese.cue.widget

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.color.ColorProviders
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.jhouanese.cue.CueApplication
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.AllTasksPage
import com.jhouanese.cue.data.local.AllTasksPage.Section
import com.jhouanese.cue.data.local.TodayWindow
import com.jhouanese.cue.data.preferences.CueThemeMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

private val pageKey = intPreferencesKey("all_tasks_page")
private val targetPage = ActionParameters.Key<Int>("target_page")
private val wide = DpSize(230.dp, 110.dp)

class AllTasksWidget : GlanceAppWidget(errorUiLayout = R.layout.today_widget_error) {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(110.dp, 110.dp), wide))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as CueApplication
        val requestedPage = MutableStateFlow(getAppWidgetState<Preferences>(context, id)[pageKey] ?: 0)
        coroutineScope {
            val snapshots = combine(WidgetUpdater.changes, requestedPage) { _, page ->
                val window = TodayWindow(System.currentTimeMillis(), ZoneId.systemDefault())
                val tasks = try {
                    val snapshot = app.taskRepository.allTasksPage(page, window)
                    // Forget a page that disappeared so adding a task won't jump back to it.
                    if (snapshot.page != page) {
                        updateAppWidgetState(context, id) { prefs ->
                            if (prefs[pageKey] == page) prefs[pageKey] = snapshot.page
                        }
                        requestedPage.compareAndSet(page, snapshot.page)
                    }
                    snapshot
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Log.w("CueWidget", "Could not read open tasks", error)
                    null
                }
                WidgetUpdater.schedule(app, tasks?.refreshAt ?: window.end)
                tasks
            }.flowOn(Dispatchers.IO).stateIn(this)
            val palettes = widgetPalettes(app)
            provideContent {
                // Each instance remembers its page. Both sizes share the same Room snapshot.
                val page = currentState(pageKey) ?: 0
                LaunchedEffect(page) { requestedPage.value = page }
                val tasks by snapshots.collectAsState()
                val colors by palettes.collectAsState()
                AllTasksWidgetContent(tasks, colors)
            }
        }
    }
}

@Keep
class ChangeTaskPageAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val page = parameters[targetPage] ?: return
        try {
            updateAppWidgetState(context, glanceId) { it[pageKey] = page }
            AllTasksWidget().update(context, glanceId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w("CueWidget", "Could not change task page", error)
        }
    }
}

@Composable
internal fun AllTasksWidgetContent(
    tasks: AllTasksPage?,
    colors: ColorProviders = cueWidgetColors(LocalContext.current, CueThemeMode.SYSTEM),
) {
    val context = LocalContext.current
    val compact = LocalSize.current.width < wide.width
    val title = if (compact || tasks == null) context.getString(R.string.all_tasks_widget_name)
        else context.getString(R.string.all_tasks_widget_title, tasks.summary.total)
    TaskWidgetFrame(title, colors, compact, footer = {
        if (tasks != null && tasks.summary.lastPage > 0) PageControls(tasks.page, tasks.summary.lastPage)
    }) {
        if (tasks == null || tasks.rows.isEmpty()) {
            item {
                val message = if (tasks == null) R.string.today_widget_error else R.string.home_empty_title
                Text(context.getString(message),
                    GlanceModifier.fillMaxWidth().clickable(actionStartActivity(WidgetIntents.home(context))).padding(4.dp),
                    style = TextStyle(colors.onSurfaceVariant, 13.sp))
            }
            return@TaskWidgetFrame
        }

        val time = DateTimeFormatter.ofPattern("h:mm a")
        val date = DateTimeFormatter.ofPattern("MMM d")
        val fullDate = DateTimeFormatter.ofPattern("MMM d, yyyy")
        tasks.rows.groupBy(tasks::section).forEach { (section, rows) ->
            val late = section == Section.OVERDUE
            val label = when (section) {
                Section.OVERDUE -> R.string.home_overdue
                Section.TODAY -> R.string.home_today
                Section.TOMORROW -> R.string.home_tomorrow
                Section.UPCOMING -> R.string.home_upcoming
                Section.NO_DEADLINE -> R.string.home_no_deadline
            }
            item { GroupLabel(label, if (late) colors.error else colors.primary) }
            rows.forEach { task ->
                val deadline = task.deadlineMillis?.let {
                    val local = Instant.ofEpochMilli(it).atZone(tasks.window.zone)
                    when {
                        it >= tasks.window.start && it < tasks.window.tomorrowEnd -> local.format(time)
                        local.year == tasks.window.date.year -> local.format(date)
                        else -> local.format(fullDate)
                    }
                }
                item(task.id) {
                    WidgetTaskRow(task.id, task.title, task.colorHex, deadline, late, compact)
                }
            }
        }
    }
}

@Composable
private fun PageControls(page: Int, lastPage: Int) {
    val colors = GlanceTheme.colors
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PageButton(R.drawable.ic_arrow_back, R.string.all_tasks_widget_previous, page - 1, page > 0)
        Text(LocalContext.current.getString(R.string.all_tasks_widget_page, page + 1, lastPage + 1),
            GlanceModifier.defaultWeight(),
            style = TextStyle(colors.onSurfaceVariant, 12.sp, textAlign = TextAlign.Center), maxLines = 1)
        PageButton(R.drawable.ic_widget_forward, R.string.all_tasks_widget_next, page + 1, page < lastPage)
    }
}

@Composable
private fun PageButton(icon: Int, label: Int, page: Int, enabled: Boolean) {
    val modifier = GlanceModifier.size(32.dp)
    val colors = GlanceTheme.colors
    val button = if (enabled) {
        modifier.clickable(actionRunCallback<ChangeTaskPageAction>(actionParametersOf(targetPage to page)))
    } else modifier
    Image(ImageProvider(icon), if (enabled) LocalContext.current.getString(label) else null,
        modifier = button.padding(6.dp),
        colorFilter = ColorFilter.tint(if (enabled) colors.primary else colors.surfaceVariant))
}
