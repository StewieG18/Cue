package com.jhouanese.cue.widget

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.glance.material3.ColorProviders
import com.jhouanese.cue.CueApplication
import com.jhouanese.cue.data.preferences.CueThemeMode
import com.jhouanese.cue.ui.theme.cueColorScheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

// Recolor every responsive layout in a session without re-reading tasks or rescheduling alarms.
internal suspend fun CoroutineScope.widgetPalettes(app: CueApplication) =
    WidgetUpdater.themeChanges.map {
        cueWidgetColors(app, app.settings.state.value.theme)
    }.flowOn(Dispatchers.Default).stateIn(this)

internal fun cueWidgetColors(context: Context, mode: CueThemeMode) = when (mode) {
    CueThemeMode.LIGHT -> ColorProviders(cueColorScheme(context, darkTheme = false))
    CueThemeMode.DARK -> ColorProviders(cueColorScheme(context, darkTheme = true))
    CueThemeMode.SYSTEM -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        // Supply both palettes so the launcher can switch them while Cue is closed.
        ColorProviders(
            light = cueColorScheme(context, darkTheme = false),
            dark = cueColorScheme(context, darkTheme = true),
        )
    } else {
        val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        ColorProviders(cueColorScheme(context, darkTheme = night == Configuration.UI_MODE_NIGHT_YES))
    }
}
