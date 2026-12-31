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

    @Test
    fun bothLanguagesCarryTheSameStrings() {
        // A string that exists in only one file silently falls back to the other language, which
        // is how Hebrew labels used to appear in the English interface. Keep the two in step.
        val hebrew = stringKeys("values/strings.xml")
        val english = stringKeys("values-en/strings.xml")
        assertEquals(emptySet<String>(), hebrew - english)
        assertEquals(emptySet<String>(), english - hebrew)
    }

    @Test
    fun englishStringsContainNoHebrew() {
        val hebrewRange = Regex("[\\u0590-\\u05FF]")
        // A language is offered in its own language ("עברית" stays Hebrew in the English
        // interface), so the language-name keys are the one allowed exception.
        val offenders = stringValues("values-en/strings.xml")
            .filter { (key, _) -> key != "settings_language" && !key.startsWith("language_") }
            .filter { (_, value) -> hebrewRange.containsMatchIn(value) }
            .map { (key, _) -> key }
        assertEquals(emptyList<String>(), offenders)
    }

    private fun resFile(relative: String): java.io.File {
        val candidates = listOf(java.io.File("src/main/res/$relative"), java.io.File("app/src/main/res/$relative"))
        return candidates.firstOrNull { it.exists() }
            ?: error("could not find $relative from ${java.io.File(".").absolutePath}")
    }

    private fun stringKeys(relative: String): Set<String> =
        stringValues(relative).map { (key, _) -> key }.toSet()

    private fun stringValues(relative: String): List<Pair<String, String>> {
        val text = resFile(relative).readText()
        return Regex("<string name=\"([^\"]+)\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .findAll(text)
            .map { it.groupValues[1] to it.groupValues[2] }
            .toList()
    }
}
