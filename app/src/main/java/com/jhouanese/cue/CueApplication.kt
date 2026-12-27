package com.jhouanese.cue

import android.app.Application
import com.jhouanese.cue.data.local.AppDatabase
import com.jhouanese.cue.data.preferences.CueSettings
import com.jhouanese.cue.data.repository.TaskRepository
import com.jhouanese.cue.notifications.ReminderNotifications
import com.jhouanese.cue.notifications.ReminderScheduler

class CueApplication : Application() {
    internal val preferences by lazy { getSharedPreferences("cue_preferences", MODE_PRIVATE) }
    internal val settings by lazy { CueSettings(preferences) }
    val reminderScheduler by lazy { ReminderScheduler(this) }
    val reminderNotifications by lazy { ReminderNotifications(this) }
    val taskRepository by lazy {
        TaskRepository(AppDatabase.getInstance(this), reminderScheduler, reminderNotifications) {
            settings.state.value.defaultReminders
        }
    }

    override fun onCreate() {
        super.onCreate()
        reminderNotifications.createChannel()
    }
}
