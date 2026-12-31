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
    fun missingSectionsComeBackEmpty() {
        val restored = KesherBackup.fromJson("""{"app":"kesher"}""")
        assertEquals(emptyList<Long>(), restored!!.favorites)
        assertEquals(emptyMap<Long, Set<String>>(), restored.labels)
    }
}
