package com.jhouanese.cue.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jhouanese.cue.CueApplication
import com.jhouanese.cue.R
import com.jhouanese.cue.data.images.TaskImageStore
import java.util.UUID
import kotlinx.coroutines.CancellationException

internal class TaskImagePicker(
    val takePhoto: () -> Unit,
    val gallery: () -> Unit,
    val loading: Boolean,
    val error: Int?,
)

// Register at screen level so scrolling a LazyColumn never drops an activity result.
@Composable
internal fun rememberTaskImagePicker(onSelected: (String) -> Unit): TaskImagePicker {
    val store = (LocalContext.current.applicationContext as CueApplication).images
    val focus = LocalFocusManager.current
    var cameraName by rememberSaveable { mutableStateOf<String?>(null) }
    var pending by rememberSaveable { mutableStateOf<Uri?>(null) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }

    fun finishCapture() {
        store.discardCapture(cameraName)
        cameraName = null
    }

    val camera = rememberLauncherForActivityResult(TakePicture()) { success ->
        val name = cameraName
        if (success && name != null) {
            try {
                pending = store.cameraUri(name)
            } catch (_: Exception) {
                error = R.string.image_failed
                finishCapture()
            }
        } else finishCapture()
    }
    val gallery = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> pending = uri }

    LaunchedEffect(pending) {
        val uri = pending ?: return@LaunchedEffect
        try {
            onSelected(store.importImage(uri))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: TaskImageStore.ImageTooLarge) {
            error = R.string.image_too_large
        } catch (_: Exception) {
            error = R.string.image_failed
        }
        pending = null
        finishCapture()
    }

    return TaskImagePicker(
        takePhoto = {
            error = null
            focus.clearFocus()
            val name = UUID.randomUUID().toString() + ".jpg"
            cameraName = name
            try {
                camera.launch(store.cameraUri(name))
            } catch (_: Exception) {
                finishCapture()
                error = R.string.image_no_camera
            }
        },
        gallery = {
            error = null
            focus.clearFocus()
            try {
                gallery.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
            } catch (_: Exception) {
                error = R.string.image_no_gallery
            }
        },
        loading = pending != null,
        error = error,
    )
}

@Composable
internal fun TaskImageSection(
    name: String?,
    picker: TaskImagePicker? = null,
    enabled: Boolean = true,
    onRemove: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val available = enabled && picker?.loading != true
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.image_reference), Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium)
            if (picker != null && name != null) {
                val label = stringResource(R.string.image_remove_description)
                TextButton(onClick = onRemove, enabled = available,
                    modifier = Modifier.semantics { contentDescription = label }) {
                    Text(stringResource(R.string.image_remove), color = colors.error)
                }
            }
        }
        if (name != null) key(name) { ImageThumbnail(name) }
        if (picker != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = picker.takePhoto, enabled = available) {
                    Icon(painterResource(R.drawable.ic_photo_camera), null, Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.image_camera))
                }
                OutlinedButton(onClick = picker.gallery, enabled = available) {
                    Icon(painterResource(R.drawable.ic_photo_gallery), null, Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.image_gallery))
                }
            }
            if (picker.loading) Text(stringResource(R.string.image_loading), color = colors.onSurfaceVariant)
            picker.error?.let { Text(stringResource(it), color = colors.error) }
        }
    }
}

@Composable
private fun ImageThumbnail(name: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().height(160.dp).clip(MaterialTheme.shapes.large)
            .border(1.dp, colors.outlineVariant, MaterialTheme.shapes.large)
            .background(colors.surfaceContainerHigh)
            .clickable(onClickLabel = stringResource(R.string.image_open)) { expanded = true },
        contentAlignment = Alignment.Center,
    ) {
        TaskBitmap(name, fullScreen = false) { bitmap ->
            Image(bitmap, stringResource(R.string.image_open), Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            Icon(painterResource(R.drawable.ic_photo_expand), null,
                Modifier.align(Alignment.BottomEnd).padding(10.dp).background(colors.surface, CircleShape)
                    .padding(8.dp).size(18.dp), tint = colors.onSurface)
        }
    }
    if (expanded) TaskImageViewer(name, onClose = { expanded = false })
}

@Composable
internal fun TaskBitmap(name: String, fullScreen: Boolean, content: @Composable (ImageBitmap) -> Unit) {
    val store = (LocalContext.current.applicationContext as CueApplication).images
    val result by produceState<Result<ImageBitmap>?>(null, name, fullScreen) {
        val bitmap = store.load(name, fullScreen)
        value = if (bitmap == null) Result.failure(IllegalStateException()) else Result.success(bitmap.asImageBitmap())
    }
    val bitmap = result?.getOrNull()
    when {
        bitmap != null -> content(bitmap)
        result == null -> CircularProgressIndicator(Modifier.size(28.dp))
        else -> Text(stringResource(R.string.image_unavailable), Modifier.padding(12.dp))
    }
}
