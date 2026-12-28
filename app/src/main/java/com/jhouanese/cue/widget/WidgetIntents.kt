package com.jhouanese.cue.widget

import android.content.Context
import android.content.Intent
import com.jhouanese.cue.MainActivity

internal object WidgetIntents {
    const val HOME = "com.jhouanese.cue.action.WIDGET_HOME"
    const val ADD = "com.jhouanese.cue.action.WIDGET_ADD"

    fun home(context: Context, add: Boolean = false) = Intent(context, MainActivity::class.java)
        .setAction(if (add) ADD else HOME)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
}
