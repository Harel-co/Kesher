package com.harelco.kesher.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * The only data the app owns is his own arrangement: which contacts are favorites, in what
 * order, and which labels they carry. This is the export/import format for it, so that
 * arrangement survives a phone change or an uninstall.
 */
data class KesherBackup(
    val version: Int = CURRENT_VERSION,
    /** Contact ids, kept so a version 1 file still restores and so the file is readable. */
    val favorites: List<Long>,
    val labels: Map<Long, Set<String>>,
    val labelOrder: List<String>,
    /**
     * The same favorites, described by what actually identifies a person rather than by the
     * device's own id: the lookup key and the numbers. Ids are local to one phone and one
     * account, so restoring them onto a new phone can hand a favorite to the wrong person.
     */
    val favoriteRefs: List<FavoriteRef> = emptyList(),
    val labelRefs: List<LabelRef> = emptyList(),
) {
    data class FavoriteRef(val id: Long, val lookupKey: String?, val numbers: List<String>)
    data class LabelRef(val lookupKey: String?, val numbers: List<String>, val labels: Set<String>)

    fun toJson(): String {
        val root = JSONObject()
        root.put("app", "kesher")
        root.put("version", version)
        root.put("favorites", JSONArray(favorites))
        root.put("favoriteRefs", JSONArray().apply {
            for (ref in favoriteRefs) {
                put(
                    JSONObject()
                        .put("id", ref.id)
                        .put("lookupKey", ref.lookupKey ?: "")
                        .put("numbers", JSONArray(ref.numbers))
                )
            }
        })
        root.put("labelRefs", JSONArray().apply {
            for (ref in labelRefs) {
                put(
                    JSONObject()
                        .put("lookupKey", ref.lookupKey ?: "")
                        .put("numbers", JSONArray(ref.numbers))
                        .put("labels", JSONArray(ref.labels.toList()))
                )
            }
        })
        root.put("labelOrder", JSONArray(labelOrder))
        val labelJson = JSONObject()
        for ((id, set) in labels) {
            if (set.isNotEmpty()) labelJson.put(id.toString(), JSONArray(set.toList()))
        }
        root.put("labels", labelJson)
        return root.toString(2)
    }

    companion object {
        const val CURRENT_VERSION = 2
        /** Returns null when the text is not a Kesher backup, rather than wiping his data. */
        fun fromJson(text: String): KesherBackup? = runCatching {
            val root = JSONObject(text)
            if (root.optString("app") != "kesher") return null
            // A file that says "kesher" but carries nothing used to restore as an empty
            // arrangement, wiping every favorite and label. Require the shape, not the marker.
            // A file carrying the marker and empty sections restored as "no favorites, no
            // labels", which wiped the arrangement. A real export always carries something.
            val hasSomething = listOf("favorites", "labelOrder", "favoriteRefs", "labelRefs").any {
                (root.optJSONArray(it)?.length() ?: 0) > 0
            } || (root.optJSONObject("labels")?.length() ?: 0) > 0
            if (!hasSomething) return null
            val version = root.optInt("version", 1)
            if (version < 1 || version > CURRENT_VERSION) return null
            val favorites = root.optJSONArray("favorites").toLongList()
            val order = root.optJSONArray("labelOrder").toStringList()
            val labelsJson = root.optJSONObject("labels")
            val labels = buildMap {
                if (labelsJson != null) {
                    for (key in labelsJson.keys()) {
                        val id = key.toLongOrNull() ?: continue
                        put(id, labelsJson.optJSONArray(key).toStringList().toSet())
                    }
                }
            }
            val refs = buildList {
                val array = root.optJSONArray("favoriteRefs") ?: JSONArray()
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val id = item.optLong("id", -1L)
                    if (id < 0) continue
                    add(
                        KesherBackup.FavoriteRef(
                            id = id,
                            lookupKey = item.optString("lookupKey").takeIf { it.isNotBlank() },
                            numbers = item.optJSONArray("numbers").toStringList(),
                        )
                    )
                }
            }
            val labelRefList = buildList {
                val array = root.optJSONArray("labelRefs") ?: JSONArray()
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val set = item.optJSONArray("labels").toStringList().toSet()
                    if (set.isEmpty()) continue
                    add(
                        KesherBackup.LabelRef(
                            lookupKey = item.optString("lookupKey").takeIf { it.isNotBlank() },
                            numbers = item.optJSONArray("numbers").toStringList(),
                            labels = set,
                        )
                    )
                }
            }
            KesherBackup(
                version = version,
                favorites = favorites,
                labels = labels,
                labelOrder = order,
                favoriteRefs = refs,
                labelRefs = labelRefList,
            )
        }.getOrNull()

        private fun JSONArray?.toLongList(): List<Long> {
            if (this == null) return emptyList()
            return (0 until length()).mapNotNull { runCatching { getLong(it) }.getOrNull() }
        }

        private fun JSONArray?.toStringList(): List<String> {
            if (this == null) return emptyList()
            return (0 until length()).mapNotNull { runCatching { getString(it) }.getOrNull() }
        }
    }
}
