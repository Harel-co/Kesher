package com.harelco.kesher

import android.provider.CallLog
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.testing.TestCarContext
import com.harelco.kesher.car.CarAllFavoritesScreen
import com.harelco.kesher.car.CarData
import com.harelco.kesher.car.CarDialPadScreen
import com.harelco.kesher.car.CarFavoritesScreen
import com.harelco.kesher.car.CarLetterContactsScreen
import com.harelco.kesher.car.CarLettersScreen
import com.harelco.kesher.car.CarRecentsScreen
import com.harelco.kesher.data.CallEntry
import com.harelco.kesher.data.Contact
import com.harelco.kesher.data.PhoneNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Drives the car screens the way the car host does - build the template and read it back -
 * so the car logic is tested without a head unit. What this cannot prove is how a real
 * Android Auto host renders the templates; it proves the data and structure we send.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CarScreensTest {

    private val carContext = TestCarContext.createCarContext(
        androidx.test.core.app.ApplicationProvider.getApplicationContext()
    )

    private fun contact(id: Long, name: String, number: String) = Contact(
        id = id,
        lookupKey = "key-$id",
        name = name,
        photoUri = null,
        starred = true,
        numbers = listOf(PhoneNumber(number, number, "נייד")),
    )

    private val dana = contact(1, "דנה כהן", "0521234567")
    private val avi = contact(2, "אבי מזרחי", "0537778899")
    private val maya = contact(3, "Maya Ben David", "0584443322")

    /**
     * The car library reads androidx.car.app.minCarApiLevel during the host handshake and
     * throws IllegalArgumentException when it is absent - the host then shows "has
     * encountered an unexpected error" before any screen is built. The template tests never
     * touch the handshake, so this checks the merged manifest directly.
     */
    @Test
    fun theCarHostFindsTheMinApiLevelItRequires() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val info = context.packageManager.getApplicationInfo(
            context.packageName,
            android.content.pm.PackageManager.GET_META_DATA,
        )
        val level = info.metaData?.getInt("androidx.car.app.minCarApiLevel", 0) ?: 0
        assertTrue("minCarApiLevel must be declared and at least 1, was $level", level >= 1)
        assertTrue("the car app descriptor must be present", info.metaData?.containsKey("com.google.android.gms.car.application") == true)
    }

    @Before
    fun seed() {
        CarData.contacts = listOf(dana, avi, maya)
        CarData.favorites = listOf(avi, dana, maya)
        CarData.labels = mapOf(1L to setOf("עבודה"), 2L to setOf("חברים"))
        CarData.labelOrder = listOf("עבודה", "אישי", "חברים")
        CarData.selectedLabel = null
        CarData.recents = listOf(
            CallEntry(1, "0521234567", "0521234567", "דנה כהן", CallLog.Calls.OUTGOING_TYPE, 3_000_000L, 60, 1),
            CallEntry(2, "0537778899", "0537778899", "אבי מזרחי", CallLog.Calls.MISSED_TYPE, 2_000_000L, 0, 2),
        )
        CarData.loaded = true
    }

    private fun gridTitles(screen: CarFavoritesScreen): List<String> {
        val template = screen.onGetTemplate() as GridTemplate
        return template.singleList!!.items.map { (it as GridItem).title.toString() }
    }

    private fun rowTitles(template: ListTemplate): List<String> =
        template.singleList!!.items.map { (it as Row).title.toString() }

    @Test
    fun favoritesKeepHisOrder() {
        assertEquals(listOf("אבי מזרחי", "דנה כהן", "Maya Ben David"), gridTitles(CarFavoritesScreen(carContext)))
    }

    @Test
    fun favoritesFollowTheLabelFilter() {
        CarData.selectedLabel = "עבודה"
        assertEquals(listOf("דנה כהן"), gridTitles(CarFavoritesScreen(carContext)))
        CarData.selectedLabel = "אישי"
        assertTrue(gridTitles(CarFavoritesScreen(carContext)).isEmpty())
    }

    @Test
    fun favoritesHeaderShowsTheActiveFilter() {
        CarData.selectedLabel = "חברים"
        val template = CarFavoritesScreen(carContext).onGetTemplate() as GridTemplate
        val title = template.header!!.title.toString()
        assertTrue(title.endsWith("· חברים"))
    }

    @Test
    fun lettersOfferOnlyLettersThatHaveContacts() {
        val rows = rowTitles(CarLettersScreen(carContext).onGetTemplate() as ListTemplate)
        // ד, א and M exist in the data; ג and B do not.
        assertTrue(rows.contains("ד"))
        assertTrue(rows.contains("א"))
        assertTrue(rows.contains("M"))
        assertTrue(!rows.contains("ג"))
        assertTrue(!rows.contains("B"))
    }

    @Test
    fun hebrewLetterListKeepsHebrewNames() {
        val rows = rowTitles(CarLetterContactsScreen(carContext, "ד").onGetTemplate() as ListTemplate)
        assertEquals(listOf("דנה כהן"), rows)
    }

    @Test
    fun recentsListCallsBackInOrder() {
        val rows = rowTitles(CarRecentsScreen(carContext).onGetTemplate() as ListTemplate)
        assertEquals(listOf("דנה כהן", "אבי מזרחי"), rows)
    }

    @Test
    fun allFavoritesScreenHoldsEveryFavorite() {
        val rows = rowTitles(CarAllFavoritesScreen(carContext).onGetTemplate() as ListTemplate)
        assertEquals(listOf("אבי מזרחי", "דנה כהן", "Maya Ben David"), rows)
    }

    @Test
    fun dialPadUsesTheHostKeypadTemplate() {
        val template = CarDialPadScreen(carContext).onGetTemplate()
        assertTrue(template is androidx.car.app.dialer.TelephoneKeypadTemplate)
    }
}
