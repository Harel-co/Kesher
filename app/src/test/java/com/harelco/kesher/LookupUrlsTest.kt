package com.harelco.kesher

import com.harelco.kesher.util.ContactActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The three routes behind the lookup popup, checked as URLs rather than by opening apps.
 *
 * Telegram has no deep link into a bot with a message (`t.me/<bot>?text` does not exist), so the
 * share URL is the only way to hand a number to one; WhatsApp's equivalent is wa.me with text.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LookupUrlsTest {

    @Test
    fun googleSearchCarriesTheNumber() {
        assertEquals("https://www.google.com/search?q=052-1234567", ContactActions.googleSearchUrl("052-1234567"))
    }

    @Test
    fun telegramUsesItsShareUrlWithTheNumberAsText() {
        val url = ContactActions.telegramShareUrl("052-1234567")
        assertTrue(url.startsWith("https://t.me/share/url?url="))
        assertTrue("the text parameter must carry the number: $url", url.contains("&text=052-1234567"))
        assertTrue("the url parameter carries the search link", url.contains("google.com%2Fsearch"))
    }

    @Test
    fun whatsAppUsesWaMeWithTheNumberAsText() {
        assertEquals("https://wa.me/?text=052-1234567", ContactActions.whatsAppShareUrl("052-1234567"))
    }

    @Test
    fun anInternationalNumberSurvivesEncoding() {
        // A leading "+" must not come back as a space, which is what an unencoded URL does.
        val url = ContactActions.whatsAppShareUrl("+972 54-541-4786")
        assertEquals("https://wa.me/?text=%2B972%2054-541-4786", url)
        assertTrue(ContactActions.telegramShareUrl("+972 54-541-4786").contains("%2B972"))
    }
}
