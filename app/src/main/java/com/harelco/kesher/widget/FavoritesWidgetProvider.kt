package com.harelco.kesher.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.view.View
import android.widget.RemoteViews
import com.harelco.kesher.R
import com.harelco.kesher.data.PrefsStore
import kotlin.concurrent.thread

/**
 * The favorites widget: up to four people, each a tap away from a call.
 *
 * The address-book read runs off the main thread - a widget update must not block the home screen -
 * and a tap places the call, or opens the dialer when `direct_call` says so, which is the same rule
 * the favorites grid follows.
 */
class FavoritesWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val appContext = context.applicationContext
        val prefs = PrefsStore(appContext)
        val favoriteIds = prefs.favoriteIds.value.take(MAX_ROWS)
        val directCall = prefs.directCall.value
        thread(name = "kesher-widget") {
            val people = readPeople(appContext, favoriteIds)
            for (id in appWidgetIds) {
                manager.updateAppWidget(id, build(appContext, people, directCall))
            }
        }
    }

    private data class Person(val name: String, val number: String)

    /** The first number of each favorite, in the order he arranged them. */
    private fun readPeople(context: Context, ids: List<Long>): List<Person> {
        if (ids.isEmpty()) return emptyList()
        val byId = HashMap<Long, Person>()
        val selection = "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} IN (${ids.joinToString(",")})"
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                ),
                selection,
                null,
                null,
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numberIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    if (byId.containsKey(id)) continue
                    val number = cursor.getString(numberIdx)?.trim().orEmpty()
                    if (number.isEmpty()) continue
                    val name = cursor.getString(nameIdx)?.trim().orEmpty().ifEmpty { number }
                    byId[id] = Person(name, number)
                }
            }
        } catch (e: SecurityException) {
            return emptyList()
        }
        return ids.mapNotNull { byId[it] }
    }

    private fun build(context: Context, people: List<Person>, directCall: Boolean): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_favorites)
        views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_title))
        val rowIds = intArrayOf(
            R.id.widget_row_0, R.id.widget_row_1, R.id.widget_row_2, R.id.widget_row_3,
        )
        for ((index, rowId) in rowIds.withIndex()) {
            val person = people.getOrNull(index)
            if (person == null) {
                views.setViewVisibility(rowId, View.GONE)
                continue
            }
            views.setViewVisibility(rowId, View.VISIBLE)
            views.setTextViewText(rowId, context.getString(R.string.widget_row, person.name, person.number))
            val action = if (directCall) Intent.ACTION_CALL else Intent.ACTION_DIAL
            val intent = Intent(action, Uri.fromParts("tel", person.number, null)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val pending = PendingIntent.getActivity(
                context,
                person.number.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(rowId, pending)
        }
        return views
    }

    companion object {
        const val MAX_ROWS = 4

        /** Called by the app when the favorites change, so the widget follows without a timer. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, FavoritesWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val intent = Intent(context, FavoritesWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }
    }
}
