package com.jhouanese.cue.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

@Composable
internal fun CompletionCelebration(completions: Flow<Unit>, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    val colors = MaterialTheme.colorScheme
    LaunchedEffect(completions) {
        completions.collectLatest {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(220))
            delay(320)
            progress.animateTo(0f, tween(200))
        }
    }
    Canvas(
        modifier = modifier.size(64.dp).graphicsLayer {
            alpha = progress.value
            scaleX = 0.72f + progress.value * 0.28f
            scaleY = scaleX
        },
    ) {
        val unit = size.minDimension
        drawCircle(colors.primaryContainer, unit * 0.31f)
        drawCircle(colors.tertiary, unit * 0.045f, Offset(unit * 0.10f, unit * 0.27f))
        drawCircle(colors.primary, unit * 0.035f, Offset(unit * 0.88f, unit * 0.27f))
        drawCircle(colors.tertiary, unit * 0.03f, Offset(unit * 0.93f, unit * 0.64f))
        val start = Offset(unit * 0.35f, unit * 0.51f)
        val bend = Offset(unit * 0.46f, unit * 0.62f)
        val end = Offset(unit * 0.65f, unit * 0.41f)
        drawLine(colors.onPrimaryContainer, start, bend, unit * 0.055f, StrokeCap.Round)
        drawLine(colors.onPrimaryContainer, bend, end, unit * 0.055f, StrokeCap.Round)
    }
}
