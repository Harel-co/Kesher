package com.harelco.kesher.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.ContentUris
import android.content.pm.PackageManager
import androidx.annotation.StringRes
import com.harelco.kesher.R
import android.provider.ContactsContract
import android.widget.Toast
import com.harelco.kesher.data.Contact

/**
 * The extra actions on a contact card: text message, WhatsApp chat, WhatsApp video and
 * voice calls, share, and delete.
 *
 * Chat goes through the documented https://wa.me link. The two call buttons work the way
 * Google's own dialer does it: WhatsApp writes rows into the contact's Data table with its
 * own MIME types (vnd.android.cursor.item/vnd.com.whatsapp.voip.call and ...video.call), and
 * the call is started by opening that data row with ACTION_VIEW. No private API, no guessing
 * at a URL scheme. If the contact has no such row (not on WhatsApp) we fall back to the chat.
 */
object ContactActions {

    fun sms(context: Context, number: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        launch(context, intent, R.string.error_no_messages_app)
    }

    fun whatsAppChat(context: Context, number: String) {
        val digits = digits(number)
        if (digits.isEmpty()) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        launch(context, intent, R.string.error_no_whatsapp)
    }

    /**
     * Starts a WhatsApp voice or video call through the contact's WhatsApp data row,
     * the same path the Google dialer takes. Returns false when the contact has no
     * WhatsApp row, in which case the caller falls back to the chat.
     */
    fun whatsAppCall(context: Context, contactId: Long, number: String, video: Boolean): Boolean {
        val mimeType = if (video) MIME_WHATSAPP_VIDEO_CALL else MIME_WHATSAPP_VOICE_CALL
        val rowId = whatsAppDataRow(context, contactId, mimeType, number)
        if (rowId == null) {
            Toast.makeText(context, R.string.whatsapp_no_row, Toast.LENGTH_LONG).show()
            whatsAppChat(context, number)
            return false
        }
        // The dialer builds this intent with setDataAndType: WhatsApp's activity matches on
        // the MIME type as well as the data URI, so a plain ACTION_VIEW with the URI alone
        // does not resolve to it.
        val uri = ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, rowId)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val resolves = context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        if (resolves.isEmpty()) {
            Toast.makeText(context, R.string.whatsapp_no_handler, Toast.LENGTH_LONG).show()
            whatsAppChat(context, number)
            return false
        }
        val started = runCatching { context.startActivity(intent) }.isSuccess
        if (!started) {
            Toast.makeText(context, R.string.whatsapp_launch_failed, Toast.LENGTH_LONG).show()
        }
        return started
    }

    /**
     * The Data row WhatsApp wrote for this contact with the given MIME type.
     *
     * WhatsApp keeps one row per phone number it knows, so we look across the contact's
     * raw contacts and, when several rows exist, prefer the one whose DATA1 matches the
     * number the card is showing.
     */
    private fun whatsAppDataRow(context: Context, contactId: Long, mimeType: String, number: String? = null): Long? =
        try {
            val projection = arrayOf(ContactsContract.Data._ID, ContactsContract.Data.DATA1)
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                projection,
                "${ContactsContract.Data.CONTACT_ID}=? AND ${ContactsContract.Data.MIMETYPE}=?",
                arrayOf(contactId.toString(), mimeType),
                null,
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data._ID)
                val dataIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA1)
                var fallback: Long? = null
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    if (fallback == null) fallback = id
                    val rowNumber = cursor.getString(dataIdx).orEmpty()
                    if (number != null && rowNumber.isNotBlank() &&
                        digits(rowNumber).takeLast(9) == digits(number).takeLast(9)
                    ) {
                        return@use id
                    }
                }
                fallback
            }
        } catch (e: Exception) {
            null
        }

    /** Shares a small vCard so the other side gets a contact, not just text. */
    /**
     * "Lookup" for a number that is not in the address book. Three routes, all of them plain URLs
     * handed to the app that owns them, so the app itself still makes no network call:
     * a Google search, and the two share URLs, which open the messenger's own chat picker so the
     * number can go to a bot. Telegram has no t.me/<bot>?text form; its share URL is the only way
     * in, and WhatsApp's equivalent is wa.me with a text parameter.
     */
    fun googleSearchUrl(number: String): String =
        "https://www.google.com/search?q=" + Uri.encode(number)

    fun telegramShareUrl(number: String): String =
        "https://t.me/share/url?url=" + Uri.encode(googleSearchUrl(number)) + "&text=" + Uri.encode(number)

    fun whatsAppShareUrl(number: String): String =
        "https://wa.me/?text=" + Uri.encode(number)

    private fun openUrl(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    /** Hand the number to Google the way the Google dialer does, before saving anything. */
    fun lookup(context: Context, number: String) = openUrl(context, googleSearchUrl(number))

    fun shareToTelegram(context: Context, number: String) = openUrl(context, telegramShareUrl(number))

    fun shareToWhatsApp(context: Context, number: String) = openUrl(context, whatsAppShareUrl(number))

    /** Share several contacts at once as plain text he can paste anywhere. */
    fun shareContacts(context: Context, contacts: List<com.harelco.kesher.data.Contact>) {
        if (contacts.isEmpty()) return
        val body = contacts.joinToString("\n\n") { contact ->
            buildString {
                appendLine(contact.name)
                for (number in contact.numbers) appendLine("${number.label}: ${number.number}")
            }.trim()
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /**
     * One vCard property value. A newline in a name would start a new property (CRLF injection
     * into the card), and a bare `;` or `,` splits a structured field, so both are escaped.
     */
    internal fun vcardValue(raw: String): String =
        raw.replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\r\n", "\\n")
            .replace("\n", "\\n")
            .replace("\r", "\\n")

    fun shareContact(context: Context, contact: Contact) {
        val vcard = buildString {
            appendLine("BEGIN:VCARD")
            appendLine("VERSION:3.0")
            appendLine("FN:${vcardValue(contact.name)}")
            appendLine("N:${vcardValue(contact.name)};;;;")
            for (number in contact.numbers) {
                appendLine("TEL;TYPE=${vcardValue(number.label)}:${vcardValue(number.number)}")
            }
            append("END:VCARD")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/x-vcard"
            putExtra(Intent.EXTRA_TEXT, vcard)
            putExtra(Intent.EXTRA_SUBJECT, contact.name)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launch(context, Intent.createChooser(intent, context.getString(R.string.share_contact_title)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), R.string.error_no_share_app)
    }

    /**
     * Deletes every raw contact behind this aggregate contact. Requires WRITE_CONTACTS;
     * the caller asks for confirmation first because this is not undoable.
     */
    fun deleteContact(context: Context, lookupKey: String): Boolean {
        if (lookupKey.isBlank()) return false
        // Through the aggregate contact, the way the system contacts app deletes: the provider
        // marks it deleted and lets each sync adapter do its own part. The old path deleted raw
        // contacts with CALLER_IS_SYNCADAPTER=true, which skips all of that.
        val uri = ContactsContract.Contacts.CONTENT_LOOKUP_URI.buildUpon()
            .appendPath(lookupKey)
            .build()
        return try {
            context.contentResolver.delete(uri, null, null) > 0
        } catch (e: SecurityException) {
            false
        } catch (e: Exception) {
            false
        }
    }

    private const val MIME_WHATSAPP_VOICE_CALL = "vnd.android.cursor.item/vnd.com.whatsapp.voip.call"
    private const val MIME_WHATSAPP_VIDEO_CALL = "vnd.android.cursor.item/vnd.com.whatsapp.video.call"

    private fun digits(number: String): String = TextUtils.toInternationalDigits(number)

    private fun launch(context: Context, intent: Intent, @StringRes message: Int) {
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, context.getString(message), Toast.LENGTH_SHORT).show()
        }
    }
}
