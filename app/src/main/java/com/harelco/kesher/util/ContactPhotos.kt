package com.harelco.kesher.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Decodes contact photos once and keeps them in memory.
 *
 * Address book photos arrive as content:// streams, often larger than 1000px,
 * so they are downsampled to what a tile can show before caching.
 */
object ContactPhotos {

    private const val MAX_ENTRIES = 120
    private const val TARGET_PX = 320

    private val cache = object : LruCache<String, Bitmap>(MAX_ENTRIES) {}

    fun loadBitmap(context: Context, photoUri: String?, targetPx: Int = TARGET_PX): Bitmap? {
        if (photoUri.isNullOrBlank()) return null
        cache.get(photoUri)?.let { return it }
        val bitmap = runCatching {
            val uri = Uri.parse(photoUri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > targetPx * 2) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()
        if (bitmap != null) cache.put(photoUri, bitmap)
        return bitmap
    }

    fun loadImage(context: Context, photoUri: String?): ImageBitmap? =
        loadBitmap(context, photoUri)?.asImageBitmap()
}
