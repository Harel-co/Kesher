package com.harelco.kesher.data

/** A phone number belonging to a contact. */
data class PhoneNumber(
    val number: String,
    val normalized: String,
    val label: String,
)

/** One contact from the device address book, with every number we could read. */
data class Contact(
    val id: Long,
    val lookupKey: String,
    val name: String,
    val photoUri: String?,
    val starred: Boolean,
    val numbers: List<PhoneNumber>,
) {
    val primaryNumber: String? get() = numbers.firstOrNull()?.number

    /** Every normalized number, used to match call log rows to this contact. */
    val normalizedNumbers: List<String> get() = numbers.map { it.normalized }

    val initials: String
        get() {
            val parts = name.trim().split(' ').filter { it.isNotBlank() }
            return when {
                parts.isEmpty() -> "#"
                parts.size == 1 -> parts[0].take(1)
                else -> parts.first().take(1) + parts.last().take(1)
            }.uppercase()
        }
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
