package com.harelco.kesher.util

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.net.Uri
import com.harelco.kesher.R
import com.harelco.kesher.data.Contact

/**
 * The first few favorites as launcher shortcuts, so a call is a long-press away.
 *
 * One shortcut per person, calling their primary number the same way the favorites grid does.
 * Only the first [MAX] are published: a launcher shows a handful and the rest would be noise.
 * Rebuilt whenever the favorites change, and cleared when the list is empty.
 */
object FavoriteShortcuts {

    const val MAX = 4
    private const val ID_PREFIX = "fav-"

    fun shortcutId(contactId: Long): String = ID_PREFIX + contactId

    fun refresh(context: Context, favorites: List<Contact>, directCall: Boolean = true) {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return
        // "Direct call" off means the dialer opens with the number typed, so the call is confirmed
        // before it is placed. The widget always honoured that; the shortcuts dialed regardless,
        // which made a pocket tap from the launcher an immediate call.
        val action = if (directCall) Intent.ACTION_CALL else Intent.ACTION_DIAL
        // Numberless contacts are dropped before the cut, not after: taking first let a person
        // with no number hold one of the four slots and left a shortcut missing.
        val wanted = favorites.mapNotNull { contact ->
            val number = contact.primaryNumber ?: return@mapNotNull null
            val intent = Intent(action, Uri.fromParts("tel", number, null)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ShortcutInfo.Builder(context, shortcutId(contact.id))
                .setShortLabel(contact.name)
                .setLongLabel(contact.name)
                .setIcon(Icon.createWithResource(context, R.drawable.ic_people))
                .setIntent(intent)
                .build()
        }.take(MAX)
        runCatching { manager.dynamicShortcuts = wanted }
    }

    fun clear(context: Context) {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return
        runCatching { manager.removeAllDynamicShortcuts() }
    }
}
