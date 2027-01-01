package com.harelco.kesher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.harelco.kesher.data.Contact
import com.harelco.kesher.data.KesherBackup
import com.harelco.kesher.data.PhoneNumber
import com.harelco.kesher.data.PrefsStore
import com.harelco.kesher.util.TextUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Label icons and the two open-on filters have to survive a restart. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PrefsStoreTest {

    private fun store() = PrefsStore(ApplicationProvider.getApplicationContext<Context>())

    @Test
    fun labelIconIsStoredAndReplaced() {
        val prefs = store()
        prefs.setLabelIcon("עבודה", "briefcase")
        assertEquals("briefcase", prefs.labelIcons.value["עבודה"])
        prefs.setLabelIcon("עבודה", "work")
        assertEquals("work", prefs.labelIcons.value["עבודה"])
        prefs.setLabelIcon("עבודה", null)
        assertNull(prefs.labelIcons.value["עבודה"])
    }

    @Test
    fun renamingALabelCarriesItsIconAndDefaultFilter() {
        val prefs = store()
        prefs.setLabelOrder(listOf("עבודה", "אישי"))
        prefs.setLabelIcon("עבודה", "work")
        prefs.setDefaultFilterPhone("עבודה")
        prefs.setDefaultFilterCar("עבודה")
        prefs.renameLabel("עבודה", "עסקים")
        assertEquals("work", prefs.labelIcons.value["עסקים"])
        assertNull(prefs.labelIcons.value["עבודה"])
        assertEquals("עסקים", prefs.defaultFilterPhone.value)
        assertEquals("עסקים", prefs.defaultFilterCar.value)
    }

    @Test
    fun deletingALabelClearsItsIconAndDefaults() {
        val prefs = store()
        prefs.setLabelOrder(listOf("עבודה", "אישי"))
        prefs.setLabelIcon("אישי", "home")
        prefs.setDefaultFilterCar("אישי")
        prefs.deleteLabel("אישי")
        assertNull(prefs.labelIcons.value["אישי"])
        assertNull(prefs.defaultFilterCar.value)
    }

    @Test
    fun bothDefaultsStartEmpty() {
        val prefs = store()
        assertNull(prefs.defaultFilterPhone.value)
        assertNull(prefs.defaultFilterCar.value)
    }

    private fun contact(id: Long, key: String, name: String, number: String) = Contact(
        id = id, lookupKey = key, name = name, photoUri = null, starred = false,
        numbers = listOf(PhoneNumber(number, TextUtils.normalizeNumber(number), "נייד")),
    )

    @Test
    fun aBackupFindsTheSamePeopleOnAPhoneWithDifferentIds() {
        val prefs = store()
        val dana = contact(1, "key-dana", "דנה כהן", "0521234567")
        prefs.setFavorites(listOf(1))
        prefs.setLabelsFor(1, setOf("עבודה"))
        val json = prefs.snapshot(listOf(dana)).toJson()

        // A different phone: same people, different ids, same lookup keys.
        val otherPhone = listOf(
            contact(41, "key-other", "מישהו אחר", "0500000000"),
            contact(77, "key-dana", "דנה כהן", "0521234567"),
        )
        val restored = store()
        restored.restore(KesherBackup.fromJson(json)!!, otherPhone)
        assertEquals(listOf(77L), restored.favoriteIds.value)
        assertEquals(setOf("עבודה"), restored.labels.value[77L])
    }

    @Test
    fun aBackupWithoutLookupKeysStillFindsThePersonByNumber() {
        val prefs = store()
        prefs.setFavorites(listOf(1))
        val json = prefs.snapshot(emptyList()).toJson()  // ids only, like a version 1 file
        val otherPhone = listOf(contact(77, "key-dana", "דנה כהן", "0521234567"))

        val byNumber = KesherBackup.fromJson(json)!!.let { backup ->
            backup.copy(
                favoriteRefs = listOf(KesherBackup.FavoriteRef(1, null, listOf("0521234567"))),
            )
        }
        val restored = store()
        restored.restore(byNumber, otherPhone)
        assertEquals(listOf(77L), restored.favoriteIds.value)
    }

    @Test
    fun aVersionOneFileStillRestoresById() {
        val prefs = store()
        prefs.setFavorites(listOf(1, 2))
        val json = prefs.snapshot(emptyList()).toJson()
        val restored = store()
        restored.restore(KesherBackup.fromJson(json)!!, emptyList())
        assertEquals(listOf(1L, 2L), restored.favoriteIds.value)
    }

    @Test
    fun thePreviewCountsOnlyWhatResolvesHere() {
        // The confirmation used to count the refs in the file, so it promised two favorites on a
        // phone that only has one of them. It has to promise what the restore will keep.
        val dana = contact(1, "key-dana", "דנה כהן", "0521234567")
        val prefs = store()
        prefs.setFavorites(listOf(1))
        val json = prefs.snapshot(listOf(dana)).toJson()
        val backup = KesherBackup.fromJson(json)!!.let {
            it.copy(
                favoriteRefs = it.favoriteRefs + KesherBackup.FavoriteRef(
                    999, "key-gone", listOf("0509999999"),
                ),
            )
        }
        val otherPhone = listOf(contact(77, "key-dana", "דנה כהן", "0521234567"))

        val preview = store().preview(backup, otherPhone)
        assertEquals(1, preview.favorites)
        assertEquals(1, preview.unresolved)
    }
}
