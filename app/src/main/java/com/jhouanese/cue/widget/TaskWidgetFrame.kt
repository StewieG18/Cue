package com.jhouanese.cue.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.LazyListScope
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
import com.jhouanese.cue.R
import com.jhouanese.cue.notifications.ReminderIntents

@Composable
internal fun TaskWidgetFrame(
    title: String,
    colors: ColorProviders,
    compact: Boolean,
    footer: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val context = LocalContext.current
    val home = actionStartActivity(WidgetIntents.home(context))
    GlanceTheme(colors = colors) {
        Column(
            GlanceModifier.fillMaxSize().appWidgetBackground().background(colors.background)
                .cornerRadius(22.dp).padding(horizontal = if (compact) 6.dp else 10.dp, vertical = 5.dp),
        ) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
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
            // Keep the header reachable while the list scrolls on short hosts or large fonts.
            LazyColumn(GlanceModifier.fillMaxWidth().defaultWeight(), content = content)
            footer()
        }
    }
}

@Composable
internal fun GroupLabel(label: Int, color: ColorProvider) {
    Text(LocalContext.current.getString(label),
        GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp),
        style = TextStyle(color, 12.sp, FontWeight.Bold))
}

@Composable
internal fun WidgetTaskRow(
    id: Long,
    title: String,
    colorHex: String,
    time: String?,
    late: Boolean,
    compact: Boolean,
) {
    val context = LocalContext.current
    val colors = GlanceTheme.colors
    val timeStyle = TextStyle(if (late) colors.error else colors.onSurfaceVariant, 12.sp)
    val titleStyle = TextStyle(colors.onSurface, (if (compact) 12 else 14).sp, FontWeight.Medium)
    val dot = runCatching { ColorProvider(Color(colorHex.toColorInt())) }.getOrDefault(colors.primary)
    val open = actionStartActivity(ReminderIntents.openTask(context, id))
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Image(
            ImageProvider(R.drawable.ic_widget_circle),
            context.getString(R.string.home_complete_named_task, title),
            modifier = GlanceModifier.size(if (compact) 30.dp else 36.dp)
                .clickable(actionRunCallback<CompleteTaskAction>(actionParametersOf(CompleteTaskAction.TaskId to id)))
                .padding(if (compact) 6.dp else 8.dp),
            colorFilter = ColorFilter.tint(colors.primary),
        )
        if (compact && time != null) {
            Column(GlanceModifier.defaultWeight().clickable(open).padding(vertical = 2.dp)) {
                Text(title, style = titleStyle, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("● ", style = TextStyle(dot, 10.sp))
                    Text(time, style = timeStyle)
                }
            }
        } else {
            Row(GlanceModifier.defaultWeight().clickable(open).padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(title, GlanceModifier.defaultWeight(), style = titleStyle, maxLines = 1)
                Text("●", GlanceModifier.padding(horizontal = 5.dp), style = TextStyle(dot, 10.sp))
                if (time != null) Text(time, style = timeStyle, maxLines = 1)
            }
        }
    }
}
