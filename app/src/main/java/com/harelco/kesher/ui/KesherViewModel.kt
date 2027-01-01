package com.harelco.kesher.ui

import android.app.Application
import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.harelco.kesher.KesherApp
import com.harelco.kesher.data.CallEntry
import com.harelco.kesher.data.Contact
import com.harelco.kesher.util.TextUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One view model for the whole app: three tabs over one contact list. */
class KesherViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as KesherApp
    private val contactRepository = app.contacts
    private val callLogRepository = app.callLog
    private val prefs = app.prefs

    private val _contacts = MutableStateFlow<List<Contact>>(emptyList())
    val contacts: StateFlow<List<Contact>> = _contacts.asStateFlow()

    private val _callLog = MutableStateFlow<List<CallEntry>>(emptyList())
    val callLog: StateFlow<List<CallEntry>> = _callLog.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    val favoriteIds: StateFlow<List<Long>> = prefs.favoriteIds
    val labels: StateFlow<Map<Long, Set<String>>> = prefs.labels
    val labelOrder: StateFlow<List<String>> = prefs.labelOrder
    val labelIcons: StateFlow<Map<String, String>> = prefs.labelIcons
    val defaultFilterPhone: StateFlow<String?> = prefs.defaultFilterPhone
    val defaultFilterCar: StateFlow<String?> = prefs.defaultFilterCar
    val directCall: StateFlow<Boolean> = prefs.directCall
    val missedBadges: StateFlow<Boolean> = prefs.missedBadges
    val widgetHideNumbers: StateFlow<Boolean> = prefs.widgetHideNumbers
    val favoritesColumns: StateFlow<Int> = prefs.favoritesColumns
    val language: StateFlow<String> = prefs.language
    val themeMode: StateFlow<String> = prefs.themeMode

    /** Favorites in the order he arranged them, skipping ids that left the address book. */
    val favorites: StateFlow<List<Contact>> = combine(_contacts, prefs.favoriteIds) { contacts, ids ->
        val byId = contacts.associateBy { it.id }
        ids.mapNotNull { byId[it] }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var observer: ContentObserver? = null

    init {
        refresh()
        observeAddressBook()
    }

    fun refresh() {
        viewModelScope.launch {
            _loading.value = true
            val loaded = contactRepository.load()
            _contacts.value = loaded
            // Ids that no longer exist in the address book are dropped here. They used to sit in
            // the stored order invisibly, and every reorder index was off by however many of them
            // were in front of the contact being moved.
            val known = loaded.mapTo(HashSet()) { it.id }
            val stored = prefs.favoriteIds.value
            if (stored.any { it !in known }) prefs.setFavorites(stored.filter { it in known })
            _callLog.value = callLogRepository.load(loaded)
            _loading.value = false
        }
    }

    private fun observeAddressBook() {
        val resolver = getApplication<Application>().contentResolver
        val contentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                onChange(selfChange, null)
            }

            override fun onChange(selfChange: Boolean, uri: android.net.Uri?) {
                viewModelScope.launch { refreshContactsOnly() }
            }
        }
        runCatching {
            resolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, contentObserver)
            // The call log changes after every call; without this the Recents tab kept showing
            // whatever it had when the app started.
            resolver.registerContentObserver(android.provider.CallLog.Calls.CONTENT_URI, true, contentObserver)
            observer = contentObserver
        }
    }

    private suspend fun refreshContactsOnly() {
        val loaded = withContext(Dispatchers.IO) { contactRepository.load() }
        _contacts.value = loaded
        _callLog.value = withContext(Dispatchers.IO) { callLogRepository.load(loaded) }
    }

    fun contactById(id: Long): Contact? = _contacts.value.firstOrNull { it.id == id }

    fun callsFor(contact: Contact): List<CallEntry> {
        val keys = contact.normalizedNumbers.toSet() + contact.normalizedNumbers.map { TextUtils.tailKey(it) }
        return _callLog.value.filter { it.normalized in keys || TextUtils.tailKey(it.normalized) in keys }
    }

    fun isFavorite(contactId: Long): Boolean = contactId in prefs.favoriteIds.value

    fun toggleFavorite(contactId: Long) {
        val current = prefs.favoriteIds.value
        prefs.setFavorites(if (contactId in current) current - contactId else current + contactId)
    }

    fun moveFavorite(from: Int, to: Int) {
        val current = prefs.favoriteIds.value.toMutableList()
        if (from !in current.indices || to !in current.indices || from == to) return
        val moved = current.removeAt(from)
        current.add(to, moved)
        prefs.setFavorites(current)
    }

    /** Bulk: put every selected contact in the favorites, or take them all out. */
    fun setFavoriteFor(ids: Set<Long>, favorite: Boolean) {
        val current = prefs.favoriteIds.value
        prefs.setFavorites(if (favorite) (current + ids).distinct() else current - ids)
    }

    /** Bulk: add one label to every selected contact, or remove it from all of them. */
    fun setLabelFor(ids: Set<Long>, label: String, on: Boolean) {
        for (id in ids) {
            val current = labelsFor(id).toMutableSet()
            if (on) current.add(label) else current.remove(label)
            prefs.setLabelsFor(id, current)
        }
    }

    fun labelsFor(contactId: Long): Set<String> = prefs.labels.value[contactId].orEmpty()

    fun toggleLabel(contactId: Long, label: String) {
        val current = labelsFor(contactId).toMutableSet()
        if (!current.add(label)) current.remove(label)
        prefs.setLabelsFor(contactId, current)
    }

    fun addLabel(label: String) {
        val clean = label.trim()
        if (clean.isEmpty() || clean in prefs.labelOrder.value) return
        prefs.setLabelOrder(prefs.labelOrder.value + clean)
    }

    fun renameLabel(from: String, to: String) = prefs.renameLabel(from, to)

    fun setLabelIcon(label: String, iconKey: String?) = prefs.setLabelIcon(label, iconKey)

    fun setDefaultFilterPhone(label: String?) = prefs.setDefaultFilterPhone(label)

    fun setDefaultFilterCar(label: String?) = prefs.setDefaultFilterCar(label)

    fun deleteLabel(label: String) = prefs.deleteLabel(label)

    fun moveLabel(from: Int, to: Int) {
        val order = prefs.labelOrder.value.toMutableList()
        if (from !in order.indices || to !in order.indices || from == to) return
        val moved = order.removeAt(from)
        order.add(to, moved)
        prefs.setLabelOrder(order)
    }

    fun setWidgetHideNumbers(hidden: Boolean) {
        prefs.setWidgetHideNumbers(hidden)
        com.harelco.kesher.widget.FavoritesWidgetProvider.refresh(app)
    }

    fun setMissedBadges(enabled: Boolean) = prefs.setMissedBadges(enabled)

    fun setFavoritesColumns(count: Int) = prefs.setFavoritesColumns(count)

    fun setDirectCall(enabled: Boolean) {
        prefs.setDirectCall(enabled)
        // The widget's tap action is baked into its pending intents: without a refresh a tap keeps
        // doing what the old setting said until the next update.
        // The shortcuts are rebuilt from the screen, which keys its refresh on this setting.
        com.harelco.kesher.widget.FavoritesWidgetProvider.refresh(app)
    }

    fun setLanguage(tag: String) = prefs.setLanguage(tag)

    fun setThemeMode(mode: String) = prefs.setThemeMode(mode)

    fun backupJson(): String = prefs.snapshot(_contacts.value).toJson()

    fun restoreBackup(backup: com.harelco.kesher.data.KesherBackup) =
        prefs.restore(backup, _contacts.value)

    /** What the restore confirmation should promise: what actually lands on this phone. */
    fun previewRestore(backup: com.harelco.kesher.data.KesherBackup) =
        prefs.preview(backup, _contacts.value)

    override fun onCleared() {
        observer?.let { runCatching { getApplication<Application>().contentResolver.unregisterContentObserver(it) } }
        observer = null
        super.onCleared()
    }
}
