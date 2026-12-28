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
import com.jhouanese.cue.widget.WidgetIntents
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val cueApplication get() = application as CueApplication
    private var notificationTaskId by mutableStateOf<Long?>(null)
    private var widgetAction by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            readLaunchIntent(intent)
        } else {
            notificationTaskId = savedInstanceState.getLong(STATE_PENDING_TASK).takeIf { it > 0 }
            widgetAction = savedInstanceState.getString(STATE_WIDGET_ACTION)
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
                    widgetAction = widgetAction,
                    onLaunchHandled = {
                        notificationTaskId = null
                        widgetAction = null
                    },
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
        readLaunchIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        notificationTaskId?.let { outState.putLong(STATE_PENDING_TASK, it) }
        outState.putString(STATE_WIDGET_ACTION, widgetAction)
    }

    private fun readLaunchIntent(intent: Intent) {
        // Widget rows and notifications use the same explicit task intent.
        notificationTaskId = if (intent.action == ReminderIntents.OPEN_TASK) {
            intent.getLongExtra(ReminderIntents.TASK_ID, 0L).takeIf { it > 0 }
        } else null
        widgetAction = intent.action?.takeIf { it == WidgetIntents.HOME || it == WidgetIntents.ADD }
    }

    private companion object {
        const val STATE_PENDING_TASK = "pending_notification_task"
        const val STATE_WIDGET_ACTION = "pending_widget_action"
    }
}
