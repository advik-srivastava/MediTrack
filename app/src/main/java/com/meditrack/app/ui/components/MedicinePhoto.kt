package com.meditrack.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.meditrack.app.ui.theme.MediTrackTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Medicine photos: shrunk to ~768 px, rotated upright, kept in app-private storage. */
object MedicinePhotos {
    private const val MAX_SIDE = 768
    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    private fun dir(context: Context) = File(context.filesDir, "photos").apply { mkdirs() }

    /** A content URI the camera app can write a full-size photo into. */
    fun captureUri(context: Context): Uri {
        val f = File(File(context.cacheDir, "capture").apply { mkdirs() }, "capture.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.updates", f)
    }

    /** Copies [source] into app storage as a small upright JPEG. Returns its path, or null if it isn't an image. */
    suspend fun import(context: Context, source: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0) return@runCatching null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
            val decoded = resolver.openInputStream(source)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@runCatching null
            val rotation = resolver.openInputStream(source)?.use { ExifInterface(it).rotationDegrees } ?: 0
            val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(decoded.width, decoded.height))
            val matrix = Matrix().apply { postScale(scale, scale); postRotate(rotation.toFloat()) }
            val upright = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            val out = File(dir(context), "med_${UUID.randomUUID()}.jpg")
            out.outputStream().use { upright.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            out.absolutePath
        }.getOrNull()
    }

    fun delete(path: String?) {
        if (path == null) return
        cache.snapshot().keys.filter { it.startsWith(path) }.forEach { cache.remove(it) }
        runCatching { File(path).delete() }
    }

    suspend fun load(path: String, sizePx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val key = "$path@$sizePx"
        cache.get(key)?.let { return@withContext it.asImageBitmap() }
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= sizePx) sample *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
                ?.also { cache.put(key, it) }?.asImageBitmap()
        }.getOrNull()
    }
}

/** Round medicine photo, or the fallback icon on a tinted circle when there's no photo. */
@Composable
fun MedicinePhoto(
    path: String?,
    size: Dp,
    fallback: ImageVector,
    modifier: Modifier = Modifier,
) {
    val c = MediTrackTheme.colors
    val sizePx = with(androidx.compose.ui.platform.LocalDensity.current) { size.roundToPx() }
    val image by produceState<ImageBitmap?>(null, path, sizePx) {
        value = path?.let { MedicinePhotos.load(it, sizePx) }
    }
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(c.accentSoft),
        contentAlignment = Alignment.Center,
    ) {
        val img = image
        if (img != null) {
            Image(img, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            // Hairline ring so light photos don't bleed into a white card.
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(c.textPrimary.copy(alpha = 0.08f), style = Stroke(width = 1f))
            }
        } else {
            Icon(fallback, contentDescription = null, tint = c.accent, modifier = Modifier.size(size * 0.45f))
        }
    }
}
