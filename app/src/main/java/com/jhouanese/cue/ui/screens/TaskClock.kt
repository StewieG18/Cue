package com.jhouanese.cue.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.transformLatest

// Coroutine delays use uptime. Recheck wall time after sleep and user clock changes.
internal fun clockChanges(context: Context) = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            trySend(Unit)
        }
    }
    val filter = IntentFilter().apply {
        addAction(Intent.ACTION_TIME_CHANGED)
        addAction(Intent.ACTION_TIMEZONE_CHANGED)
        addAction(Intent.ACTION_DATE_CHANGED)
        addAction(Intent.ACTION_SCREEN_ON)
    }
    ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    trySend(Unit)
    awaitClose { context.unregisterReceiver(receiver) }
}.flowOn(Dispatchers.Default)

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
internal fun rememberTaskClock(deadlineMillis: Long?, editing: Boolean): ZonedDateTime {
    val app = LocalContext.current.applicationContext
    val initial = remember { ZonedDateTime.now() }
    val clock = remember(app, deadlineMillis, editing) {
        clockChanges(app).transformLatest {
            while (true) {
                val now = ZonedDateTime.now()
                emit(now)
                val millis = now.toInstant().toEpochMilli()
                val next = nextFormUpdate(millis, deadlineMillis, editing) ?: break
                delay((next - System.currentTimeMillis()).coerceAtLeast(1L))
            }
        }
    }
    return clock.collectAsStateWithLifecycle(initial).value
}

internal fun nextFormUpdate(now: Long, deadline: Long?, editing: Boolean): Long? {
    if (!editing) return deadline?.takeIf { it >= now }?.plus(1)
    // Pickers change at minute boundaries. Reminders are whole minutes before
    // the deadline, which can include seconds for a relative quick pick.
    val nextMinute = now - Math.floorMod(now, 60_000L) + 60_001L
    if (deadline == null || deadline < now) return nextMinute
    val nextTrigger = now + (deadline - now) % 60_000L + 1L
    return minOf(nextMinute, nextTrigger)
}
