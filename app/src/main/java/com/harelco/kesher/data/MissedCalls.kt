package com.harelco.kesher.data

import android.provider.CallLog

/**
 * Contacts whose latest call was missed - the ones still owed a call back.
 * Takes the newest-first call log and returns contact ids.
 */
fun contactsWithUnreturnedMissedCall(calls: List<CallEntry>): Set<Long> {
    val answered = mutableSetOf<Long>()
    val missed = mutableSetOf<Long>()
    for (call in calls.sortedByDescending { it.date }) {
        val id = call.contactId ?: continue
        val isMissed = call.type == CallLog.Calls.MISSED_TYPE || call.type == CallLog.Calls.REJECTED_TYPE
        if (isMissed) {
            if (id !in answered) missed.add(id)
        } else {
            answered.add(id)
            missed.remove(id)
        }
    }
    return missed
}
