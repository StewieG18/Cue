package com.jhouanese.cue.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.Reminder
import com.jhouanese.cue.data.local.Task

class ReminderNotifications(private val context: Context) {
    private val systemNotifications = context.getSystemService(NotificationManager::class.java)
    private val compatNotifications = NotificationManagerCompat.from(context)

    fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.reminder_channel_description)
        }
        systemNotifications.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun areNotificationsEnabled(): Boolean {
        return hasNotificationPermission() && compatNotifications.areNotificationsEnabled() &&
            systemNotifications.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    @SuppressLint("MissingPermission")
    fun show(task: Task, reminder: Reminder) {
        if (!areNotificationsEnabled()) return

        val openTask = PendingIntent.getActivity(
            context,
            task.id.toInt(),
            ReminderIntents.openTask(context, task.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_reminder_notification)
            .setContentTitle(task.title)
            .setContentText(context.getString(R.string.reminder_notification_text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(openTask)
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.reminder_mark_done), action(ReminderIntents.MARK_DONE, reminder))
            .addAction(0, context.getString(R.string.reminder_snooze_ten), action(ReminderIntents.SNOOZE_TEN, reminder))
            .addAction(0, context.getString(R.string.reminder_snooze_hour), action(ReminderIntents.SNOOZE_HOUR, reminder))
            .build()
        try {
            compatNotifications.notify(task.id.toString(), NOTIFICATION_ID, notification)
        } catch (exception: SecurityException) {
            Log.w("CueNotifications", "Notification access changed before posting", exception)
        }
    }

    fun cancel(taskId: Long) {
        compatNotifications.cancel(taskId.toString(), NOTIFICATION_ID)
    }

    private fun action(action: String, reminder: Reminder): PendingIntent {
        val intent = ReminderIntents.reminder(context, action, reminder.id)
            .putExtra(ReminderIntents.TRIGGER_MILLIS, reminder.triggerMillis)
        return PendingIntent.getBroadcast(
            context,
            reminder.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_ID = "cue_deadline_reminders"
        private const val NOTIFICATION_ID = 1
    }
}
