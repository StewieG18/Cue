package com.jhouanese.cue.widget

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.glance.appwidget.updateAll
import com.jhouanese.cue.CueApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal object WidgetUpdater {
    const val TICK = "com.jhouanese.cue.WIDGET_TICK"
    const val TASKS_CHANGED = "com.jhouanese.cue.WIDGET_TASKS_CHANGED"
    private val revision = MutableStateFlow(0L)
    val changes = revision.asStateFlow()
    private val themeRevision = MutableStateFlow(0L)
    val themeChanges = themeRevision.asStateFlow()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun installed(context: Context): Boolean {
        val provider = ComponentName(context, TodayWidgetReceiver::class.java)
        return AppWidgetManager.getInstance(context).getAppWidgetIds(provider).isNotEmpty()
    }

    // Task writes can finish as soon as Android accepts the event. The receiver keeps
    // the process alive for Glance even when the write came from a notification.
    suspend fun requestRefresh(context: Context) = withContext(Dispatchers.IO) {
        try {
            if (installed(context)) {
                context.sendBroadcast(Intent(context, WidgetTimeReceiver::class.java).setAction(TASKS_CHANGED))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: RuntimeException) {
            Log.w("CueWidget", "Could not request a Today refresh", error)
        }
    }

    fun requestThemeRefresh(context: Context) {
        val app = context.applicationContext
        scope.launch { refresh(app, themeOnly = true) }
    }

    suspend fun refresh(context: Context, themeOnly: Boolean = false) = withContext(Dispatchers.IO) {
        try {
            if (!installed(context)) return@withContext
            // An active Glance session does not re-enter provideGlance on updateAll.
            if (themeOnly) themeRevision.update { it + 1 } else revision.update { it + 1 }
            TodayWidget().updateAll(context)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            // A launcher failure must never turn a committed task write into a failed save.
            Log.w("CueWidget", "Could not refresh Today", error)
        }
    }

    private fun tick(context: Context) = PendingIntent.getBroadcast(
        context, 0, Intent(context, WidgetTimeReceiver::class.java).setAction(TICK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    // Every instance shares one non-waking alarm. Replacing it also handles clock changes.
    @SuppressLint("ScheduleExactAlarm")
    fun schedule(context: Context, atMillis: Long) {
        try {
            if (!installed(context)) return
            val alarms = context.getSystemService(AlarmManager::class.java)
            val operation = tick(context)
            val app = context.applicationContext as CueApplication
            if (app.reminderScheduler.canScheduleExactly()) {
                try {
                    alarms.setExact(AlarmManager.RTC, atMillis, operation)
                    return
                } catch (_: SecurityException) {
                    // Access may have changed since the check. Use an inexact alarm below.
                }
            }
            alarms.set(AlarmManager.RTC, atMillis, operation)
        } catch (error: RuntimeException) {
            Log.w("CueWidget", "Could not schedule the next Today refresh", error)
        }
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(tick(context))
    }
}
