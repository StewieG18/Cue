package com.jhouanese.cue

import android.app.Application
import android.content.res.Configuration
import android.os.Build
import com.jhouanese.cue.data.images.TaskImageStore
import com.jhouanese.cue.data.local.AppDatabase
import com.jhouanese.cue.data.preferences.CueSettings
import com.jhouanese.cue.data.preferences.CueThemeMode
import com.jhouanese.cue.data.repository.TaskRepository
import com.jhouanese.cue.notifications.ReminderNotifications
import com.jhouanese.cue.notifications.ReminderScheduler
import com.jhouanese.cue.widget.WidgetUpdater

class CueApplication : Application() {
    internal val preferences by lazy { getSharedPreferences("cue_preferences", MODE_PRIVATE) }
    internal val settings by lazy {
        CueSettings(preferences) { WidgetUpdater.requestThemeRefresh(this) }
    }
    private var nightMode = Configuration.UI_MODE_NIGHT_UNDEFINED
    val reminderScheduler by lazy { ReminderScheduler(this) }
    val reminderNotifications by lazy { ReminderNotifications(this) }
    val images by lazy { TaskImageStore(this) }
    val taskRepository by lazy {
        TaskRepository(
            AppDatabase.getInstance(this), reminderScheduler, reminderNotifications,
            onTasksChanged = { WidgetUpdater.requestRefresh(this) },
            images = images,
            defaultReminders = { settings.state.value.defaultReminders },
        )
    }

    override fun onCreate() {
        super.onCreate()
        nightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        reminderNotifications.createChannel()
        images.cleanUp { AppDatabase.getInstance(this).taskDao().allImageNames() }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Before Android 12 the launcher receives a single resolved color per view.
        val next = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && next != nightMode &&
            settings.state.value.theme == CueThemeMode.SYSTEM
        ) {
            WidgetUpdater.requestThemeRefresh(this)
        }
        nightMode = next
    }
}
