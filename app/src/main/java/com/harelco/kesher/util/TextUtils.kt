package com.harelco.kesher.util

import java.text.Collator
import java.util.Locale

/**
 * Text matching rules for a Hebrew + English address book.
 *
 * Hebrew needs three things the platform does not hand us for free: final letters
 * folded to their regular form (so "ך" matches "כ"), niqqud removed, and a
 * Hebrew-aware sort order.
 */
object TextUtils {

    private val niqqud = Regex("[\\u0591-\\u05C7]")

    /**
     * Apostrophe-like marks and both Hebrew quote marks. A name written "ג'סיקה", "ג׳סיקה" or
     * "גסיקה" is the same name to a person typing, so they fold to the same string and any
     * spelling finds the contact. Gershayim (״, as in ראש״ל) is folded with them: leaving one
     * quote mark in place is the inconsistency that makes a search feel broken.
     */
    private val quoteMarks = Regex("[\\u0027\\u0060\\u00B4\\u0022\\u2018\\u2019\\u201B\\u02BC\\u05F3\\u05F4]")

    /** Lowercased, niqqud-free, final-letter-folded form used for matching and sorting. */
    fun fold(input: String): String {
        val stripped = quoteMarks.replace(niqqud.replace(input, ""), "").lowercase(Locale.ROOT)
        val out = StringBuilder(stripped.length)
        for (ch in stripped) {
            out.append(
                when (ch) {
                    'ך' -> 'כ'
                    'ם' -> 'מ'
                    'ן' -> 'נ'
                    'ף' -> 'פ'
                    'ץ' -> 'צ'
                    else -> ch
                }
            )
        }
        return out.toString().trim()
    }

    /** Digits only, with an Israeli country prefix rewritten to the local 0 form. */
    fun normalizeNumber(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.startsWith("00972") -> "0" + digits.removePrefix("00972")
            digits.startsWith("972") && digits.length > 9 -> "0" + digits.removePrefix("972")
            else -> digits
        }
    }

    /**
     * The digits WhatsApp needs: international, no plus. A number stored the local way
     * ("050-123-4567") has to become 972501234567 or wa.me opens nothing.
     */
    fun toInternationalDigits(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.startsWith("00972") -> "972" + digits.removePrefix("00972")
            // "972" followed by a local leading zero ("9720501234567") is the same number typed
            // with both forms mixed; passing it through unchanged opened wa.me on nothing.
            digits.startsWith("9720") -> "972" + digits.removePrefix("9720")
            digits.startsWith("972") -> digits
            // A foreign number stored the international-prefix way ("0044..."): the "00" is not
            // part of the number.
            digits.startsWith("00") -> digits.removePrefix("00")
            digits.startsWith("0") -> "972" + digits.removePrefix("0")
            else -> digits
        }
    }

    /** Last 7 digits: a forgiving key for matching numbers typed with different prefixes. */
    fun tailKey(raw: String): String = normalizeNumber(raw).takeLast(7)

    fun startsWithLetter(name: String, letter: String): Boolean {
        val folded = fold(name)
        val target = fold(letter)
        return folded.isNotEmpty() && target.isNotEmpty() && folded.first() == target.first()
    }

    /** True when every whitespace-separated token of [query] appears somewhere in [name]. */
    fun nameMatches(name: String, query: String): Boolean {
        val q = fold(query)
        if (q.isEmpty()) return true
        val n = fold(name)
        return q.split(' ').filter { it.isNotBlank() }.all { n.contains(it) }
    }

    fun numberMatches(number: String, query: String): Boolean {
        val digits = query.filter { it.isDigit() }
        if (digits.isEmpty()) return false
        return normalizeNumber(number).contains(digits)
    }

    /** Latin letters offered by the letter index. */
    val latinLetters: List<String> = ('A'..'Z').map { it.toString() }

    /** Hebrew alphabet without final forms, the set offered by the letter index. */
    val hebrewLetters: List<String> = listOf(
        "א", "ב", "ג", "ד", "ה", "ו", "ז", "ח", "ט", "י", "כ", "ל", "מ",
        "נ", "ס", "ע", "פ", "צ", "ק", "ר", "ש", "ת",
    )

    /** Which letters actually have contacts, so the index never shows a dead letter. */
    fun lettersWithMatches(names: List<String>, letters: List<String>): List<String> =
        letters.filter { letter -> names.any { startsWithLetter(it, letter) } }

    /** Direction marks and zero-width characters that render as nothing on screen. */
    private val invisible = Regex("[\\u061C\\u200B-\\u200F\\u202A-\\u202E\\u2060-\\u2069\\uFEFF]")

    /**
     * A name with direction marks and zero-width characters stripped, so a row can never
     * come out looking empty. A name that is only marks comes back blank, and the caller
     * falls back to the number.
     */
    fun sanitizeName(raw: String): String = invisible.replace(raw, "").trim()

    /**
     * Up to two initials taken from real letters or digits. A name like "(פרחים)" used to
     * yield "(" and an avatar that looked blank; this always lands on something visible.
     */
    fun initialsOf(name: String): String {
        fun first(value: String): String =
            value.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString().orEmpty()
        val parts = sanitizeName(name).split(' ').filter { part -> part.any { it.isLetterOrDigit() } }
        return when {
            parts.isEmpty() -> "#"
            parts.size == 1 -> first(parts[0]).ifEmpty { "#" }
            else -> (first(parts.first()) + first(parts.last())).ifEmpty { "#" }
        }
    }

    /**
     * A Collator is not thread-safe, and sorting happens on IO threads (the phone list and the
     * car's own loader can overlap), so each thread gets its own instance.
     */
    private val collators: ThreadLocal<Collator> = ThreadLocal.withInitial {
        Collator.getInstance(Locale("he", "IL")).apply { strength = Collator.PRIMARY }
    }

    fun compareNames(a: String, b: String): Int = collators.get()!!.compare(a, b)

    /** Digit a character maps to on a 9-key pad, for the dial pad's live contact filter. */
    fun digitFor(ch: Char): Char? = when (ch.lowercaseChar()) {
        in 'a'..'c' -> '2'
        in 'd'..'f' -> '3'
        in 'g'..'i' -> '4'
        in 'j'..'l' -> '5'
        in 'm'..'o' -> '6'
        in 'p'..'s' -> '7'
        in 't'..'v' -> '8'
        in 'w'..'z' -> '9'
        'א', 'ב', 'ג' -> '2'
        'ד', 'ה', 'ו' -> '3'
        'ז', 'ח', 'ט' -> '4'
        'י', 'כ', 'ל', 'מ' -> '5'
        'נ', 'ס', 'ע', 'פ' -> '6'
        'צ', 'ק', 'ר', 'ש' -> '7'
        'ת' -> '8'
        else -> null
    }

    /** T9 form of a name, spaces and unmapped characters dropped. */
    fun t9(name: String): String = buildString {
        for (ch in fold(name)) {
            val digit = digitFor(ch)
            if (digit != null) append(digit)
        }
    }
}
