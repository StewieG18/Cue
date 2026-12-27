package com.jhouanese.cue.notifications

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.util.Log
import com.jhouanese.cue.data.local.Reminder

class ReminderScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExactly(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
    }

    @SuppressLint("ScheduleExactAlarm")
    fun schedule(reminder: Reminder) {
        if (reminder.triggerMillis <= System.currentTimeMillis()) return

        val intent = ReminderIntents.reminder(context, ReminderIntents.ALARM, reminder.id)
            .putExtra(ReminderIntents.TRIGGER_MILLIS, reminder.triggerMillis)
        val operation = PendingIntent.getBroadcast(
            context,
            reminder.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            if (canScheduleExactly()) {
                try {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        reminder.triggerMillis,
                        operation,
                    )
                    return
                } catch (exception: SecurityException) {
                    Log.w("CueAlarms", "Exact alarm access changed while scheduling", exception)
                }
            }
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerMillis, operation)
        } catch (exception: IllegalStateException) {
            Log.e("CueAlarms", "Android could not register reminder ${reminder.id}", exception)
        }
    }

    fun cancel(reminderId: Long) {
        val operation = PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            ReminderIntents.reminder(context, ReminderIntents.ALARM, reminderId),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(operation)
        operation.cancel()
    }

    fun reschedule(reminders: List<Reminder>) {
        reminders.forEach(::schedule)
    }
}
