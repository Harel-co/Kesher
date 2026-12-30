package com.harelco.kesher.data

import android.content.Context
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

    private val _labelOrder = MutableStateFlow(readLabelOrder())
    val labelOrder: StateFlow<List<String>> = _labelOrder.asStateFlow()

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
    fun snapshot(): KesherBackup = KesherBackup(
        favorites = _favoriteIds.value,
        labels = _labels.value,
        labelOrder = _labelOrder.value,
    )

    /** Replaces favorites, labels and chip order with a restored backup. */
    fun restore(backup: KesherBackup) {
        setFavorites(backup.favorites)
        _labels.value = backup.labels
        persistLabels(backup.labels)
        setLabelOrder(backup.labelOrder.ifEmpty { DEFAULT_LABELS })
    }

    fun setFavorites(ids: List<Long>) {
        _favoriteIds.value = ids
        prefs.edit().putString(KEY_FAVORITES, JSONArray(ids).toString()).apply()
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

    fun setLabelOrder(order: List<String>) {
        _labelOrder.value = order
        prefs.edit().putString(KEY_LABEL_ORDER, JSONArray(order).toString()).apply()
    }

    fun renameLabel(from: String, to: String) {
        val clean = to.trim()
        if (clean.isEmpty() || from == clean) return
        setLabelOrder(_labelOrder.value.map { if (it == from) clean else it }.distinct())
        val updated = _labels.value.mapValues { (_, set) ->
            if (from in set) (set - from) + clean else set
        }
        _labels.value = updated
        persistLabels(updated)
    }

    fun deleteLabel(label: String) {
        setLabelOrder(_labelOrder.value - label)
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
        private const val KEY_DIRECT_CALL = "direct_call"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_THEME = "theme_mode"
        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"
        const val LANGUAGE_HEBREW = "he"
        const val LANGUAGE_ENGLISH = "en"
    }
}
