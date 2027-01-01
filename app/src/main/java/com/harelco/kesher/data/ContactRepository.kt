package com.harelco.kesher.data

import android.content.Context
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import com.harelco.kesher.R
import com.harelco.kesher.util.TextUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads the device address book. The app is a viewer over the system contact store:
 * nothing here writes to it, so edits he makes in Google Contacts show up on the next load.
 */
class ContactRepository(private val context: Context) {

    suspend fun load(): List<Contact> = withContext(Dispatchers.IO) { query() }

    private fun query(): List<Contact> {
        val projection = arrayOf(
            Phone.CONTACT_ID,
            Phone.LOOKUP_KEY,
            Phone.DISPLAY_NAME_PRIMARY,
            Phone.NUMBER,
            Phone.NORMALIZED_NUMBER,
            Phone.TYPE,
            Phone.LABEL,
            Phone.PHOTO_URI,
            Phone.STARRED,
        )
        val byId = LinkedHashMap<Long, ContactBuilder>()
        try {
            context.contentResolver.query(
                Phone.CONTENT_URI,
                projection,
                null,
                null,
                // The number the phone treats as primary comes first, so `primaryNumber` - what a
                // tile tap, a shortcut and the card's call button use - is the number he would
                // expect rather than whichever row the provider happened to return first.
                "${Phone.IS_PRIMARY} DESC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(Phone.CONTACT_ID)
                val keyIdx = cursor.getColumnIndexOrThrow(Phone.LOOKUP_KEY)
                val nameIdx = cursor.getColumnIndexOrThrow(Phone.DISPLAY_NAME_PRIMARY)
                val numberIdx = cursor.getColumnIndexOrThrow(Phone.NUMBER)
                val normalizedIdx = cursor.getColumnIndexOrThrow(Phone.NORMALIZED_NUMBER)
                val typeIdx = cursor.getColumnIndexOrThrow(Phone.TYPE)
                val labelIdx = cursor.getColumnIndexOrThrow(Phone.LABEL)
                val photoIdx = cursor.getColumnIndexOrThrow(Phone.PHOTO_URI)
                val starredIdx = cursor.getColumnIndexOrThrow(Phone.STARRED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    // An empty number row would show up as a blank line in the list, so skip it.
                    val number = cursor.getString(numberIdx)?.trim().orEmpty()
                    if (number.isEmpty()) continue
                    val rawNormalized = cursor.getString(normalizedIdx) ?: number
                    val builder = byId.getOrPut(id) {
                        // Direction marks and zero-width characters are stripped here: a name made
                        // only of them used to render an empty row. Fall back to the number, which
                        // is what Google Contacts shows for a contact with no name.
                        val displayName = TextUtils.sanitizeName(cursor.getString(nameIdx) ?: "")
                        ContactBuilder(
                            id = id,
                            lookupKey = cursor.getString(keyIdx) ?: id.toString(),
                            name = displayName.ifEmpty { number },
                            photoUri = cursor.getString(photoIdx),
                            starred = cursor.getInt(starredIdx) == 1,
                        )
                    }
                    builder.numbers.add(
                        PhoneNumber(
                            number = number,
                            normalized = TextUtils.normalizeNumber(rawNormalized),
                            label = typeLabel(cursor.getInt(typeIdx), cursor.getString(labelIdx)),
                        )
                    )
                }
            }
        } catch (e: SecurityException) {
            return emptyList()
        }
        readExtras(byId)
        return byId.values
            .map { it.build() }
            .filter { it.name.isNotBlank() && it.numbers.isNotEmpty() }
            .sortedWith { a, b -> TextUtils.compareNames(a.name, b.name) }
    }

    /**
     * Birthdays and notes live in the data table, one row per fact, not in the phone rows the
     * rest of this class reads. One pass over the two mime types fills both, keyed by contact id;
     * anything unreadable is simply left empty rather than failing the whole load.
     */
    private fun readExtras(byId: Map<Long, ContactBuilder>) {
        if (byId.isEmpty()) return
        val projection = arrayOf(
            ContactsContract.Data.CONTACT_ID,
            ContactsContract.Data.MIMETYPE,
            ContactsContract.Data.DATA1,
            ContactsContract.Data.DATA2,
        )
        val selection = "${ContactsContract.Data.MIMETYPE} IN (?, ?, ?)"
        val args = arrayOf(
            ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Nickname.CONTENT_ITEM_TYPE,
        )
        try {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                projection,
                selection,
                args,
                null,
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data.CONTACT_ID)
                val mimeIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data.MIMETYPE)
                val dataIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA1)
                val typeIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA2)
                while (cursor.moveToNext()) {
                    val builder = byId[cursor.getLong(idIdx)] ?: continue
                    val mime = cursor.getString(mimeIdx)
                    val value = cursor.getString(dataIdx)?.trim().orEmpty()
                    if (value.isEmpty()) continue
                    when (mime) {
                        ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE -> {
                            if (cursor.getInt(typeIdx) != ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY) continue
                            if (builder.birthday == null) builder.birthday = parseBirthday(value)
                        }
                        ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE -> {
                            // A merged contact can carry several notes; keeping only the first lost
                            // the rest silently. They are joined in the order the provider returns.
                            builder.note = builder.note?.let { it + "\n" + value } ?: value
                        }
                        ContactsContract.CommonDataKinds.Nickname.CONTENT_ITEM_TYPE -> {
                            if (builder.nickname == null) builder.nickname = TextUtils.sanitizeName(value)
                        }
                    }
                }
            }
        } catch (e: SecurityException) {
            // No notes or events readable: the card simply has no birthday and no note.
        } catch (e: IllegalArgumentException) {
            // A provider that does not know one of the mime types. Same outcome.
        }
    }

    private fun typeLabel(type: Int, custom: String?): String = when (type) {
        Phone.TYPE_MOBILE -> context.getString(R.string.phone_type_mobile)
        Phone.TYPE_HOME -> context.getString(R.string.phone_type_home)
        Phone.TYPE_WORK -> context.getString(R.string.phone_type_work)
        Phone.TYPE_FAX_WORK, Phone.TYPE_FAX_HOME -> context.getString(R.string.phone_type_fax)
        Phone.TYPE_MAIN -> context.getString(R.string.phone_type_main)
        Phone.TYPE_OTHER -> context.getString(R.string.phone_type_other)
        Phone.TYPE_CUSTOM -> custom ?: context.getString(R.string.phone_type_other)
        else -> context.getString(R.string.phone_type_other)
    }

    /** "1990-05-12", "1990-05-12T00:00:00" and "--05-12" are the shapes seen in the wild. */
    internal fun parseBirthday(raw: String): Birthday? {
        val datePart = raw.substringBefore('T').trim()
        if (datePart.isEmpty()) return null
        // Google Contacts writes a birthday without a year as "--MM-DD", which splits into four
        // pieces with two empty ones in front; reading positions 1 and 2 from that found nothing,
        // so every year-less birthday - the common case - silently never showed. Take the last two
        // numbers as month and day, and a real year when one is in front of them.
        val numbers = datePart.split('-').filter { it.isNotEmpty() }
        if (numbers.size < 2) return null
        val month = numbers[numbers.size - 2].toIntOrNull() ?: return null
        val day = numbers[numbers.size - 1].toIntOrNull() ?: return null
        val year = if (numbers.size >= 3) numbers[0].toIntOrNull()?.takeIf { it in 1..9999 } else null
        if (numbers.size >= 3 && year == null) return null
        // Feb 30 passes a 1..31 check and then throws inside MonthDay.of while the card composes,
        // which is a crash from address-book data. Reject it here instead.
        runCatching { java.time.MonthDay.of(month, day) }.getOrElse { return null }
        return Birthday(month, day, year)
    }

    private class ContactBuilder(
        val id: Long,
        val lookupKey: String,
        val name: String,
        val photoUri: String?,
        val starred: Boolean,
    ) {
        val numbers = mutableListOf<PhoneNumber>()
        var birthday: Birthday? = null
        var note: String? = null
        var nickname: String? = null

        fun build() = Contact(
            id = id,
            lookupKey = lookupKey,
            name = name,
            photoUri = photoUri,
            starred = starred,
            numbers = numbers.distinctBy { it.normalized },
            birthday = birthday,
            note = note,
            nickname = nickname,
        )
    }
}
