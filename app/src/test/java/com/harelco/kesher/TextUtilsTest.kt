package com.harelco.kesher

import com.harelco.kesher.util.TextUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Names and numbers coming out of a real address book, which is messier than the fixtures. */
class TextUtilsTest {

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
}
