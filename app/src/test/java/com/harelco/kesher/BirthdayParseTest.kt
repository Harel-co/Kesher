package com.harelco.kesher

import androidx.test.core.app.ApplicationProvider
import com.harelco.kesher.data.Birthday
import com.harelco.kesher.data.ContactRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The address book's birthday formats, parsed from the raw field.
 *
 * The year-less form ("--05-12", what Google Contacts writes when no year is set) used to parse as
 * nothing at all, so the commonest kind of birthday never showed on the card. The invalid-date case
 * is the other half: Feb 30 passes a 1..31 check and then throws inside MonthDay.of while the card
 * composes, which is a crash from address-book data.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BirthdayParseTest {

    private val repository = ContactRepository(ApplicationProvider.getApplicationContext())

    @Test
    fun aBirthdayWithoutAYearParses() {
        assertEquals(Birthday(5, 12, null), repository.parseBirthday("--05-12"))
    }

    @Test
    fun aBirthdayWithAYearParses() {
        assertEquals(Birthday(12, 31, 1990), repository.parseBirthday("1990-12-31"))
    }

    @Test
    fun theTimePartOfTheFieldIsIgnored() {
        assertEquals(Birthday(5, 12, 1990), repository.parseBirthday("1990-05-12T00:00:00.000Z"))
    }

    @Test
    fun aDayThatDoesNotExistIsRejectedInsteadOfCrashingTheCard() {
        assertNull(repository.parseBirthday("2024-02-30"))
        assertNull(repository.parseBirthday("--04-31"))
        assertNull(repository.parseBirthday("2024-13-01"))
    }

    @Test
    fun nonsenseIsRejected() {
        assertNull(repository.parseBirthday(""))
        assertNull(repository.parseBirthday("not a date"))
        assertNull(repository.parseBirthday("--"))
    }
}
