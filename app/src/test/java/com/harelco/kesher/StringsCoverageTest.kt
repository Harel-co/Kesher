package com.harelco.kesher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.harelco.kesher.util.withLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The English side of the interface, checked where it can actually be checked.
 *
 * The screenshot harness draws strings in the app's default language whatever frame the test asks
 * for, so a render named "English" proves nothing about translation. These tests do: every string
 * the Hebrew file carries exists in the English file, and the language switch really returns
 * English text at runtime.
 */
@RunWith(RobolectricTestRunner::class)
class StringsCoverageTest {

    private fun keysOf(file: String): Set<String> {
        val text = java.io.File("src/main/res/$file").readText()
        return Regex("<string name=\"([^\"]+)\"").findAll(text).map { it.groupValues[1] }.toSet()
    }

    @Test
    fun everyHebrewStringHasAnEnglishOne() {
        val hebrew = keysOf("values/strings.xml")
        val english = keysOf("values-en/strings.xml")
        val missing = hebrew - english
        assertTrue("missing from values-en: ${missing.sorted()}", missing.isEmpty())
    }

    @Test
    fun everyEnglishStringHasAHebrewOne() {
        val hebrew = keysOf("values/strings.xml")
        val english = keysOf("values-en/strings.xml")
        val missing = english - hebrew
        assertTrue("missing from values: ${missing.sorted()}", missing.isEmpty())
    }

    @Test
    fun theLanguageSwitchReturnsThatLanguage() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val english = context.withLanguage("en").getString(R.string.settings_title)
        val hebrew = context.withLanguage("he").getString(R.string.settings_title)
        assertEquals("Settings", english)
        assertEquals("הגדרות", hebrew)
    }
}
