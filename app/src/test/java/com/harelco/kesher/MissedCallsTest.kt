package com.harelco.kesher

import android.provider.CallLog
import com.harelco.kesher.data.CallEntry
import com.harelco.kesher.data.contactsWithUnreturnedMissedCall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MissedCallsTest {

    private fun call(contactId: Long?, type: Int, at: Long, duration: Long = 60L) =
        CallEntry(at, "050", "050", null, type, at, duration, contactId)

    @Test
    fun aMissedCallMarksTheContact() {
        val ids = contactsWithUnreturnedMissedCall(listOf(call(7, CallLog.Calls.MISSED_TYPE, 100)))
        assertEquals(setOf(7L), ids)
    }

    @Test
    fun callingBackClearsTheMark() {
        val ids = contactsWithUnreturnedMissedCall(
            listOf(
                call(7, CallLog.Calls.OUTGOING_TYPE, 200),
                call(7, CallLog.Calls.MISSED_TYPE, 100),
            )
        )
        assertTrue(ids.isEmpty())
    }

    /**
     * A dial that never connected is an attempt, not a call back: it used to wipe the badge even
     * though he still owes the person a call.
     */
    @Test
    fun anAttemptThatNeverConnectedDoesNotClearTheMark() {
        val ids = contactsWithUnreturnedMissedCall(
            listOf(
                call(7, CallLog.Calls.OUTGOING_TYPE, 200, duration = 0L),
                call(7, CallLog.Calls.MISSED_TYPE, 100),
            )
        )
        assertEquals(setOf(7L), ids)
    }

    @Test
    fun anOlderMissedCallStillCountsWhenNothingFollowed() {
        val ids = contactsWithUnreturnedMissedCall(
            listOf(
                call(9, CallLog.Calls.INCOMING_TYPE, 300),
                call(7, CallLog.Calls.MISSED_TYPE, 100),
            )
        )
        assertEquals(setOf(7L), ids)
    }

    @Test
    fun unknownNumbersAreIgnored() {
        assertTrue(contactsWithUnreturnedMissedCall(listOf(call(null, CallLog.Calls.MISSED_TYPE, 5))).isEmpty())
    }
}
