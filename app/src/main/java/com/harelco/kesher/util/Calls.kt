package com.harelco.kesher.util

import android.Manifest
import android.content.Context
import android.os.Bundle
import android.telecom.TelecomManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.harelco.kesher.R

/**
 * Placing a call without becoming a dialer.
 *
 * The app never owns call audio or the in-call screen: it hands the number to the
 * system telecom stack. ACTION_CALL dials straight away (needs CALL_PHONE); ACTION_DIAL
 * opens the native dialer with the number filled in, and is the fallback.
 */
object Calls {

    fun canCallDirectly(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED

    fun place(context: Context, number: String, direct: Boolean = true) {
        if (number.isBlank()) return
        val uri = Uri.fromParts("tel", number, null)
        val intent = Intent(if (direct && canCallDirectly(context)) Intent.ACTION_CALL else Intent.ACTION_DIAL, uri)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        launch(context, intent)
    }

    /**
     * Places a call from the car, where an activity intent cannot work.
     *
     * A car app runs as a background service, and on Android 10+ a background app cannot start
     * an activity: ACTION_CALL from here is blocked, silently, which reads on the head unit as a
     * button that does nothing. TelecomManager.placeCall hands the number to telecom without an
     * activity start, which is the route a car app is meant to use.
     *
     * Returns false when the call could not be placed, so the caller can say so on the screen
     * instead of leaving the driver tapping a dead button.
     */
    fun placeFromCar(context: Context, number: String): Boolean {
        if (number.isBlank() || !canCallDirectly(context)) return false
        val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager ?: return false
        return try {
            telecom.placeCall(Uri.fromParts("tel", number, null), Bundle())
            true
        } catch (e: SecurityException) {
            false
        } catch (e: Exception) {
            false
        }
    }

    /** Opens the native dialer on an empty keypad. */
    fun openDialer(context: Context) {
        launch(context, Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Google's own add-contact form, the flow he asked to keep. */
    fun addContact(context: Context, number: String? = null) {
        val intent = Intent(Intent.ACTION_INSERT).setType(ContactsContract.Contacts.CONTENT_TYPE)
        if (!number.isNullOrBlank()) {
            intent.putExtra(ContactsContract.Intents.Insert.PHONE, number)
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        launch(context, intent)
    }

    fun viewContact(context: Context, lookupKey: String) {
        // Built through the provider's own URI builder: a lookup key can contain characters
        // that break a hand-assembled path, and then the system card never opens.
        val uri = ContactsContract.Contacts.CONTENT_LOOKUP_URI.buildUpon()
            .appendPath(lookupKey)
            .build()
        launch(context, Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun launch(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, context.getString(R.string.error_no_phone_app), Toast.LENGTH_SHORT).show()
        }
    }
}
