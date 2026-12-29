package com.jhouanese.cue.data.images

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TaskPhotoProvider : FileProvider()

class TaskImageStore(private val context: Context) {
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val images by lazy { File(context.filesDir, "task-images") }
    private val captures by lazy { File(context.cacheDir, "task-camera") }

    private fun file(folder: File, name: String): File {
        require(name == File(name).name && name != "." && name != ".." && name.isNotBlank())
        return File(folder, name)
    }

    fun cameraUri(name: String): Uri {
        if (!captures.isDirectory && !captures.mkdirs()) throw IOException("Camera storage unavailable")
        return FileProvider.getUriForFile(context, context.packageName + ".taskimages", file(captures, name))
    }

    fun discardCapture(name: String?) {
        if (name != null) io.launch { file(captures, name).delete() }
    }

    fun discard(name: String?) {
        if (name != null) io.launch { file(images, name).delete() }
    }

    // Only the temporary camera folder is shared with other apps. The selected
    // image is copied under a fresh filename before it can be attached to a task.
    suspend fun importImage(uri: Uri): String = withContext(Dispatchers.IO) {
        if (uri.scheme != "content") throw IOException("Expected an image provider")
        if (!images.isDirectory && !images.mkdirs()) throw IOException("Image storage unavailable")
        val copy = file(images, UUID.randomUUID().toString() + ".img")
        var valid = false
        try {
            val input = context.contentResolver.openInputStream(uri) ?: throw IOException("No image")
            input.use { source ->
                copy.outputStream().buffered().use { destination ->
                    val buffer = ByteArray(64 * 1024)
                    var length = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = source.read(buffer)
                        if (count < 0) break
                        length += count
                        if (length > MAX_IMAGE_BYTES) throw ImageTooLarge()
                        destination.write(buffer, 0, count)
                    }
                }
            }
            decodeImage(copy, 128).recycle()
            currentCoroutineContext().ensureActive()
            valid = true
            copy.name
        } finally {
            if (!valid) copy.delete()
        }
    }

    suspend fun load(name: String, fullScreen: Boolean): Bitmap? = withContext(Dispatchers.IO) {
        try {
            decodeImage(file(images, name), if (fullScreen) 3200 else 640)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    // Recover orphaned drafts after an interrupted import or process death.
    // Recent files can still be part of a restored edit or a pending Undo.
    fun cleanUp(references: suspend () -> List<String>) {
        io.launch {
            try {
                val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(2)
                captures.listFiles()?.filter { it.isFile && it.lastModified() < cutoff }?.forEach { it.delete() }
                val stale = images.listFiles()?.filter { it.isFile && it.lastModified() < cutoff }.orEmpty()
                if (stale.isEmpty()) return@launch
                val used = references().toHashSet()
                stale.filterNot { it.name in used }.forEach { it.delete() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w("CueImages", "Could not clean up old image drafts", error)
            }
        }
    }

    class ImageTooLarge : IOException()

    private companion object {
        const val MAX_IMAGE_BYTES = 64L * 1024 * 1024
    }
}

private fun decodeImage(file: File, maxSide: Int): Bitmap {
    if (Build.VERSION.SDK_INT >= 28) {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val longest = maxOf(w, h)
            if (longest > maxSide) {
                decoder.setTargetSize(
                    (w.toLong() * maxSide / longest).toInt().coerceAtLeast(1),
                    (h.toLong() * maxSide / longest).toInt().coerceAtLeast(1),
                )
            }
        }
    }
    // Android 8's BitmapFactory needs explicit sampling and EXIF orientation.
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, opts)
    if (opts.outWidth <= 0 || opts.outHeight <= 0) throw IOException("Invalid image")
    opts.inJustDecodeBounds = false
    opts.inSampleSize = 1
    while (maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize > maxSide) opts.inSampleSize *= 2
    val bitmap = BitmapFactory.decodeFile(file.path, opts) ?: throw IOException("Cannot decode image")
    val exif = try { ExifInterface(file) } catch (_: IOException) { return bitmap }
    if (!exif.isFlipped && exif.rotationDegrees == 0) return bitmap
    val matrix = Matrix().apply {
        if (exif.isFlipped) setScale(-1f, 1f)
        postRotate(exif.rotationDegrees.toFloat())
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}
