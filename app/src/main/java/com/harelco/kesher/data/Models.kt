package com.harelco.kesher.data

import com.harelco.kesher.util.TextUtils

/** A phone number belonging to a contact. */
data class PhoneNumber(
    val number: String,
    val normalized: String,
    val label: String,
)

/**
 * A birthday as the address book stores it: month and day always, the year only when the contact
 * carries one. Read-only, like everything else here.
 */
data class Birthday(val month: Int, val day: Int, val year: Int? = null)

/** One contact from the device address book, with every number we could read. */
data class Contact(
    val id: Long,
    val lookupKey: String,
    val name: String,
    val photoUri: String?,
    val starred: Boolean,
    val numbers: List<PhoneNumber>,
    val birthday: Birthday? = null,
    val note: String? = null,
    /** The address book's nickname field. Shown on the card and matched by both search fields. */
    val nickname: String? = null,
) {
    val primaryNumber: String? get() = numbers.firstOrNull()?.number

    /** Every normalized number, used to match call log rows to this contact. */
    val normalizedNumbers: List<String> get() = numbers.map { it.normalized }

    val initials: String
        get() = TextUtils.initialsOf(name)
}

/** One row of the device call log. */
data class CallEntry(
    val id: Long,
    val number: String,
    val normalized: String,
    val cachedName: String?,
    val type: Int,
    val date: Long,
    val durationSec: Long,
    val contactId: Long?,
) {
    val displayName: String? get() = cachedName?.takeIf { it.isNotBlank() }
}
