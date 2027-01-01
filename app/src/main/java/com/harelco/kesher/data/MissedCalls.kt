package com.harelco.kesher.data

import android.provider.CallLog

/**
 * Contacts whose latest call was missed - the ones still owed a call back.
 * Takes the newest-first call log and returns contact ids.
 */
// A voicemail row has a duration, and a blocked call can too, but neither is him calling the
// person back: they used to clear the owed-call badge, which is how a voicemail made a missed
// call look returned.
private val NOT_A_CONVERSATION = setOf(
    CallLog.Calls.VOICEMAIL_TYPE,
    CallLog.Calls.BLOCKED_TYPE,
    CallLog.Calls.ANSWERED_EXTERNALLY_TYPE,
)

fun contactsWithUnreturnedMissedCall(calls: List<CallEntry>): Set<Long> {
    val answered = mutableSetOf<Long>()
    val missed = mutableSetOf<Long>()
    for (call in calls.sortedByDescending { it.date }) {
        val id = call.contactId ?: continue
        // A rejected call is one he declined on purpose, so nothing is owed: only a real miss counts.
        val isMissed = call.type == CallLog.Calls.MISSED_TYPE
        if (isMissed) {
            if (id !in answered) missed.add(id)
        } else if (call.durationSec > 0 && call.type !in NOT_A_CONVERSATION) {
            // Only a call that actually connected clears what he owes. A dial that never connected
            // (duration 0) is an attempt, not a call back, and used to wipe the badge anyway.
            answered.add(id)
            missed.remove(id)
        }
    }
    return missed
}
