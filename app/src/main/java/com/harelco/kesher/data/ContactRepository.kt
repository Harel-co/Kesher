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
                null,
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
        return byId.values
            .map { it.build() }
            .filter { it.name.isNotBlank() && it.numbers.isNotEmpty() }
            .sortedWith { a, b -> TextUtils.compareNames(a.name, b.name) }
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

    private class ContactBuilder(
        val id: Long,
        val lookupKey: String,
        val name: String,
        val photoUri: String?,
        val starred: Boolean,
    ) {
        val numbers = mutableListOf<PhoneNumber>()

        fun build() = Contact(
            id = id,
            lookupKey = lookupKey,
            name = name,
            photoUri = photoUri,
            starred = starred,
            numbers = numbers.distinctBy { it.normalized },
        )
    }
}
