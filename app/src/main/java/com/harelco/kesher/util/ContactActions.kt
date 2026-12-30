package com.harelco.kesher.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import com.harelco.kesher.data.Contact

/**
 * The extra actions on a contact card: text message, WhatsApp chat, WhatsApp video and
 * voice calls, share, and delete.
 *
 * Chat goes through the documented https://wa.me link. The two call links
 * (whatsapp://call?phone=...&video=...) are not part of any published WhatsApp API, so
 * every attempt is resolved first and falls back to the WhatsApp chat if the installed
 * app does not answer it.
 */
object ContactActions {

    fun sms(context: Context, number: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        launch(context, intent, "לא נמצאה אפליקציית הודעות")
    }

    fun whatsAppChat(context: Context, number: String) {
        val digits = digits(number)
        if (digits.isEmpty()) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        launch(context, intent, "לא נמצאה וואטסאפ")
    }

    fun whatsAppCall(context: Context, number: String, video: Boolean) {
        val digits = digits(number)
        if (digits.isEmpty()) return
        val deepLink = "whatsapp://call?phone=$digits" + if (video) "&video=true" else ""
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(deepLink))
            .setPackage("com.whatsapp")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
        } else {
            // No published call URI: land in the chat rather than doing nothing.
            Toast.makeText(context, "שיחת וואטסאפ לא זמינה בגרסה הזו, פותח צ׳אט", Toast.LENGTH_SHORT).show()
            whatsAppChat(context, number)
        }
    }

    /** Shares a small vCard so the other side gets a contact, not just text. */
    fun shareContact(context: Context, contact: Contact) {
        val vcard = buildString {
            appendLine("BEGIN:VCARD")
            appendLine("VERSION:3.0")
            appendLine("FN:${contact.name}")
            appendLine("N:${contact.name};;;;")
            for (number in contact.numbers) {
                appendLine("TEL;TYPE=${number.label}:${number.number}")
            }
            append("END:VCARD")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/x-vcard"
            putExtra(Intent.EXTRA_TEXT, vcard)
            putExtra(Intent.EXTRA_SUBJECT, contact.name)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launch(context, Intent.createChooser(intent, "שיתוף איש קשר").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), "לא נמצאה אפליקציה לשיתוף")
    }

    /**
     * Deletes every raw contact behind this aggregate contact. Requires WRITE_CONTACTS;
     * the caller asks for confirmation first because this is not undoable.
     */
    fun deleteContact(context: Context, contactId: Long): Boolean {
        val uri = ContactsContract.RawContacts.CONTENT_URI.buildUpon()
            .appendQueryParameter(ContactsContract.CALLER_IS_SYNCADAPTER, "true")
            .build()
        return try {
            val deleted = context.contentResolver.delete(
                uri,
                "${ContactsContract.RawContacts.CONTACT_ID}=?",
                arrayOf(contactId.toString()),
            )
            deleted > 0
        } catch (e: SecurityException) {
            false
        } catch (e: Exception) {
            false
        }
    }

    private fun digits(number: String): String = number.filter { it.isDigit() || it == '+' }.removePrefix("+")

    private fun launch(context: Context, intent: Intent, message: String) {
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }
}
