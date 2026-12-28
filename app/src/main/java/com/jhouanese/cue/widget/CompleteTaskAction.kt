package com.jhouanese.cue.widget

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.jhouanese.cue.CueApplication
import kotlinx.coroutines.CancellationException

@Keep
class CompleteTaskAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[TaskId] ?: return
        val app = context.applicationContext as CueApplication
        try {
            // completeTask marks the row done, cancels its alarms and refreshes every instance.
            if (!app.taskRepository.completeTask(id, System.currentTimeMillis())) {
                WidgetUpdater.refresh(app) // A stale row was already completed or deleted.
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w("CueWidget", "Could not complete task", error)
            WidgetUpdater.refresh(app)
        }
    }

    companion object {
        internal val TaskId = ActionParameters.Key<Long>("task_id")
    }
}
