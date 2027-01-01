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
import com.harelco.kesher.car.CarFilterScreen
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

    @Test
    fun theCarOpensOnFavoritesWithFourTabs() {
        val template = try {
            com.harelco.kesher.car.CarMainScreen(carContext).buildTemplate() as androidx.car.app.model.TabTemplate
        } catch (e: Throwable) {
            throw AssertionError("TabTemplate failed: " + e.javaClass.name + ": " + e.message)
        }
        assertEquals(4, template.tabs.size)
        assertEquals("favorites", template.activeTabContentId)
        assertTrue("the favorites tab must show a grid", template.tabContents?.template is GridTemplate)
        val titles = template.tabs.map { it.title.toString() }
        assertTrue(titles.any { it.contains("Favorites") || it.contains("מועדפים") })
    }

    @Test
    fun aContactWithSeveralNumbersGetsAPickerWithOneRowPerNumber() {
        val multi = Contact(
            id = 99,
            lookupKey = "key-99",
            name = "דנה כהן",
            photoUri = null,
            starred = false,
            numbers = listOf(
                PhoneNumber("0521234567", "0521234567", "נייד"),
                PhoneNumber("039876543", "039876543", "עבודה"),
            ),
        )
        CarData.contacts = CarData.contacts + multi
        val template = com.harelco.kesher.car.CarContactNumbersScreen(carContext, 99).onGetTemplate() as ListTemplate
        assertEquals(2, template.singleList!!.items.size)
        CarData.contacts = CarData.contacts - multi
    }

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
        CarData.byId = CarData.contacts.associateBy { it.id }
        CarData.buildLetters(CarData.contacts)
        CarData.labels = mapOf(1L to setOf("עבודה"), 2L to setOf("חברים"))
        CarData.labelOrder = listOf("עבודה", "אישי", "חברים")
        CarData.selectedLabel = null
        CarData.recents = listOf(
            CallEntry(1, "0521234567", "0521234567", "דנה כהן", CallLog.Calls.OUTGOING_TYPE, 3_000_000L, 60, 1),
            CallEntry(2, "0537778899", "0537778899", "אבי מזרחי", CallLog.Calls.MISSED_TYPE, 2_000_000L, 0, 2),
        )
        CarData.loaded = true
    }

    /** Contact tiles only: the filter tile and the "show all" tile are controls, not people. */
    /** The favorites tab of the live car home: the template the host actually draws. */
    private fun favoritesGrid(): GridTemplate {
        val main = com.harelco.kesher.car.CarMainScreen(carContext).buildTemplate() as androidx.car.app.model.TabTemplate
        return main.tabContents!!.template as GridTemplate
    }

    private fun gridTitles(): List<String> {
        val template = favoritesGrid()
        val controls = setOf(
            carContext.getString(R.string.car_filter_all),
            carContext.getString(R.string.car_more_favorites),
        )
        return template.singleList!!.items
            .map { plain((it as GridItem).title.toString()) }
            // The filter tile always carries a "·" separator ("Filter · All" or "Filter · work"),
            // and it is a control, not a person. Titles come out in the app's own language here
            // while carContext answers in the test locale, so the separator is the stable marker.
            .filterNot { it in controls.map(::plain) || it.contains("·") }
    }

    /** Titles come out bidi-isolated for the Hebrew UI; comparisons want the bare text. */
    private fun plain(text: String): String =
        text.filterNot { it in '\u2066'..'\u2069' || it == '\u200e' || it == '\u200f' || it == '\u061c' }

    private fun rowTitles(template: ListTemplate): List<String> =
        template.singleList!!.items.map { (it as Row).title.toString() }

    /** Grid titles with the label chips removed: "All" and the labels themselves are not people. */
    private fun favoritesOnly(titles: List<String>): List<String> {
        val chips = CarData.labelOrder.map { it }.toSet()
        return titles.filterNot { it.removePrefix("✓ ").trim() in chips || it.removePrefix("✓ ").trim() == "הכל" || it.removePrefix("✓ ").trim() == "All" }
    }

    @Test
    fun favoritesKeepHisOrder() {
        // The grid opens with the label chips when they fit, so his favorites are the titles after
        // them, still in his order.
        val titles = gridTitles()
        assertEquals(listOf("אבי מזרחי", "דנה כהן", "Maya Ben David"), titles.takeLast(3))
    }

    @Test
    fun favoritesFollowTheLabelFilter() {
        CarData.selectedLabel = "עבודה"
        assertEquals(listOf("דנה כהן"), favoritesOnly(gridTitles()))
        CarData.selectedLabel = "אישי"
        assertTrue(favoritesOnly(gridTitles()).isEmpty())
    }

    @Test
    fun favoritesHeaderShowsTheActiveFilter() {
        CarData.selectedLabel = "חברים"
        val title = favoritesGrid().header!!.title.toString()
        assertTrue(title.endsWith("· חברים"))
    }

    /**
     * He saw exactly six favorites in the car and nothing else. The six was a hardcoded take(6) in
     * the live favorites tab - not a host limit - so every favorite past the sixth was unreachable.
     */
    @Test
    fun theGridShowsEveryFavoriteNotJustSix() {
        val many = (10L..17L).map { contact(it, "איש $it", "05000000$it") }
        CarData.favorites = many
        CarData.byId = (CarData.contacts + many).associateBy { it.id }
        val people = gridTitles().filter { it.startsWith("איש ") }
        assertEquals(8, people.size)
    }

    /** The filter is a tile in the grid, because his host drew no action strip to hold the icon. */
    @Test
    fun theGridCarriesTheFilterAsItsFirstTile() {
        val first = (favoritesGrid().singleList!!.items.first() as GridItem).title.toString()
        assertTrue("the first tile must be the filter, was: $first", plain(first).contains("·"))
        CarData.selectedLabel = "עבודה"
        assertTrue(plain((favoritesGrid().singleList!!.items.first() as GridItem).title.toString()).endsWith("· עבודה"))
    }

    /**
     * The dial pad is a tab's content, not a pushed screen. A BACK action there has nothing to pop,
     * and the host may reject the whole template for it.
     */
    @Test
    fun theDialPadTabHasNoBackAction() {
        val template = CarDialPadScreen(carContext).onGetTemplate()
            as androidx.car.app.dialer.TelephoneKeypadTemplate
        assertEquals(null, template.header?.startHeaderAction)
    }

    @Test
    fun lettersOfferOnlyLettersThatHaveContacts() {
        val rows = rowTitles(CarLettersScreen(carContext).onGetTemplate() as ListTemplate)
        // ד, א and M exist in the data; ג and B do not.
        assertTrue("rows were: $rows", rows.contains("ד"))
        assertTrue(rows.contains("א"))
        assertTrue(rows.contains("M"))
        assertTrue(!rows.contains("ג"))
        assertTrue(!rows.contains("B"))
    }

    /**
     * He tapped "#" in the car letter grid and got zero contacts. It was matched as a literal
     * first character; it means the names that do not start with a letter.
     */
    @Test
    fun theHashGroupHoldsEveryNameThatIsNotALetter() {
        val digit = contact(51, "123 מוסך", "0501112223")
        val emoji = contact(52, "★ אהוב", "0501112224")
        CarData.contacts = CarData.contacts + listOf(digit, emoji)
        CarData.buildLetters(CarData.contacts)
        assertEquals(2, CarData.otherCount)
        assertEquals(setOf(digit, emoji), CarData.contactsFor("#").toSet())
        val grid = com.harelco.kesher.car.CarLetterGridScreen(carContext).onGetTemplate() as GridTemplate
        val hash = grid.singleList!!.items.map { it as GridItem }.first { plain(it.title.toString()) == "#" }
        assertTrue("the # tile must say two contacts, was: " + hash.text, plain(hash.text.toString()).contains("2"))
        val rows = rowTitles(CarLetterContactsScreen(carContext, "#").onGetTemplate() as ListTemplate)
        assertEquals(listOf("123 מוסך", "★ אהוב"), rows.map(::plain))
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
        // Every favorite, then the head unit's own numbers as the last row: the car API level and
        // the content limits are the only way to see what a given host permits.
        assertEquals(listOf("אבי מזרחי", "דנה כהן", "Maya Ben David"), rows)
    }

    /**
     * The head unit's numbers must be reachable on every host, including one generous enough to
     * show every favorite in the grid - which is why they live on the filter screen and not at the
     * end of the favorites list.
     */
    @Test
    fun filterScreenCarriesTheHeadUnitNumbers() {
        val rows = rowTitles(CarFilterScreen(carContext).onGetTemplate() as ListTemplate)
        assertTrue(rows.any { it.startsWith("Car API") })
    }

    @Test
    fun dialPadUsesTheHostKeypadTemplate() {
        val template = CarDialPadScreen(carContext).onGetTemplate()
        assertTrue(template is androidx.car.app.dialer.TelephoneKeypadTemplate)
    }

    /**
     * His head unit answers any custom-titled action with "Action list exceeded max number of 0
     * actions with custom titles" and replaces the screen with an error. That limit is a host
     * setting the app cannot read, so the car app must never send one. Icon actions and the
     * built-in header actions are fine; anything carrying a title is not.
     */
    @Test
    fun noCarScreenSendsACustomTitledAction() {
        val screens = listOf(
            com.harelco.kesher.car.CarMainScreen(carContext),
            CarAllFavoritesScreen(carContext),
            CarRecentsScreen(carContext),
            CarLettersScreen(carContext),
            CarLetterContactsScreen(carContext, "ד"),
            CarDialPadScreen(carContext),
            com.harelco.kesher.car.CarFilterScreen(carContext),
        )
        val offenders = mutableListOf<String>()
        for (screen in screens) {
            collectTitledActions(screen.onGetTemplate(), screen::class.java.simpleName, offenders)
        }
        assertEquals(emptyList<String>(), offenders)
    }

    private fun collectTitledActions(
        template: androidx.car.app.model.Template,
        where: String,
        into: MutableList<String>,
    ) {
        val actions = mutableListOf<androidx.car.app.model.Action>()
        when (template) {
            is ListTemplate -> {
                template.headerAction?.let { actions += it }
                template.header?.let { header ->
                    header.startHeaderAction?.let { actions += it }
                    actions += header.endHeaderActions.filterNotNull()
                }
                template.actionStrip?.let { actions += it.actions }
                actions += template.actions
            }
            is GridTemplate -> {
                template.headerAction?.let { actions += it }
                template.actionStrip?.let { actions += it.actions }
            }
            is androidx.car.app.model.SearchTemplate -> {
                template.headerAction?.let { actions += it }
                template.actionStrip?.let { actions += it.actions }
            }
            is androidx.car.app.model.TabTemplate -> {
                template.headerAction?.let { actions += it }
                template.tabContents?.template?.let { collectTitledActions(it, where, into) }
            }
        }
        for (action in actions) {
            val title = action.title
            if (title != null) into += "$where: '$title'"
        }
    }

    /**
     * He reported screens with no way back. The host only draws its own back arrow when the
     * template carries no header action, so every pushed screen now sets one explicitly.
     */
    @Test
    fun everyPushedScreenOffersAWayBack() {
        val screens = listOf(
            CarAllFavoritesScreen(carContext),
            CarRecentsScreen(carContext),
            CarLettersScreen(carContext),
            CarLetterContactsScreen(carContext, "ד"),
            com.harelco.kesher.car.CarContactNumbersScreen(carContext, 1),
            com.harelco.kesher.car.CarFilterScreen(carContext),
        )
        val missing = mutableListOf<String>()
        for (screen in screens) {
            val template = screen.onGetTemplate()
            val action = when (template) {
                is ListTemplate -> template.header?.startHeaderAction
                is GridTemplate -> template.headerAction
                is androidx.car.app.model.SearchTemplate -> template.headerAction
                is androidx.car.app.dialer.TelephoneKeypadTemplate -> template.header?.startHeaderAction
                else -> null
            }
            val name = screen::class.java.simpleName
            if (action == null) missing += name
            else if (action.type != androidx.car.app.model.Action.TYPE_BACK) missing += "$name (not a back action)"
        }
        assertEquals(emptyList<String>(), missing)
    }

    @Test
    fun searchFindsPeopleByNameInHebrewAndByNumber() {
        assertEquals(listOf("דנה כהן"), CarData.search("דנה").map { it.name })
        // final letters fold: "ככ" is not how it is written, but "כה" is inside "כהן"
        assertEquals(listOf("דנה כהן"), CarData.search("כה").map { it.name })
        assertEquals(listOf("Maya Ben David"), CarData.search("maya").map { it.name })
        assertEquals(listOf("אבי מזרחי"), CarData.search("0537778899").map { it.name })
        assertEquals(listOf("אבי מזרחי"), CarData.search("7778899").map { it.name })
        assertEquals(emptyList<String>(), CarData.search("זזזז").map { it.name })
    }

    @Test
    fun searchTokensAllHaveToMatch() {
        assertEquals(listOf("דנה כהן"), CarData.search("דנה כהן").map { it.name })
        assertEquals(emptyList<String>(), CarData.search("דנה מזרחי").map { it.name })
    }

    @Test
    fun aCutCarListLeavesRoomToSaySo() {
        // Five people, a host that shows four rows, one fixed row: three rows are free, and one of
        // them goes to the "more" row, so two people show. Before this the list took three and
        // dropped the rest with no hint at all.
        assertEquals(2 to true, com.harelco.kesher.car.carListWindow(5, 4, fixedRows = 1))
    }

    @Test
    fun aListThatFitsIsNotCut() {
        assertEquals(3 to false, com.harelco.kesher.car.carListWindow(3, 4, fixedRows = 1))
        assertEquals(4 to false, com.harelco.kesher.car.carListWindow(4, 4, fixedRows = 0))
    }

    @Test
    fun aTinyHostStillShowsOneRow() {
        assertEquals(1 to true, com.harelco.kesher.car.carListWindow(9, 1, fixedRows = 1))
        assertEquals(1 to false, com.harelco.kesher.car.carListWindow(1, 1, fixedRows = 1))
    }
}
