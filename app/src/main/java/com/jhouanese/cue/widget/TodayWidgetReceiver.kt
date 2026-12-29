package com.jhouanese.cue.widget

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = TodayWidget()

    override fun onDisabled(context: Context) {
        WidgetUpdater.cancelIfUnused(context)
        super.onDisabled(context)
    }
}

class AllTasksWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = AllTasksWidget()

    override fun onDisabled(context: Context) {
        WidgetUpdater.cancelIfUnused(context)
        super.onDisabled(context)
    }
}

class WidgetTimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            WidgetUpdater.TASKS_CHANGED, WidgetUpdater.TICK,
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED, AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> Unit
            else -> return
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                WidgetUpdater.refresh(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}
