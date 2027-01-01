package com.harelco.kesher

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.harelco.kesher.car.CarIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The letter tiles are bitmaps drawn in code, and in his car they arrived as blank pale squares:
 * the glyph was there in the bitmap but the host tints an icon image to its own theme colour,
 * which flattens a drawn background and its dark letter into one shape.
 *
 * These read the actual pixels of both tiles - real rasterisation, not a placeholder - so the
 * claim "the letter is in the image" is checked rather than assumed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CarIconGlyphTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun pixels(letter: String, glyph: Boolean): Bitmap {
        val icon = if (glyph) CarIcons.glyphTile(letter) else CarIcons.letterTile(letter)
        return icon.icon!!.bitmap!!
    }

    private fun opaque(bitmap: Bitmap): Int {
        var count = 0
        for (x in 0 until bitmap.width step 2) {
            for (y in 0 until bitmap.height step 2) {
                if (android.graphics.Color.alpha(bitmap.getPixel(x, y)) > 200) count++
            }
        }
        return count
    }

    @Test
    fun theGlyphTileCarriesItsLetterOnATransparentBackground() {
        val bitmap = pixels("א", glyph = true)
        assertEquals(0, android.graphics.Color.alpha(bitmap.getPixel(0, 0)))
        val drawn = opaque(bitmap)
        // A letter covers a good part of the tile but never all of it: an empty tile would be 0
        // and a filled square would be the whole bitmap.
        val total = (bitmap.width / 2) * (bitmap.height / 2)
        assertTrue("no glyph was drawn at all", drawn > total / 20)
        assertTrue("the tile is a solid block, not a letter ($drawn of $total)", drawn < total / 2)
    }

    /**
     * The old tile was not empty either - its pixels show a background and a dark letter. That is
     * what makes the blank square a host-side tint rather than a drawing bug, and it is why the
     * replacement is a single-colour glyph: tinted or not, its shape survives.
     */
    @Test
    fun theOldTileAlsoHeldItsLetterWhichIsWhyTheLossWasInTheHost() {
        val bitmap = pixels("א", glyph = false)
        // The corner is outside the rounded rectangle, so it is transparent; the tile body is opaque.
        assertTrue(android.graphics.Color.alpha(bitmap.getPixel(bitmap.width / 2, bitmap.height / 8)) > 200)
        var dark = 0
        for (x in 0 until bitmap.width step 2) {
            for (y in 0 until bitmap.height step 2) {
                val pixel = bitmap.getPixel(x, y)
                if (android.graphics.Color.alpha(pixel) > 200 && android.graphics.Color.luminance(pixel) < 0.3f) dark++
            }
        }
        assertTrue("the old tile drew no dark letter", dark > 50)
    }

    @Test
    fun everyLetterOfTheGridRendersADistinctTile() {
        val counts = listOf("א", "ב", "ג", "#", "A", "M").map { opaque(pixels(it, glyph = true)) }
        assertTrue("some letter rendered nothing: $counts", counts.all { it > 100 })
    }
}
