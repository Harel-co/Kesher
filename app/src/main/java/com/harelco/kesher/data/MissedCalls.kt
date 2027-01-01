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
        // A rejected call is one he declined on purpose, so nothing is owed: only a real miss counts.
        val isMissed = call.type == CallLog.Calls.MISSED_TYPE
        if (isMissed) {
            if (id !in answered) missed.add(id)
        } else if (call.durationSec > 0) {
            // Only a call that actually connected clears what he owes. A dial that never connected
            // (duration 0) is an attempt, not a call back, and used to wipe the badge anyway.
            answered.add(id)
            missed.remove(id)
        }
    }
    return missed
}
