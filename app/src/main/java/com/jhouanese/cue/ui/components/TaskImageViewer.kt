package com.jhouanese.cue.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jhouanese.cue.R
import kotlin.math.roundToInt

internal data class ImageViewport(val zoom: Float = 1f, val translation: Offset = Offset.Zero) {
    fun transform(
        frame: IntSize,
        image: IntSize,
        factor: Float,
        pan: Offset = Offset.Zero,
        focalPoint: Offset = Offset.Zero,
    ): ImageViewport {
        if (frame.width == 0 || frame.height == 0 || !factor.isFinite()) return this
        val scale = (zoom * factor).coerceIn(1f, 6f)
        if (scale == 1f) return ImageViewport()
        // Keep the point under the fingers stable, then clamp against the fitted photo.
        val moved = focalPoint + pan + (translation - focalPoint) * (scale / zoom)
        val fit = minOf(frame.width.toFloat() / image.width, frame.height.toFloat() / image.height)
        val maxX = ((image.width * fit * scale - frame.width) / 2).coerceAtLeast(0f)
        val maxY = ((image.height * fit * scale - frame.height) / 2).coerceAtLeast(0f)
        return ImageViewport(scale, Offset(moved.x.coerceIn(-maxX, maxX), moved.y.coerceIn(-maxY, maxY)))
    }
}

@Composable
internal fun TaskImageViewer(name: String, onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center) {
            TaskBitmap(name, fullScreen = true) { ZoomablePhoto(it) }
            FilledTonalIconButton(
                onClick = onClose,
                modifier = Modifier.align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp),
            ) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.image_close))
            }
        }
    }
}

@Composable
private fun ZoomablePhoto(bitmap: ImageBitmap) {
    val image = remember(bitmap) { IntSize(bitmap.width, bitmap.height) }
    var frame by remember { mutableStateOf(IntSize.Zero) }
    var viewport by remember(frame, bitmap) { mutableStateOf(ImageViewport()) }
    val center = Offset(frame.width / 2f, frame.height / 2f)
    val reset = stringResource(R.string.image_reset)
    Box(Modifier.fillMaxSize().onSizeChanged { frame = it }) {
        Box(Modifier.fillMaxSize()
            .pointerInput(frame, bitmap) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    viewport = viewport.transform(frame, image, zoom, pan, centroid - center)
                }
            }
            .pointerInput(frame, bitmap) {
                detectTapGestures(onDoubleTap = { point ->
                    viewport = if (viewport.zoom > 1f) ImageViewport()
                        else viewport.transform(frame, image, 2.5f, focalPoint = point - center)
                })
            }) {
            Image(
                bitmap, stringResource(R.string.image_reference),
                Modifier.fillMaxSize().graphicsLayer {
                    scaleX = viewport.zoom
                    scaleY = viewport.zoom
                    translationX = viewport.translation.x
                    translationY = viewport.translation.y
                },
                contentScale = ContentScale.Fit,
            )
        }
        Surface(
            modifier = Modifier.align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 3.dp,
        ) {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center) {
                IconButton(onClick = { viewport = viewport.transform(frame, image, 0.5f) },
                    enabled = viewport.zoom > 1f) {
                    Icon(painterResource(R.drawable.ic_photo_minus), stringResource(R.string.image_zoom_out))
                }
                TextButton(onClick = { viewport = ImageViewport() },
                    modifier = Modifier.semantics { contentDescription = reset }) {
                    Text(stringResource(R.string.image_zoom_percent, (viewport.zoom * 100).roundToInt()))
                }
                IconButton(onClick = { viewport = viewport.transform(frame, image, 2f) },
                    enabled = viewport.zoom < 6f) {
                    Icon(painterResource(R.drawable.ic_add), stringResource(R.string.image_zoom_in))
                }
            }
        }
    }
}
