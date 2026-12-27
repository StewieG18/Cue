package com.jhouanese.cue.notifications

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.jhouanese.cue.MainActivity

internal object ReminderIntents {
    const val ALARM = "com.jhouanese.cue.action.REMINDER"
    const val MARK_DONE = "com.jhouanese.cue.action.MARK_DONE"
    const val SNOOZE_TEN = "com.jhouanese.cue.action.SNOOZE_TEN"
    const val SNOOZE_HOUR = "com.jhouanese.cue.action.SNOOZE_HOUR"
    const val OPEN_TASK = "com.jhouanese.cue.action.OPEN_TASK"
    const val REMINDER_ID = "reminder_id"
    const val TRIGGER_MILLIS = "trigger_millis"
    const val TASK_ID = "task_id"

    fun reminder(context: Context, action: String, reminderId: Long): Intent {
        return Intent(context, ReminderReceiver::class.java)
            .setAction(action)
            .setData(Uri.parse("cue://reminder/$reminderId"))
            .putExtra(REMINDER_ID, reminderId)
    }

    fun openTask(context: Context, taskId: Long): Intent {
        return Intent(context, MainActivity::class.java)
            .setAction(OPEN_TASK)
            .setData(Uri.parse("cue://task/$taskId"))
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(TASK_ID, taskId)
    }
}
