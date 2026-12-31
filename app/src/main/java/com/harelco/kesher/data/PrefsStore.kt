package com.harelco.kesher.data

import android.content.Context
import com.harelco.kesher.util.TextUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Everything the app owns that the address book does not: the hand-ordered favorites
 * list, the labels he assigns to people, the label order behind the filter chips,
 * and whether a tap dials straight away.
 *
 * Stored in SharedPreferences as small JSON blobs. Contact ids are the key, so the
 * data follows the contact as long as it lives in the address book.
 */
class PrefsStore(context: Context) {

    private val prefs = context.getSharedPreferences("kesher.prefs", Context.MODE_PRIVATE)

    private val _favoriteIds = MutableStateFlow(readLongList(KEY_FAVORITES))
    val favoriteIds: StateFlow<List<Long>> = _favoriteIds.asStateFlow()

    private val _labels = MutableStateFlow(readLabels())
    val labels: StateFlow<Map<Long, Set<String>>> = _labels.asStateFlow()

    /** Optional icon per label, stored as one of the app's own icon keys. */
    private val _labelIcons = MutableStateFlow(readStringMap(KEY_LABEL_ICONS))
    val labelIcons: StateFlow<Map<String, String>> = _labelIcons.asStateFlow()

    /** Which filter the phone app opens on; null means All. */
    private val _defaultFilterPhone = MutableStateFlow(prefs.getString(KEY_DEFAULT_FILTER_PHONE, null))
    val defaultFilterPhone: StateFlow<String?> = _defaultFilterPhone.asStateFlow()

    /** Which filter the car app opens on; null means All. */
    private val _defaultFilterCar = MutableStateFlow(prefs.getString(KEY_DEFAULT_FILTER_CAR, null))
    val defaultFilterCar: StateFlow<String?> = _defaultFilterCar.asStateFlow()

    private val _labelOrder = MutableStateFlow(readLabelOrder())
    val labelOrder: StateFlow<List<String>> = _labelOrder.asStateFlow()

    // How many favorites fit across: three by default, four if he prefers smaller tiles.
    private val _favoritesColumns = MutableStateFlow(prefs.getInt(KEY_FAVORITES_COLUMNS, 3).coerceIn(3, 4))
    val favoritesColumns: StateFlow<Int> = _favoritesColumns.asStateFlow()

    // Speed dial: one contact per dial key, 1-9. Long-press an empty key to set it, an assigned
    // key to call it. Stored as digit -> contact id, which is what the grid needs to draw.
    private val _speedDial = MutableStateFlow(readSpeedDial())
    val speedDial: StateFlow<Map<Int, Long>> = _speedDial.asStateFlow()

    private val _missedBadges = MutableStateFlow(prefs.getBoolean(KEY_MISSED_BADGES, true))
    val missedBadges: StateFlow<Boolean> = _missedBadges.asStateFlow()

    /**
     * Numbers Kesher itself refuses, normalized the same way the log is, so a number matches
     * however it was typed. App state, not address-book state: nothing here changes the phone's
     * own blocklist.
     */
    private val _blockedNumbers = MutableStateFlow(readStringList(KEY_BLOCKED_NUMBERS).toSet())
    val blockedNumbers: StateFlow<Set<String>> = _blockedNumbers.asStateFlow()

    private val _directCall = MutableStateFlow(prefs.getBoolean(KEY_DIRECT_CALL, true))
    val directCall: StateFlow<Boolean> = _directCall.asStateFlow()

    /** "he" or "en". Hebrew is the default; the car screens follow the same choice. */
    private val _language = MutableStateFlow(prefs.getString(KEY_LANGUAGE, LANGUAGE_HEBREW) ?: LANGUAGE_HEBREW)
    val language: StateFlow<String> = _language.asStateFlow()

    /** "system", "light" or "dark". */
    private val _themeMode = MutableStateFlow(prefs.getString(KEY_THEME, THEME_SYSTEM) ?: THEME_SYSTEM)
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    fun setThemeMode(mode: String) {
        _themeMode.value = mode
        prefs.edit().putString(KEY_THEME, mode).apply()
    }

    fun setLanguage(tag: String) {
        _language.value = tag
        prefs.edit().putString(KEY_LANGUAGE, tag).apply()
    }

    /** Everything the app owns, for export. */
    fun snapshot(contacts: List<Contact> = emptyList()): KesherBackup {
        val byId = contacts.associateBy { it.id }
        val favoriteRefs = _favoriteIds.value.mapNotNull { id ->
            byId[id]?.let { contact ->
                KesherBackup.FavoriteRef(
                    id = id,
                    lookupKey = contact.lookupKey,
                    numbers = contact.normalizedNumbers,
                )
            }
        }
        val labelRefs = _labels.value.mapNotNull { (id, labels) ->
            byId[id]?.let { contact ->
                KesherBackup.LabelRef(
                    lookupKey = contact.lookupKey,
                    numbers = contact.normalizedNumbers,
                    labels = labels,
                )
            }
        }
        return KesherBackup(
            favorites = _favoriteIds.value,
            labels = _labels.value,
            labelOrder = _labelOrder.value,
            favoriteRefs = favoriteRefs,
            labelRefs = labelRefs,
        )
    }

    /**
     * Replaces favorites, labels and chip order with a restored backup.
     *
     * A file written by this version describes each person by lookup key and number, so the
     * arrangement lands on the right people even when the ids on this phone are different. An
     * older file only has ids: it is used as it is, which is right on the same phone and a
     * guess on a new one.
     */
    fun restore(backup: KesherBackup, contacts: List<Contact> = emptyList()) {
        val byId = contacts.associateBy { it.id }
        val byLookup = contacts.associateBy { it.lookupKey }
        val byNumber = HashMap<String, Long>()
        for (contact in contacts) {
            for (number in contact.normalizedNumbers) {
                if (number.isNotBlank()) byNumber.putIfAbsent(number, contact.id)
            }
        }

        fun resolve(lookupKey: String?, numbers: List<String>, fallbackId: Long): Long? {
            lookupKey?.let { key -> byLookup[key]?.let { return it.id } }
            for (number in numbers) {
                byNumber[com.harelco.kesher.util.TextUtils.normalizeNumber(number)]?.let { return it }
            }
            return fallbackId.takeIf { it in byId } ?: fallbackId.takeIf { contacts.isEmpty() }
        }

        val resolvedFavorites = if (backup.favoriteRefs.isNotEmpty()) {
            backup.favoriteRefs.mapNotNull { ref ->
                resolve(ref.lookupKey, ref.numbers, ref.id)
            }.distinct()
        } else {
            backup.favorites
        }
        setFavorites(resolvedFavorites)

        val resolvedLabels: Map<Long, Set<String>> = if (backup.labelRefs.isNotEmpty()) {
            backup.labelRefs.mapNotNull { ref ->
                resolve(ref.lookupKey, ref.numbers, -1L)?.let { it to ref.labels }
            }.toMap()
        } else {
            backup.labels
        }
        _labels.value = resolvedLabels
        persistLabels(resolvedLabels)
        setLabelOrder(backup.labelOrder.ifEmpty { DEFAULT_LABELS })
    }

    fun setFavorites(ids: List<Long>) {
        _favoriteIds.value = ids
        prefs.edit().putString(KEY_FAVORITES, JSONArray(ids).toString()).apply()
    }

    fun setFavoritesColumns(count: Int) {
        val clean = count.coerceIn(3, 4)
        _favoritesColumns.value = clean
        prefs.edit().putInt(KEY_FAVORITES_COLUMNS, clean).apply()
    }

    fun setSpeedDial(digit: Int, contactId: Long?) {
        val updated = _speedDial.value.toMutableMap()
        if (contactId == null) updated.remove(digit) else updated[digit] = contactId
        _speedDial.value = updated
        val json = JSONObject()
        for ((key, id) in updated) json.put(key.toString(), id)
        prefs.edit().putString(KEY_SPEED_DIAL, json.toString()).apply()
    }

    fun setMissedBadges(enabled: Boolean) {
        _missedBadges.value = enabled
        prefs.edit().putBoolean(KEY_MISSED_BADGES, enabled).apply()
    }

    fun blockNumber(number: String): Boolean {
        val normalized = TextUtils.normalizeNumber(number)
        if (normalized.isBlank()) return false
        val updated = _blockedNumbers.value + normalized
        _blockedNumbers.value = updated
        prefs.edit().putString(KEY_BLOCKED_NUMBERS, JSONArray(updated.toList()).toString()).apply()
        return true
    }

    fun unblockNumber(number: String) {
        val normalized = TextUtils.normalizeNumber(number)
        val updated = _blockedNumbers.value - normalized
        _blockedNumbers.value = updated
        prefs.edit().putString(KEY_BLOCKED_NUMBERS, JSONArray(updated.toList()).toString()).apply()
    }

    fun isBlocked(number: String?): Boolean {
        if (number.isNullOrBlank()) return false
        return TextUtils.normalizeNumber(number) in _blockedNumbers.value
    }

    fun setDirectCall(enabled: Boolean) {
        _directCall.value = enabled
        prefs.edit().putBoolean(KEY_DIRECT_CALL, enabled).apply()
    }

    fun setLabelsFor(contactId: Long, labels: Set<String>) {
        val updated = _labels.value.toMutableMap()
        if (labels.isEmpty()) updated.remove(contactId) else updated[contactId] = labels
        _labels.value = updated
        persistLabels(updated)
    }

    fun setLabelIcon(label: String, iconKey: String?) {
        val updated = _labelIcons.value.toMutableMap()
        if (iconKey.isNullOrBlank()) updated.remove(label) else updated[label] = iconKey
        _labelIcons.value = updated
        val json = JSONObject()
        for ((key, value) in updated) json.put(key, value)
        prefs.edit().putString(KEY_LABEL_ICONS, json.toString()).apply()
    }

    fun setDefaultFilterPhone(label: String?) {
        _defaultFilterPhone.value = label
        prefs.edit().putString(KEY_DEFAULT_FILTER_PHONE, label).apply()
    }

    fun setDefaultFilterCar(label: String?) {
        _defaultFilterCar.value = label
        prefs.edit().putString(KEY_DEFAULT_FILTER_CAR, label).apply()
    }

    fun setLabelOrder(order: List<String>) {
        _labelOrder.value = order
        prefs.edit().putString(KEY_LABEL_ORDER, JSONArray(order).toString()).apply()
    }

    fun renameLabel(from: String, to: String) {
        val clean = to.trim()
        if (clean.isEmpty() || from == clean) return
        setLabelOrder(_labelOrder.value.map { if (it == from) clean else it }.distinct())
        _labelIcons.value[from]?.let { icon ->
            setLabelIcon(clean, icon)
            setLabelIcon(from, null)
        }
        if (_defaultFilterPhone.value == from) setDefaultFilterPhone(clean)
        if (_defaultFilterCar.value == from) setDefaultFilterCar(clean)
        val updated = _labels.value.mapValues { (_, set) ->
            if (from in set) (set - from) + clean else set
        }
        _labels.value = updated
        persistLabels(updated)
    }

    fun deleteLabel(label: String) {
        setLabelOrder(_labelOrder.value - label)
        setLabelIcon(label, null)
        if (_defaultFilterPhone.value == label) setDefaultFilterPhone(null)
        if (_defaultFilterCar.value == label) setDefaultFilterCar(null)
        val updated = _labels.value.mapValues { (_, set) -> set - label }
        _labels.value = updated
        persistLabels(updated)
    }

    private fun persistLabels(map: Map<Long, Set<String>>) {
        val json = JSONObject()
        for ((id, set) in map) {
            if (set.isNotEmpty()) json.put(id.toString(), JSONArray(set.toList()))
        }
        prefs.edit().putString(KEY_LABELS, json.toString()).apply()
    }

    private fun readSpeedDial(): Map<Int, Long> = runCatching {
        val raw = prefs.getString(KEY_SPEED_DIAL, null) ?: return emptyMap()
        val json = JSONObject(raw)
        json.keys().asSequence().mapNotNull { key ->
            val digit = key.toIntOrNull() ?: return@mapNotNull null
            if (digit !in 1..9) return@mapNotNull null
            digit to json.getLong(key)
        }.toMap()
    }.getOrDefault(emptyMap())

    private fun readLongList(key: String): List<Long> = runCatching {
        val raw = prefs.getString(key, null) ?: return emptyList()
        val array = JSONArray(raw)
        (0 until array.length()).map { array.getLong(it) }
    }.getOrDefault(emptyList())

    private fun readStringList(key: String): List<String> = runCatching {
        val raw = prefs.getString(key, null) ?: return emptyList()
        val array = JSONArray(raw)
        (0 until array.length()).map { array.getString(it) }
    }.getOrDefault(emptyList())

    private fun readLabelOrder(): List<String> =
        readStringList(KEY_LABEL_ORDER).ifEmpty { DEFAULT_LABELS }

    private fun readStringMap(key: String): Map<String, String> = runCatching {
        val raw = prefs.getString(key, null) ?: return emptyMap()
        val json = JSONObject(raw)
        buildMap { for (k in json.keys()) put(k, json.getString(k)) }
    }.getOrDefault(emptyMap())

    private fun readLabels(): Map<Long, Set<String>> = runCatching {
        val raw = prefs.getString(KEY_LABELS, null) ?: return emptyMap()
        val json = JSONObject(raw)
        buildMap {
            for (key in json.keys()) {
                val array = json.getJSONArray(key)
                put(key.toLong(), (0 until array.length()).map { array.getString(it) }.toSet())
            }
        }
    }.getOrDefault(emptyMap())

    companion object {
        val DEFAULT_LABELS = listOf("עבודה", "אישי", "חברים")
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_LABELS = "labels"
        private const val KEY_LABEL_ORDER = "label_order"
        private const val KEY_LABEL_ICONS = "label_icons"
        private const val KEY_DEFAULT_FILTER_PHONE = "default_filter_phone"
        private const val KEY_DEFAULT_FILTER_CAR = "default_filter_car"
        private const val KEY_DIRECT_CALL = "direct_call"
    private const val KEY_BLOCKED_NUMBERS = "blocked_numbers"
        private const val KEY_MISSED_BADGES = "missed_call_badges"
        private const val KEY_FAVORITES_COLUMNS = "favorites_columns"

        private const val KEY_SPEED_DIAL = "speed_dial"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_THEME = "theme_mode"
        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"
        const val LANGUAGE_HEBREW = "he"
        const val LANGUAGE_ENGLISH = "en"
    }
}
