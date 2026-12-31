package com.harelco.kesher.car

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.harelco.kesher.KesherApp
import com.harelco.kesher.data.CallEntry
import com.harelco.kesher.data.Contact
import com.harelco.kesher.util.TextUtils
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

    /** Contact by id, so a template never scans the whole address book per row. */
    @Volatile var byId: Map<Long, Contact> = emptyMap()

    /** Folded first letter -> how many contacts start with it. Computed once, not per template. */
    @Volatile var letterCounts: Map<String, Int> = emptyMap()

    /** Letters that actually have contacts, in display order (Hebrew first, then Latin). */
    @Volatile var letters: List<String> = emptyList()

    /** Contacts whose name does not start with a letter, reachable under the "#" key. */
    @Volatile var otherCount: Int = 0

    // A template asks for the data on every draw. Without this, each request started its own
    // loader thread, and a host that re-requests while the first load runs would stack them up
    // until the main thread had nothing left - the ANR he saw in the car.
    @Volatile private var loading: Boolean = false

    fun countFor(letter: String): Int = letterCounts[TextUtils.fold(letter).take(1)] ?: 0

    fun load(context: Context, onLoaded: () -> Unit) {
        if (loaded || loading) return
        loading = true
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
                val map = loadedContacts.associateBy { it.id }
                byId = map
                favorites = app.prefs.favoriteIds.value.mapNotNull { map[it] }
                buildLetters(loadedContacts)
                // Decode the photos the first screens need here, on this thread: doing it inside
                // a template put image decoding on the main thread and cost the host seconds.
                runCatching {
                    val warm = favorites.take(6) +
                        loadedRecents.take(25).mapNotNull { entry -> entry.contactId?.let { map[it] } }
                    for (contact in warm.distinctBy { it.id }) {
                        CarIcons.forContact(appContext, contact.name, contact.initials, contact.photoUri)
                    }
                }
            }.onFailure { CarLog.error(appContext, "CarData.load", it) }
            loaded = true
            loading = false
            Handler(Looper.getMainLooper()).post { onLoaded() }
        }.start()
    }

    /**
     * Letter buckets in one pass. Folding a name is not free (niqqud regex, final-letter
     * mapping), and doing it per letter per contact is what made the contacts tab slow.
     */
    fun buildLetters(contacts: List<Contact>) {
        val counts = HashMap<String, Int>()
        var other = 0
        for (contact in contacts) {
            val first = TextUtils.fold(contact.name).firstOrNull()
            if (first == null || !first.isLetter()) { other++; continue }
            val key = first.toString()
            counts[key] = (counts[key] ?: 0) + 1
        }
        letterCounts = counts
        otherCount = other
        val hebrew = TextUtils.hebrewLetters.filter { TextUtils.fold(it).take(1) in counts }
        val latin = TextUtils.latinLetters.filter { TextUtils.fold(it).take(1) in counts }
        letters = hebrew + latin
    }

    /** Favorites in his order, narrowed to the active label chip. */
    fun visibleFavorites(): List<Contact> {
        val label = selectedLabel ?: return favorites
        return favorites.filter { label in labels[it.id].orEmpty() }
    }

    fun contactNameFor(entry: CallEntry): String =
        entry.contactId?.let { id -> byId[id]?.name }
            ?: entry.displayName
            ?: entry.number
}
