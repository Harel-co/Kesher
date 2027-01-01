package com.harelco.kesher

import com.harelco.kesher.util.TextUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

/** Names and numbers coming out of a real address book, which is messier than the fixtures. */
class TextUtilsTest {

    /**
     * A quote mark inside a name is a spelling of the same name, not a different one: he types
     * גסיקה and expects to find ג׳סיקה, and the same for O'Brien. Both Hebrew quote marks fold,
     * gershayim included, because leaving one in place is what makes a search feel broken.
     */
    /**
     * WhatsApp wants international digits with no plus. The mixed "972" + local leading zero form
     * used to pass through unchanged, which opened wa.me on a number that does not exist.
     */
    @Test
    fun whatsAppDigitsSurviveEveryPrefixForm() {
        assertEquals("972501234567", TextUtils.toInternationalDigits("050-123-4567"))
        assertEquals("972501234567", TextUtils.toInternationalDigits("+972 50-123-4567"))
        assertEquals("972501234567", TextUtils.toInternationalDigits("00972 50-123-4567"))
        assertEquals("972501234567", TextUtils.toInternationalDigits("9720501234567"))
        assertEquals("442071234567", TextUtils.toInternationalDigits("0044 20 7123 4567"))
    }

    @Test
    fun apostrophesAndHebrewQuotesFoldAway() {
        val target = TextUtils.fold("גסיקה")
        assertEquals(target, TextUtils.fold("ג'סיקה"))
        assertEquals(target, TextUtils.fold("ג׳סיקה"))
        assertEquals(target, TextUtils.fold("ג`סיקה"))
        assertEquals(TextUtils.fold("ראשל"), TextUtils.fold("ראש\u05F4ל"))
        assertEquals(TextUtils.fold("ראשל"), TextUtils.fold("ראש\"ל"))
        assertEquals(TextUtils.fold("obrien"), TextUtils.fold("O'Brien"))
        assertTrue(TextUtils.nameMatches("ג׳סיקה כהן", "גסיקה"))
    }

    @Test
    fun aNameMadeOnlyOfDirectionMarksSanitizesToBlank() {
        // This is what produced an empty row on his device: the name held only U+200F.
        assertEquals("", TextUtils.sanitizeName("\u200F"))
        assertEquals("", TextUtils.sanitizeName("  \u200F\u200E "))
    }

    @Test
    fun aNameWithPunctuationAndMarksKeepsItsLetters() {
        assertEquals("(פרחים)", TextUtils.sanitizeName("(\u200Fפרחים)"))
    }

    @Test
    fun initialsSkipPunctuationInsteadOfRenderingNothing() {
        assertEquals("פ", TextUtils.initialsOf("(פרחים)"))
        assertEquals("דכ", TextUtils.initialsOf("דנה כהן"))
        assertEquals("MD", TextUtils.initialsOf("Maya Ben David"))
    }

    @Test
    fun initialsAreNeverBlank() {
        assertEquals("#", TextUtils.initialsOf(""))
        assertEquals("#", TextUtils.initialsOf("\u200F"))
        assertEquals("#", TextUtils.initialsOf("()"))
    }

    @Test
    fun serviceNumbersLikeStarTwentyFiveGoToTheHashSection() {
        val first = TextUtils.fold("*25 הבידור").first()
        assertFalse("a service number must not claim a letter", first.isLetter())
    }

    @Test
    fun aPhoneNumberNameStillSortsAndSearches() {
        assertEquals("0521234567", TextUtils.normalizeNumber("+972 52-123-4567"))
        assertEquals("0521234567", TextUtils.normalizeNumber("00972 52 123 4567"))
    }

    @Test
    fun whatsappGetsAnInternationalNumber() {
        assertEquals("972501234567", TextUtils.toInternationalDigits("050-123-4567"))
        assertEquals("972501234567", TextUtils.toInternationalDigits("+972 50 123 4567"))
        assertEquals("972501234567", TextUtils.toInternationalDigits("00972501234567"))
        assertEquals("972501234567", TextUtils.toInternationalDigits("972501234567"))
        // a foreign number is left exactly as it is
        assertEquals("14155552671", TextUtils.toInternationalDigits("+1 415 555 2671"))
    }

    /**
     * A name or number with a newline would start a new vCard property in the shared card, and a
     * bare ; or , splits a structured field. Both are escaped.
     */
    @Test
    fun vcardEscapingStopsPropertyInjection() {
        assertEquals("Cohen\\; the boss", com.harelco.kesher.util.ContactActions.vcardValue("Cohen; the boss"))
        assertEquals("a\\nb", com.harelco.kesher.util.ContactActions.vcardValue("a\nb"))
        assertEquals("C:\\\\path", com.harelco.kesher.util.ContactActions.vcardValue("C:\\path"))
    }
}
