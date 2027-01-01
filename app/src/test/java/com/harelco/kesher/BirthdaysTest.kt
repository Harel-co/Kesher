package com.harelco.kesher

import com.harelco.kesher.data.Birthday
import com.harelco.kesher.util.daysUntilBirthday
import com.harelco.kesher.util.nextBirthday
import com.harelco.kesher.util.turningAge
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BirthdaysTest {
    @Test
    fun countsDaysToTheNextOne() {
        val today = LocalDate.of(2026, 12, 31)
        assertEquals(1, daysUntilBirthday(Birthday(1, 1), today))
        assertEquals(0, daysUntilBirthday(Birthday(12, 31), today))
        assertEquals(364, daysUntilBirthday(Birthday(12, 30), today))
    }

    @Test
    fun rollsToNextYearOnceTheDayHasPassed() {
        val today = LocalDate.of(2026, 6, 1)
        assertEquals(LocalDate.of(2027, 5, 30), nextBirthday(Birthday(5, 30, 1990), today))
    }

    @Test
    fun february29IsMarkedOnFebruary28InAPlainYear() {
        val today = LocalDate.of(2027, 1, 1)
        assertEquals(LocalDate.of(2027, 2, 28), nextBirthday(Birthday(2, 29, 1992), today))
    }

    @Test
    fun ageIsOnlyKnownWhenTheYearIs() {
        val today = LocalDate.of(2026, 1, 1)
        assertEquals(36, turningAge(Birthday(3, 2, 1990), today))
        assertNull(turningAge(Birthday(3, 2), today))
    }
}
