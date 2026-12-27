package com.jhouanese.cue.notifications

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.jhouanese.cue.CueApplication
import com.jhouanese.cue.data.repository.TaskRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(ReminderIntents.REMINDER_ID, 0L)
        val triggerMillis = intent.getLongExtra(ReminderIntents.TRIGGER_MILLIS, 0L)
        if (reminderId <= 0 || triggerMillis <= 0) return

        val action = intent.action
        runReminderWork(context) { repository ->
            when (action) {
                ReminderIntents.ALARM -> repository.deliverReminder(reminderId, triggerMillis)
                ReminderIntents.MARK_DONE -> repository.completeFromReminder(reminderId, triggerMillis)
                ReminderIntents.SNOOZE_TEN -> repository.snoozeReminder(reminderId, triggerMillis, 10)
                ReminderIntents.SNOOZE_HOUR -> repository.snoozeReminder(reminderId, triggerMillis, 60)
            }
        }
    }
}

class ReminderRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            -> runReminderWork(context) { it.rescheduleFutureReminders() }
        }
    }
}

private fun BroadcastReceiver.runReminderWork(
    context: Context,
    work: suspend (TaskRepository) -> Unit,
) {
    val pending = goAsync()
    val application = context.applicationContext as CueApplication
    CoroutineScope(Dispatchers.IO).launch {
        try {
            work(application.taskRepository)
        } catch (exception: Exception) {
            Log.e("CueReminders", "The reminder receiver could not finish its work", exception)
        } finally {
            pending.finish()
        }
    }
}
