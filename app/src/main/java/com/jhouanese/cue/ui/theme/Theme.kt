package com.jhouanese.cue.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.jhouanese.cue.data.preferences.CueThemeMode

private val LightColors = lightColorScheme()
private val DarkColors = darkColorScheme()

internal fun cueColorScheme(context: Context, darkTheme: Boolean) =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (darkTheme) DarkColors else LightColors
    }

@Composable
fun CueTheme(mode: CueThemeMode = CueThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val darkTheme = cueUsesDarkTheme(mode)
    val context = LocalContext.current

    val colors = remember(context, LocalConfiguration.current, darkTheme) {
        cueColorScheme(context, darkTheme)
    }

    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
internal fun cueUsesDarkTheme(mode: CueThemeMode): Boolean = when (mode) {
    CueThemeMode.SYSTEM -> isSystemInDarkTheme()
    CueThemeMode.LIGHT -> false
    CueThemeMode.DARK -> true
}
