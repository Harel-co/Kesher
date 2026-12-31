package com.harelco.kesher.service

import android.telecom.Call
import android.telecom.CallScreeningService
import com.harelco.kesher.data.PrefsStore

/**
 * Refuses incoming calls from the numbers on Kesher's own blocklist.
 *
 * This only runs while Kesher holds the call-screening role; without the role the phone never
 * binds it and nothing here happens. It fails open on purpose: a number it cannot read, an
 * exception, or anything unexpected lets the call ring. A phone that stops ringing is worse than
 * a blocked number that gets through once.
 *
 * Which calls it sees: with the role and READ_CONTACTS - which Kesher already holds, because it
 * reads the address book - Android asks it about every call, contacts included. Emergency calls
 * and calls a VoIP app manages itself never reach screening at all.
 */
class BlockScreeningService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        val blocked = try {
            shouldBlock(callDetails)
        } catch (t: Throwable) {
            // Fail open. A screener that throws must not silence the phone.
            false
        }
        val response = CallResponse.Builder()
            .setDisallowCall(blocked)
            .setRejectCall(blocked)
            .setSilenceCall(false)
            .setSkipCallLog(!blocked)
            .setSkipNotification(!blocked)
            .build()
        respondToCall(callDetails, response)
    }

    private fun shouldBlock(callDetails: Call.Details): Boolean {
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) return false
        val number = callDetails.handle?.schemeSpecificPart ?: return false
        return PrefsStore(applicationContext).isBlocked(number)
    }
}
