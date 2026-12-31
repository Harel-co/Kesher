package com.harelco.kesher.car

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.harelco.kesher.KesherApp
import com.harelco.kesher.data.CallEntry
import com.harelco.kesher.data.Contact
import kotlinx.coroutines.runBlocking

/**
 * Snapshot of what the car screens draw.
 *
 * The CarAppService runs in the phone process, so the car screens read the same
 * address book and the same favorites order as the phone UI. Loading happens off the
 * main thread and the screens are invalidated when it finishes.
 */
object CarData {

    @Volatile var contacts: List<Contact> = emptyList()
    @Volatile var favorites: List<Contact> = emptyList()
    @Volatile var recents: List<CallEntry> = emptyList()
    @Volatile var labels: Map<Long, Set<String>> = emptyMap()
    @Volatile var labelOrder: List<String> = emptyList()
    @Volatile var selectedLabel: String? = null
    @Volatile var loaded: Boolean = false

    fun load(context: Context, onLoaded: () -> Unit) {
        val appContext = context.applicationContext
        Thread {
            val app = appContext as? KesherApp
            if (app != null) runCatching {
                val loadedContacts = runBlocking { app.contacts.load() }
                val loadedRecents = runBlocking { app.callLog.load(loadedContacts) }
                contacts = loadedContacts
                recents = loadedRecents
                labels = app.prefs.labels.value
                labelOrder = app.prefs.labelOrder.value
                selectedLabel = app.prefs.defaultFilterCar.value?.takeIf { it in app.prefs.labelOrder.value }
                val byId = loadedContacts.associateBy { it.id }
                favorites = app.prefs.favoriteIds.value.mapNotNull { byId[it] }
            }.onFailure { CarLog.error(appContext, "CarData.load", it) }
            loaded = true
            Handler(Looper.getMainLooper()).post { onLoaded() }
        }.start()
    }

    /** Favorites in his order, narrowed to the active label chip. */
    fun visibleFavorites(): List<Contact> {
        val label = selectedLabel ?: return favorites
        return favorites.filter { label in labels[it.id].orEmpty() }
    }

    fun contactNameFor(entry: CallEntry): String =
        entry.contactId?.let { id -> contacts.firstOrNull { it.id == id }?.name }
            ?: entry.displayName
            ?: entry.number
}
