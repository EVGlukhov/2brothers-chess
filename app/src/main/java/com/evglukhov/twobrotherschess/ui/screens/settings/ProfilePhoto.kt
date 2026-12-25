package com.evglukhov.twobrotherschess.ui.screens.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_BYTES = 5 * 1024 * 1024
internal class PhotoTooLarge : IOException()

internal data class ProfilePhoto(
    val id: String,
    val name: String,
    val bytes: Int,
    val zoom: Float = 1f,
    val x: Float = .5f,
    val y: Float = .5f,
) : java.io.Serializable {
    fun encode() = listOf(id, bytes, zoom, x, y, name).joinToString("|")

    companion object {
        fun decode(encoded: String?): ProfilePhoto? {
            val parts = encoded?.split('|', limit = 6) ?: return null
            if (parts.size != 6 || !parts[0].matches(Regex("[a-f0-9-]{36}"))) return null
            val bytes = parts[1].toIntOrNull()?.takeIf { it in 1..MAX_BYTES } ?: return null
            val zoom = parts[2].toFloatOrNull()?.takeIf { it in 1f..5f } ?: return null
            val x = parts[3].toFloatOrNull()?.takeIf { it in 0f..1f } ?: return null
            val y = parts[4].toFloatOrNull()?.takeIf { it in 0f..1f } ?: return null
            return ProfilePhoto(parts[0], parts[5], bytes, zoom, x, y)
        }
    }

    fun crop(width: Int, height: Int): Triple<Int, Int, Int> {
        val side = (minOf(width, height) / zoom).roundToInt().coerceAtLeast(1)
        return Triple(((width - side) * x).roundToInt(), ((height - side) * y).roundToInt(), side)
    }

    fun transform(width: Int, height: Int, dx: Float, dy: Float, scale: Float): ProfilePhoto {
        val next = copy(zoom = (zoom * scale).coerceIn(1f, 5f))
        val (left, top, side) = crop(width, height)
        val newSide = next.crop(width, height).third
        fun axis(start: Int, length: Int, delta: Float): Float {
            if (length == newSide) return .5f
            return ((start + (side - newSide) / 2f - delta * side) / (length - newSide)).coerceIn(0f, 1f)
        }
        return next.copy(x = axis(left, width, dx), y = axis(top, height, dy))
    }
}

internal fun Context.avatarFile(id: String) = File(noBackupFilesDir, "avatar-$id.jpg")

// Called on the IO dispatcher. Never use a provider's display name as a path.
internal fun importPhoto(context: Context, uri: Uri): ProfilePhoto {
    val resolver = context.contentResolver
    val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0)?.take(100) else null
    } ?: "avatar"
    val bytes = resolver.openInputStream(uri)?.use { input ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16384)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (output.size() + count > MAX_BYTES) throw PhotoTooLarge()
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    } ?: throw IOException()
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    require(options.outMimeType in setOf("image/jpeg", "image/png", "image/webp"))
    require(options.outWidth > 0 && options.outHeight > 0)
    while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize.coerceAtLeast(1) > 1600) {
        options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
    }
    options.inJustDecodeBounds = false
    val source = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: throw IOException()
    val orientation = try {
        ExifInterface(bytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)
    } catch (_: IOException) { 1 }
    val matrix = Matrix().apply {
        when (orientation) {
            2 -> setScale(-1f, 1f)
            3 -> setRotate(180f)
            4 -> setScale(1f, -1f)
            5 -> { setRotate(90f); postScale(-1f, 1f) }
            6 -> setRotate(90f)
            7 -> { setRotate(270f); postScale(-1f, 1f) }
            8 -> setRotate(270f)
        }
    }
    val bitmap = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    val photo = ProfilePhoto(UUID.randomUUID().toString(), name, bytes.size)
    val file = context.avatarFile(photo.id)
    try {
        file.outputStream().use { if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 94, it)) throw IOException() }
    } catch (e: IOException) {
        file.delete()
        throw e
    }
    return photo
}

@Composable
internal fun rememberPhoto(id: String?): ImageBitmap? {
    val context = LocalContext.current.applicationContext
    return key(id) {
        produceState<ImageBitmap?>(null) {
            if (id != null) value = withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(context.avatarFile(id).path)?.asImageBitmap()
            }
        }.value
    }
}

@Composable
internal fun CroppedPhoto(bitmap: ImageBitmap, photo: ProfilePhoto, modifier: Modifier) {
    Canvas(modifier) {
        val (left, top, side) = photo.crop(bitmap.width, bitmap.height)
        drawImage(bitmap, IntOffset(left, top), IntSize(side, side),
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.High)
    }
}