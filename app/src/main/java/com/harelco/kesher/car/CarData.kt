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

    /**
     * Pre-folded names and normalized numbers, so typing in the car does not fold the whole
     * address book on the main thread for every keystroke.
     */
    @Volatile var searchIndex: List<SearchRow> = emptyList()

    class SearchRow(val contact: Contact, val foldedName: String, val digits: List<String>)

    // A template asks for the data on every draw. Without this, each request started its own
    // loader thread, and a host that re-requests while the first load runs would stack them up
    // until the main thread had nothing left - the ANR he saw in the car.
    @Volatile private var loading: Boolean = false

    /** Callers waiting on a load in flight; dropping them left screens on the spinner. */
    private val pending = java.util.Collections.synchronizedList(mutableListOf<() -> Unit>())

    fun countFor(letter: String): Int = letterCounts[TextUtils.fold(letter).take(1)] ?: 0

    /**
     * Everyone under one key of the letter grid. "#" is not a letter and not a name prefix: it is
     * the group of names that do not start with a letter at all (digits, punctuation, emoji), which
     * is the same group buildLetters counts as otherCount. Matching "#" literally found nobody.
     */
    fun contactsFor(letter: String): List<Contact> =
        if (letter == "#") contacts.filter { TextUtils.fold(it.name).firstOrNull()?.isLetter() != true }
        else contacts.filter { TextUtils.startsWithLetter(it.name, letter) }

    /** Forget the snapshot, so the next template load re-reads the phone. */
    fun reset() {
        loaded = false
        failedAttempts = 0
        pending.clear()
    }

    // A load that keeps failing used to be retried the moment the screen asked for a template
    // again, which is an immediate loop on the head unit. Two retries are allowed per session, and
    // after that the screens show a failure instead of a spinner: calling back with "loaded" would
    // invalidate the screen, which asks for a template, which loads again - a busy loop with a
    // spinner that never resolves.
    @Volatile private var failedAttempts = 0
    private const val MAX_FAILED_ATTEMPTS = 2

    /** True once loading has been given up for this session. */
    val givenUp: Boolean get() = !loaded && failedAttempts >= MAX_FAILED_ATTEMPTS

    fun load(context: Context, onLoaded: () -> Unit) {
        if (loaded) { onLoaded(); return }
        // Given up: do not call back. A callback invalidates the screen, which asks for a template
        // again, which comes straight back here - the loop this cap was meant to stop.
        if (failedAttempts >= MAX_FAILED_ATTEMPTS) return
        pending.add(onLoaded)
        if (loading) return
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
                loaded = true
                failedAttempts = 0
                // Decode the photos the first screens need here, on this thread: doing it inside
                // a template put image decoding on the main thread and cost the host seconds.
                runCatching {
                    val warm = favorites.take(6) +
                        loadedRecents.take(25).mapNotNull { entry -> entry.contactId?.let { map[it] } }
                    for (contact in warm.distinctBy { it.id }) {
                        CarIcons.forContact(appContext, contact.name, contact.initials, contact.photoUri)
                    }
                }
            }.onFailure {
                failedAttempts++
                CarLog.error(appContext, "CarData.load", it)
            }
            // Only a successful load counts: a failure has to be retryable, not a blank car
            // for the rest of the process.
            loading = false
            Handler(Looper.getMainLooper()).post {
                val waiting = synchronized(pending) { pending.toList().also { pending.clear() } }
                waiting.forEach { it() }
            }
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
        searchIndex = contacts.map { contact ->
            SearchRow(
                contact = contact,
                foldedName = TextUtils.fold(contact.name),
                digits = contact.numbers.map { it.normalized },
            )
        }
    }

    /**
     * Name or number match over the pre-folded index: every token of the query must appear in
     * the name, or the digits must appear in one of the numbers. Same rules as the phone.
     */
    fun search(query: String, limit: Int = 12): List<Contact> {
        val raw = query.trim()
        if (raw.isEmpty()) return contacts.take(limit)
        val tokens = TextUtils.fold(raw).split(' ').filter { it.isNotBlank() }
        val digits = raw.filter { it.isDigit() }
        return searchIndex.asSequence()
            .filter { row ->
                val nameHit = tokens.isNotEmpty() && tokens.all { row.foldedName.contains(it) }
                val numberHit = digits.isNotEmpty() && row.digits.any { it.contains(digits) }
                nameHit || numberHit
            }
            .map { it.contact }
            .take(limit)
            .toList()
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
