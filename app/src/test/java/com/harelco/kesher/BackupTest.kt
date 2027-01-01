package com.harelco.kesher

import com.harelco.kesher.data.KesherBackup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupTest {

    @Test
    fun roundTripKeepsOrderAndLabels() {
        val backup = KesherBackup(
            favorites = listOf(4L, 2L, 9L),
            labels = mapOf(4L to setOf("עבודה"), 2L to setOf("אישי", "חברים")),
            labelOrder = listOf("עבודה", "אישי", "חברים"),
        )
        val restored = KesherBackup.fromJson(backup.toJson())
        assertEquals(backup, restored)
    }

    @Test
    fun foreignJsonIsRejectedInsteadOfWipingData() {
        assertNull(KesherBackup.fromJson("""{"app":"something-else","favorites":[1,2]}"""))
        assertNull(KesherBackup.fromJson("not json at all"))
    }

    @Test
    fun aBackupWithOnlyFavoritesRestoresThatAndNothingElse() {
        // A section that is genuinely absent (here: labels) still comes back empty, but the
        // file has to carry at least one real section to be a backup at all.
        val restored = KesherBackup.fromJson("""{"app":"kesher","favorites":[7,9]}""")
        assertEquals(listOf(7L, 9L), restored!!.favorites)
        assertEquals(emptyMap<Long, Set<String>>(), restored.labels)
    }

    @Test
    fun aFileWithOnlyTheMarkerIsRejected() {
        // It used to parse, restore as empty, and take every favorite and label with it.
        assertNull(KesherBackup.fromJson("""{"app":"kesher"}"""))
    }

    @Test
    fun aFutureVersionIsRejectedRatherThanGuessedAt() {
        assertNull(KesherBackup.fromJson("""{"app":"kesher","version":99,"favorites":[1]}"""))
    }

    @Test
    fun aFileWithEmptySectionsIsRejectedRatherThanWiping() {
        // The marker plus an empty favorites array restored as "no favorites", which wiped the
        // arrangement. Nothing to restore is not a restore.
        assertNull(KesherBackup.fromJson("""{"app":"kesher","favorites":[]}"""))
        assertNull(KesherBackup.fromJson("""{"app":"kesher","favorites":[],"labels":{}}"""))
    }
}
