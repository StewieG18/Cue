package com.jhouanese.cue.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jhouanese.cue.R
import com.jhouanese.cue.notifications.ReminderNotifications
import com.jhouanese.cue.notifications.ReminderScheduler

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReminderAccessScreen(
    scheduler: ReminderScheduler,
    notifications: ReminderNotifications,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var notificationPermission by remember { mutableStateOf(notifications.hasNotificationPermission()) }
    var notificationsEnabled by remember { mutableStateOf(notifications.areNotificationsEnabled()) }
    var exactAlarmsAllowed by remember { mutableStateOf(scheduler.canScheduleExactly()) }
    var settingsFailed by remember { mutableStateOf(false) }

    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationPermission = notifications.hasNotificationPermission()
        notificationsEnabled = notifications.areNotificationsEnabled()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationPermission = notifications.hasNotificationPermission()
        notificationsEnabled = notifications.areNotificationsEnabled()
        exactAlarmsAllowed = scheduler.canScheduleExactly()
    }

    fun openSettings(intent: Intent) {
        settingsFailed = false
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            settingsFailed = true
        } catch (_: SecurityException) {
            settingsFailed = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.reminder_access_title)) },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text(stringResource(R.string.reminder_back)) }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.reminder_notifications_heading),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(stringResource(
                if (notificationsEnabled) R.string.reminder_notifications_on else R.string.reminder_notifications_off,
            ))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationPermission) {
                Button(onClick = { permissionRequest.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                    Text(stringResource(R.string.reminder_allow_notifications))
                }
            }
            if (!notificationsEnabled) {
                TextButton(
                    onClick = {
                        openSettings(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                    },
                ) {
                    Text(stringResource(R.string.reminder_notification_settings))
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Text(stringResource(R.string.reminder_exact_heading), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(if (exactAlarmsAllowed) R.string.reminder_exact_on else R.string.reminder_exact_off))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !exactAlarmsAllowed) {
                Button(
                    onClick = {
                        openSettings(Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.fromParts("package", context.packageName, null),
                        ))
                    },
                ) {
                    Text(stringResource(R.string.reminder_allow_exact))
                }
            }
            if (settingsFailed) {
                Text(
                    text = stringResource(R.string.reminder_settings_failed),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
