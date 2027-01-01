package com.harelco.kesher.car

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.LruCache
import androidx.car.app.model.CarIcon
import androidx.core.graphics.drawable.IconCompat
import com.harelco.kesher.util.ContactPhotos
import kotlin.math.abs

/**
 * Car tiles must always carry an image, so contacts without a photo get the same
 * initials circle the phone app shows instead of an empty tile.
 */
object CarIcons {

    private const val SIZE_PX = 160
    private val cache = object : LruCache<String, Bitmap>(80) {}

    fun forContact(context: Context, name: String, initials: String, photoUri: String?): CarIcon {
        val bitmap = photoUri?.let { ContactPhotos.loadBitmap(context, it, SIZE_PX) }
            ?: initialsBitmap(name, initials)
        return CarIcon.Builder(IconCompat.createWithBitmap(bitmap)).build()
    }

    /**
     * The same avatar, cropped to a circle.
     *
     * A car list row's image slot is square: the host will not round it, so a photo comes out as a
     * square block next to names that are circular everywhere else in the app. Drawing the circle
     * into the bitmap ourselves is the only way to get it.
     */
    fun circularAvatar(context: Context, name: String, initials: String, photoUri: String?, sizePx: Int = SIZE_PX): CarIcon {
        val key = "circle|$photoUri|$name|$initials|$sizePx"
        val cached = cache.get(key)
        if (cached != null) return CarIcon.Builder(IconCompat.createWithBitmap(cached)).build()
        val src = photoUri?.let { ContactPhotos.loadBitmap(context, it, sizePx) }
            ?: initialsBitmap(name, initials)
        val side = minOf(src.width, src.height)
        val out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }
        val path = android.graphics.Path().apply {
            addCircle(side / 2f, side / 2f, side / 2f, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(path)
        val left = (src.width - side) / 2
        val top = (src.height - side) / 2
        canvas.drawBitmap(
            src,
            android.graphics.Rect(left, top, left + side, top + side),
            android.graphics.Rect(0, 0, side, side),
            paint,
        )
        cache.put(key, out)
        return CarIcon.Builder(IconCompat.createWithBitmap(out)).build()
    }

    /** A vector drawable rendered to a bitmap, which every host can display. */
    fun fromDrawable(context: Context, resId: Int, sizePx: Int = 96): CarIcon {
        val key = "drawable|$resId|$sizePx"
        val bitmap = cache.get(key) ?: run {
            val created = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val drawable = androidx.core.content.ContextCompat.getDrawable(context, resId)
            drawable?.setBounds(0, 0, sizePx, sizePx)
            drawable?.draw(Canvas(created))
            cache.put(key, created)
            created
        }
        return CarIcon.Builder(IconCompat.createWithBitmap(bitmap)).build()
    }

    /**
     * One letter drawn as a key: the glyph on a light rounded tile. The car host needs an
     * image on every grid item, and this is also what makes the letter picker look like a
     * keyboard rather than a list.
     */
    fun letterTile(letter: String, sizePx: Int = 160): CarIcon {
        val key = "letter|$letter|$sizePx"
        val bitmap = cache.get(key) ?: run {
            val created = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(created)
            val background = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE8EAED.toInt() }
            val radius = sizePx * 0.22f
            canvas.drawRoundRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), radius, radius, background)
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF1F1F1F.toInt()
                textSize = sizePx * 0.46f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val baseline = sizePx / 2f - (text.descent() + text.ascent()) / 2f
            canvas.drawText(letter, sizePx / 2f, baseline, text)
            cache.put(key, created)
            created
        }
        return CarIcon.Builder(IconCompat.createWithBitmap(bitmap)).build()
    }

    /**
     * A letter as a car icon: the glyph alone, white on a transparent background.
     *
     * The filled tile it replaces came out in his car as a blank pale square - the host tints an
     * icon image to its own theme colour, which flattens a drawn background and its dark letter
     * into one shape. A single-colour glyph on transparency survives that: tinted or not, the
     * letter's own shape is what the host draws.
     */
    fun glyphTile(text: String, sizePx: Int = 160): CarIcon {
        val key = "glyph|$text|$sizePx"
        val bitmap = cache.get(key) ?: run {
            val created = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(created)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = sizePx * 0.72f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val baseline = sizePx / 2f - (paint.descent() + paint.ascent()) / 2f
            canvas.drawText(text, sizePx / 2f, baseline, paint)
            cache.put(key, created)
            created
        }
        return CarIcon.Builder(IconCompat.createWithBitmap(bitmap)).build()
    }

    private fun initialsBitmap(seed: String, initials: String): Bitmap {
        val key = "$seed|$initials"
        cache.get(key)?.let { return it }
        val bitmap = Bitmap.createBitmap(SIZE_PX, SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val background = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paletteColor(seed) }
        canvas.drawCircle(SIZE_PX / 2f, SIZE_PX / 2f, SIZE_PX / 2f, background)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = SIZE_PX * 0.34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val baseline = SIZE_PX / 2f - (text.descent() + text.ascent()) / 2f
        canvas.drawText(initials.take(2), SIZE_PX / 2f, baseline, text)
        cache.put(key, bitmap)
        return bitmap
    }

    private fun paletteColor(seed: String): Int {
        val palette = intArrayOf(
            0xFF1A73E8.toInt(), 0xFF188038.toInt(), 0xFFD93025.toInt(), 0xFF9334E6.toInt(),
            0xFFE8710A.toInt(), 0xFF007B83.toInt(), 0xFFB80672.toInt(), 0xFF5F6368.toInt(),
        )
        if (seed.isEmpty()) return palette.last()
        return palette[abs(seed.hashCode()) % palette.size]
    }
}
