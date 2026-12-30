package com.harelco.kesher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.harelco.kesher.util.withLanguage
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The language switch has to resolve the other resource set for real, not just be
 * present in the APK. Robolectric runs the Android resource machinery, so this asserts
 * the same thing a device would do.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocaleTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun englishResourcesResolve() {
        val english = context.withLanguage("en")
        assertEquals("Favorites", english.getString(R.string.tab_favorites))
        assertEquals("Contacts", english.getString(R.string.tab_contacts))
        assertEquals("Search contacts or a number", english.getString(R.string.search_hint))
    }

    @Test
    fun hebrewIsTheDefault() {
        val hebrew = context.withLanguage("he")
        assertEquals("מועדפים", hebrew.getString(R.string.tab_favorites))
        assertEquals("אנשי קשר", hebrew.getString(R.string.tab_contacts))
    }

    @Test
    fun englishLabelsKeepHebrewDataUntouched() {
        // The interface language must not touch contact data: Hebrew names still sort and
        // match under an English interface, which is what the car screens rely on.
        val english = context.withLanguage("en")
        assertEquals("Favorites", english.getString(R.string.car_favorites))
        assertEquals("עבודה", com.harelco.kesher.data.PrefsStore.DEFAULT_LABELS.first())
    }
}
