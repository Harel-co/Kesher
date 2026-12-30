package com.harelco.kesher.data

import android.content.Context
import android.provider.CallLog
import com.harelco.kesher.util.TextUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads the system call log and ties each row to a contact when the numbers match. */
class CallLogRepository(private val context: Context) {

    suspend fun load(contacts: List<Contact>, limit: Int = 400): List<CallEntry> =
        withContext(Dispatchers.IO) { query(contacts, limit) }

    private fun query(contacts: List<Contact>, limit: Int): List<CallEntry> {
        val byNumber = HashMap<String, Long>()
        for (contact in contacts) {
            for (normalized in contact.normalizedNumbers) {
                if (normalized.isNotBlank()) byNumber[normalized] = contact.id
                val tail = TextUtils.tailKey(normalized)
                if (tail.length == 7) byNumber.putIfAbsent(tail, contact.id)
            }
        }

        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION,
        )
        val out = ArrayList<CallEntry>(limit)
        try {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CallLog.Calls._ID)
                val numberIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
                val nameIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)
                val typeIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DATE)
                val durationIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION)
                while (cursor.moveToNext() && out.size < limit) {
                    val number = cursor.getString(numberIdx) ?: ""
                    if (number.isBlank()) continue
                    val normalized = TextUtils.normalizeNumber(number)
                    val contactId = byNumber[normalized] ?: byNumber[TextUtils.tailKey(normalized)]
                    out.add(
                        CallEntry(
                            id = cursor.getLong(idIdx),
                            number = number,
                            normalized = normalized,
                            cachedName = cursor.getString(nameIdx),
                            type = cursor.getInt(typeIdx),
                            date = cursor.getLong(dateIdx),
                            durationSec = cursor.getLong(durationIdx),
                            contactId = contactId,
                        )
                    )
                }
            }
        } catch (e: SecurityException) {
            return emptyList()
        }
        return out
    }
}
