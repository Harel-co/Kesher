package com.harelco.kesher.util

import com.harelco.kesher.data.Birthday
import java.time.LocalDate
import java.time.MonthDay

/**
 * When the next birthday falls, from a stored month and day.
 *
 * A 29 February birthday is marked on 28 February in a year that has no 29th, which is what a
 * person would do rather than skip the year. Pure date arithmetic, so it is unit-tested.
 */
fun nextBirthday(birthday: Birthday, today: LocalDate): LocalDate {
    val thisYear = resolve(birthday, today.year)
    return if (thisYear.isBefore(today)) resolve(birthday, today.year + 1) else thisYear
}

fun daysUntilBirthday(birthday: Birthday, today: LocalDate): Int =
    nextBirthday(birthday, today).toEpochDay().toInt() - today.toEpochDay().toInt()

/** The age this person turns on their next birthday, or null when the year is not known. */
fun turningAge(birthday: Birthday, today: LocalDate): Int? {
    val year = birthday.year ?: return null
    return nextBirthday(birthday, today).year - year
}

private fun resolve(birthday: Birthday, year: Int): LocalDate {
    val monthDay = MonthDay.of(birthday.month, birthday.day)
    val candidate = monthDay.atYear(year)
    // MonthDay.atYear maps 29 February onto 28 February in a non-leap year already; keep the
    // explicit guard so the intent survives a change of implementation.
    return if (birthday.month == 2 && birthday.day == 29 && !java.time.Year.isLeap(year.toLong())) {
        LocalDate.of(year, 2, 28)
    } else {
        candidate
    }
}
