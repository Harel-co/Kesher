package com.harelco.kesher

import android.provider.CallLog
import com.harelco.kesher.data.CallEntry
import com.harelco.kesher.util.recentCalls
import com.harelco.kesher.util.statsOf
import org.junit.Assert.assertEquals
import org.junit.Test

class CallStatsTest {
    private fun call(type: Int, duration: Long, date: Long = 1_000L) = CallEntry(
        id = 1, number = "0501234567", normalized = "0501234567", cachedName = null,
        type = type, date = date, durationSec = duration, contactId = null,
    )

    @Test
    fun answeredAndMissedAreSeparated() {
        val stats = statsOf(
            listOf(
                call(CallLog.Calls.INCOMING_TYPE, 60),
                call(CallLog.Calls.OUTGOING_TYPE, 30),
                call(CallLog.Calls.MISSED_TYPE, 0),
                call(CallLog.Calls.REJECTED_TYPE, 0),
            ),
        )
        assertEquals(4, stats.calls)
        assertEquals(2, stats.answered)
        assertEquals(2, stats.missed)
        assertEquals(90L, stats.talkSeconds)
        assertEquals(1L, stats.talkMinutes)
    }

    @Test
    fun anEmptyLogAddsUpToNothing() {
        val stats = statsOf(emptyList())
        assertEquals(0, stats.calls)
        assertEquals(0, stats.answered)
        assertEquals(0, stats.missed)
        assertEquals(0L, stats.talkSeconds)
    }

    @Test
    fun aZeroLengthAnswerIsNotCountedAsAnswered() {
        val stats = statsOf(listOf(call(CallLog.Calls.OUTGOING_TYPE, 0)))
        assertEquals(1, stats.calls)
        assertEquals(0, stats.answered)
    }

    @Test
    fun recentCallsKeepsOnlyTheWindow() {
        val now = 10_000_000_000L
        val day = 24L * 60L * 60L * 1000L
        val calls = listOf(
            call(CallLog.Calls.INCOMING_TYPE, 10, now - 1 * day),
            call(CallLog.Calls.INCOMING_TYPE, 10, now - 6 * day),
            call(CallLog.Calls.INCOMING_TYPE, 10, now - 9 * day),
        )
        assertEquals(2, recentCalls(calls, now).size)
    }

    @Test
    fun voicemailAndBlockedAreNotAnsweredOrTalkTime() {
        val stats = statsOf(
            listOf(
                call(CallLog.Calls.INCOMING_TYPE, 60),
                call(CallLog.Calls.VOICEMAIL_TYPE, 25),
                call(CallLog.Calls.BLOCKED_TYPE, 10),
                call(CallLog.Calls.ANSWERED_EXTERNALLY_TYPE, 40),
            ),
        )
        assertEquals(1, stats.answered)
        assertEquals(60, stats.talkSeconds)
    }
}
