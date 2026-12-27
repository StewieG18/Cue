package com.jhouanese.cue

import android.content.Intent
import android.database.sqlite.SQLiteException
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.jhouanese.cue.notifications.ReminderIntents
import com.jhouanese.cue.ui.navigation.CueNavHost
import com.jhouanese.cue.ui.theme.CueTheme
import com.jhouanese.cue.ui.theme.cueUsesDarkTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val cueApplication get() = application as CueApplication
    private var notificationTaskId by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            readNotificationIntent(intent)
        } else {
            notificationTaskId = savedInstanceState.getLong(STATE_PENDING_TASK).takeIf { it > 0 }
        }

        val settings = cueApplication.settings
        val initialTheme = settings.state.value.theme
        setContent {
            val theme by settings.theme.collectAsStateWithLifecycle(initialTheme)
            val dark = cueUsesDarkTheme(theme)
            LaunchedEffect(dark) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            CueTheme(mode = theme) {
                CueNavHost(
                    application = cueApplication,
                    notificationTaskId = notificationTaskId,
                    onTaskOpened = { notificationTaskId = null },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            try {
                cueApplication.taskRepository.rescheduleFutureReminders()
            } catch (exception: SQLiteException) {
                Log.e("CueReminders", "Could not refresh saved reminder alarms", exception)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readNotificationIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        notificationTaskId?.let { outState.putLong(STATE_PENDING_TASK, it) }
    }

    private fun readNotificationIntent(intent: Intent) {
        if (intent.action == ReminderIntents.OPEN_TASK) {
            notificationTaskId = intent.getLongExtra(ReminderIntents.TASK_ID, 0L).takeIf { it > 0 }
        }
    }

    private companion object {
        const val STATE_PENDING_TASK = "pending_notification_task"
    }
}
