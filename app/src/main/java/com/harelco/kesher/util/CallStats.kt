package com.harelco.kesher.util

import android.provider.CallLog
import com.harelco.kesher.data.CallEntry

/**
 * What a list of calls adds up to.
 *
 * Pure arithmetic over [CallEntry] with no Android call of its own, so the numbers can be tested
 * without a device and the same function serves the contact card and the recents summary.
 */
data class CallStats(
    val calls: Int,
    val answered: Int,
    val missed: Int,
    val talkSeconds: Long,
) {
    val talkMinutes: Long get() = talkSeconds / 60
}

fun statsOf(calls: List<CallEntry>): CallStats {
    var answered = 0
    var missed = 0
    var talk = 0L
    for (call in calls) {
        when (call.type) {
            // A rejected call is one he refused: it counts as not answered, the same as a miss.
            CallLog.Calls.MISSED_TYPE, CallLog.Calls.REJECTED_TYPE -> missed++
            else -> if (call.durationSec > 0) {
                answered++
                // Talk time is time spent talking. Adding every row's duration counted voicemail
                // and blocked-call rows as conversation, which inflated the minutes.
                talk += call.durationSec
            }
        }
    }
    return CallStats(calls = calls.size, answered = answered, missed = missed, talkSeconds = talk)
}

/** The calls in the last [days] days, for the recents summary. */
fun recentCalls(calls: List<CallEntry>, nowMillis: Long, days: Int = 7): List<CallEntry> {
    val from = nowMillis - days.toLong() * 24L * 60L * 60L * 1000L
    return calls.filter { it.date in from..nowMillis }
}
