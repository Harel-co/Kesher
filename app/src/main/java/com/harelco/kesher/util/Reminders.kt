package com.harelco.kesher.util

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.harelco.kesher.R
import org.json.JSONObject

/**
 * "Call this person back at a time I choose."
 *
 * One alarm per reminder, an exact one where the platform allows it, and the reminder is written to
 * preferences before the alarm is set: a reminder that survives a reboot in the list but not in the
 * alarm manager would look scheduled and never arrive. Cancelling removes both. The notification
 * itself opens the dialer with the number filled in - a reminder that cannot be acted on in one tap
 * is only a notification.
 */
object Reminders {

    const val CHANNEL_ID = "callbacks"

    fun channel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = context.getString(R.string.reminder_channel_body) }
        )
    }

    /**
     * A stable request code for one reminder id. `String.hashCode()` was used directly, so two
     * different ids could share a code and overwrite each other's alarm and notification. A digest
     * of the id makes that collision practically impossible while staying identical across
     * processes and restarts, which the alarm and the notification both need.
     */
    internal fun requestCode(id: String): Int = runCatching {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(id.toByteArray())
        ((digest[0].toInt() and 0xFF) shl 24) or
            ((digest[1].toInt() and 0xFF) shl 16) or
            ((digest[2].toInt() and 0xFF) shl 8) or
            (digest[3].toInt() and 0xFF)
    }.getOrDefault(id.hashCode())

    /** id is the reminder's identity: the call row's number, so one person has one reminder. */
    fun schedule(context: Context, id: String, name: String, number: String, atMillis: Long) {
        channel(context)
        save(context, id, name, number, atMillis)
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_REMIND)
            .putExtra(EXTRA_ID, id)
            .putExtra(EXTRA_NAME, name)
            .putExtra(EXTRA_NUMBER, number)
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode(id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // Exact where the platform lets an ordinary app set an exact alarm, inexact otherwise:
        // asking for exact without the permission throws on Android 12 and above.
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()
        runCatching {
            if (canExact) alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
            else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
        }
    }

    fun cancel(context: Context, id: String) {
        val alarm = context.getSystemService(AlarmManager::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode(id),
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMIND),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarm?.cancel(pending)
        pending.cancel()
        val all = read(context).toMutableMap()
        all.remove(id)
        write(context, all)
    }

    fun pending(context: Context): List<Reminder> =
        read(context).values.sortedBy { it.atMillis }

    fun pendingFor(context: Context, id: String): Reminder? = read(context)[id]

    private fun save(context: Context, id: String, name: String, number: String, atMillis: Long) {
        val all = read(context).toMutableMap()
        all[id] = Reminder(id, name, number, atMillis)
        write(context, all)
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences("kesher_reminders", Context.MODE_PRIVATE)

    private fun read(context: Context): Map<String, Reminder> = runCatching {
        val raw = prefs(context).getString(KEY, null) ?: return emptyMap()
        val json = JSONObject(raw)
        json.keys().asSequence().mapNotNull { id ->
            val item = json.optJSONObject(id) ?: return@mapNotNull null
            id to Reminder(id, item.optString("name"), item.optString("number"), item.optLong("at"))
        }.toMap()
    }.getOrDefault(emptyMap())

    private fun write(context: Context, all: Map<String, Reminder>) {
        val json = JSONObject()
        for ((id, reminder) in all) {
            json.put(id, JSONObject().put("name", reminder.name).put("number", reminder.number).put("at", reminder.atMillis))
        }
        prefs(context).edit().putString(KEY, json.toString()).apply()
    }

    const val ACTION_REMIND = "com.harelco.kesher.REMIND"
    const val EXTRA_ID = "id"
    const val EXTRA_NAME = "name"
    const val EXTRA_NUMBER = "number"
    private const val KEY = "reminders"
}

data class Reminder(val id: String, val name: String, val number: String, val atMillis: Long)

/** Delivers one reminder as a notification that dials when tapped. */
/**
 * Re-arms the reminders after a restart. Alarms do not survive a reboot, so without this every
 * reminder set before one was silently lost while the prefs file still listed it - the exact
 * failure the reminders file was written to avoid.
 */
class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        val now = System.currentTimeMillis()
        for (reminder in Reminders.pending(context)) {
            if (reminder.atMillis <= now) continue
            runCatching {
                Reminders.schedule(context, reminder.id, reminder.name, reminder.number, reminder.atMillis)
            }
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Reminders.ACTION_REMIND) return
        val id = intent.getStringExtra(Reminders.EXTRA_ID) ?: return
        val name = intent.getStringExtra(Reminders.EXTRA_NAME).orEmpty()
        val number = intent.getStringExtra(Reminders.EXTRA_NUMBER).orEmpty()
        Reminders.channel(context)

        val dial = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val content = PendingIntent.getActivity(
            context,
            Reminders.requestCode(id),
            dial,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, Reminders.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_call)
            .setContentTitle(context.getString(R.string.reminder_title))
            .setContentText(
                if (name.isBlank()) context.getString(R.string.reminder_body_number, number)
                else context.getString(R.string.reminder_body, name)
            )
            .setContentIntent(content)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(Reminders.requestCode(id), notification) }

        // It has fired: it is no longer pending.
        Reminders.cancel(context, id)
    }
}
