package com.harelco.kesher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.harelco.kesher.data.PrefsStore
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
}
