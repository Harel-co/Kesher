package com.harelco.kesher.car

import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Tab
import androidx.car.app.model.TabContents
import androidx.car.app.model.TabTemplate
import androidx.car.app.model.Template
import com.harelco.kesher.R
import com.harelco.kesher.data.Contact
import com.harelco.kesher.ui.components.Format
import com.harelco.kesher.util.TextUtils
import com.harelco.kesher.util.ltrIsolated

/**
 * The car home: one screen holding the four tabs, the way Google's dialer does it.
 *
 * It opens straight on favorites - the thing a driver actually uses - with the label chips
 * on the strip above it, so a favorite is one press from launch and a filtered favorite is
 * two. The tab bar is drawn by the host, which is also what gives back navigation: switching
 * tabs never stacks screens.
 */
class CarMainScreen(carContext: CarContext) : KesherCarScreen(carContext) {

    private var activeTab: String = TAB_FAVORITES

    // One dial pad instance for the life of the screen. Building a fresh one per redraw reset
    // the typed number every time the host asked for the template again.
    private val dialPad: CarDialPadScreen by lazy { CarDialPadScreen(carContext) }

    private val tabCallback = object : TabTemplate.TabCallback {
        override fun onTabSelected(tabContentId: String) {
            if (tabContentId != activeTab) {
                activeTab = tabContentId
                invalidate()
            }
        }
    }

    override fun buildTemplate(): Template {
        ensureLoaded()
        if (!CarData.loaded) return loadingTemplate(str(R.string.car_favorites))

        val builder = TabTemplate.Builder(tabCallback)
            // The host requires the app icon in the tab template's header action.
            .setHeaderAction(Action.APP_ICON)
            .addTab(tab(TAB_FAVORITES, R.string.car_favorites, R.drawable.ic_star))
            .addTab(tab(TAB_RECENTS, R.string.car_recents, R.drawable.ic_history))
            .addTab(tab(TAB_CONTACTS, R.string.car_contacts, R.drawable.ic_people))
            .addTab(tab(TAB_KEYPAD, R.string.car_dialpad, R.drawable.ic_dialpad))
            .setActiveTabContentId(activeTab)
            .setTabContents(TabContents.Builder(contentFor(activeTab)).build())
        return builder.build()
    }

    private fun tab(id: String, titleRes: Int, iconRes: Int): Tab =
        Tab.Builder()
            .setTitle(str(titleRes))
            .setContentId(id)
            .setIcon(CarIcons.fromDrawable(carContext, iconRes))
            .build()

    private fun contentFor(id: String): Template = when (id) {
        TAB_RECENTS -> recentsContent()
        TAB_CONTACTS -> contactsContent()
        TAB_KEYPAD -> dialPad.buildTemplate()
        else -> favoritesContent()
    }

    /**
     * Favorites, one press to call.
     *
     * Both controls live inside the grid, because his host drew no action strip at all: the label
     * filters were behind an icon that never appeared. The first tile is the filter and says which
     * one is active; when the host cannot fit every favorite, the last tile opens the rest.
     */
    private fun favoritesContent(): Template {
        val visible = CarData.visibleFavorites().filter { it.numbers.isNotEmpty() }
        val limit = gridLimit()
        // The filter tile always takes one place, and "more" takes another when people are left over.
        val room = (limit - 1).coerceAtLeast(1)
        val overflow = visible.size > room
        val shown = visible.take(if (overflow) (room - 1).coerceAtLeast(1) else room)

        val items = ItemList.Builder().setNoItemsMessage(
            if (CarData.favorites.isEmpty()) str(R.string.car_no_favorites) else str(R.string.car_no_favorites_label)
        )
        items.addItem(
            GridItem.Builder()
                .setTitle(
                    CarData.selectedLabel?.let { str(R.string.car_filter) + " · " + it }
                        ?: str(R.string.car_filter_all)
                )
                .setImage(CarIcons.fromDrawable(carContext, R.drawable.ic_tune), GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener { screenManager.push(CarFilterScreen(carContext)) }
                .build()
        )
        for (contact in shown) {
            items.addItem(
                GridItem.Builder()
                    .setTitle(contact.name)
                    .setImage(iconFor(carContext, contact) ?: CarIcons.letterTile(contact.initials), GridItem.IMAGE_TYPE_LARGE)
                    .setOnClickListener { callOrPick(contact) }
                    .build()
            )
        }
        if (overflow) {
            items.addItem(
                GridItem.Builder()
                    .setTitle(str(R.string.car_more_favorites))
                    .setImage(CarIcons.fromDrawable(carContext, R.drawable.ic_people), GridItem.IMAGE_TYPE_ICON)
                    .setOnClickListener { screenManager.push(CarAllFavoritesScreen(carContext)) }
                    .build()
            )
        }

        // The only way to see what a given host allows: its own content limit, once per template.
        CarLog.line(carContext, "favorites grid: hostLimit=" + limit + " visible=" + visible.size + " shown=" + shown.size)

        val title = CarData.selectedLabel?.let { str(R.string.car_favorites) + " · " + it } ?: str(R.string.car_favorites)
        return GridTemplate.Builder()
            .setHeader(androidx.car.app.model.Header.Builder().setTitle(title).build())
            .setSingleList(items.build())
            // Medium, not large: the host picks the column count from the item size, and large gave
            // three across on his head unit where the native dialer shows five.
            .setItemSize(GridTemplate.ITEM_SIZE_MEDIUM)
            .setItemImageShape(GridTemplate.ITEM_IMAGE_SHAPE_CIRCLE)
            .build()
    }

    private fun recentsContent(): Template {
        val items = ItemList.Builder().setNoItemsMessage(str(R.string.car_no_recents))
        // The host's own list limit, not a hard 25: a small host truncated the list anyway and a
        // large one could show more than we sent. When there are more calls than the host shows,
        // the list says so instead of just stopping: a driver cannot tell a short list from a
        // truncated one.
        val (shown, truncated) = carListWindow(CarData.recents.size, listLimit(), fixedRows = 0)
        for (entry in CarData.recents.take(shown)) {
            val contact = entry.contactId?.let { id -> CarData.byId[id] }
            val row = Row.Builder()
                .setTitle(CarData.contactNameFor(entry))
                .addText(
                    str(Format.callTypeLabelRes(entry.type)) + " · " +
                        Format.time(entry.date, appLocale())
                )
                .setOnClickListener { call(entry.number) }
            // Missed and blocked calls get the call-type icon; every other call keeps the person's
            // photo, because a face is what he looks for on a recent list.
            (callTypeIcon(entry.type) ?: iconFor(carContext, contact))?.let { row.setImage(it) }
            items.addItem(row.build())
        }
        if (truncated) {
            items.addItem(Row.Builder().setTitle(str(R.string.car_more_recents)).build())
        }
        return ListTemplate.Builder().setSingleList(items.build()).build()
    }

    /**
     * Contacts is one list, and the first row is the way to jump into it. That row opens the
     * letter grid, not the host's search template: while the car is moving the host allows voice
     * search only, which makes a typing field useless at exactly the moment it is wanted. Letters
     * are buttons, so they stay usable, and they cover Hebrew as well as Latin.
     */
    private fun contactsContent(): Template {
        val items = ItemList.Builder().setNoItemsMessage(str(R.string.car_no_contacts))
        items.addItem(
            Row.Builder()
                .setTitle(str(R.string.car_search))
                .setImage(CarIcons.fromDrawable(carContext, R.drawable.ic_search), Row.IMAGE_TYPE_ICON)
                .setBrowsable(true)
                .setOnClickListener { screenManager.push(CarLetterGridScreen(carContext)) }
                .build()
        )
        // Numberless contacts are dropped before the host's limit is applied, not after: taking
        // first and skipping afterwards left rows of empty space and a list that claimed to hold
        // more people than it showed.
        val callable = CarData.contacts.filter { it.numbers.isNotEmpty() }
        // The search row takes one place, so the window is one row smaller than the host's limit.
        val (room, cut) = carListWindow(callable.size, listLimit(), fixedRows = 1)
        val shown = callable.take(room)
        for (contact in shown) {
            val row = Row.Builder()
                .setTitle(contact.name)
                .addText(contactSubtitle(contact))
                .setOnClickListener { callOrPick(contact) }
            iconFor(carContext, contact)?.let { row.setImage(it) }
            items.addItem(row.build())
        }
        if (cut) {
            items.addItem(
                Row.Builder()
                    .setTitle(str(R.string.car_more_contacts))
                    .setImage(CarIcons.fromDrawable(carContext, R.drawable.ic_people), Row.IMAGE_TYPE_ICON)
                    .setBrowsable(true)
                    .setOnClickListener { screenManager.push(CarLetterGridScreen(carContext)) }
                    .build()
            )
        }
        return ListTemplate.Builder()
            .setTitle(str(R.string.car_contacts))
            .setSingleList(items.build())
            .build()
    }

    private companion object {
        const val TAB_FAVORITES = "favorites"
        const val TAB_RECENTS = "recents"
        const val TAB_CONTACTS = "contacts"
        const val TAB_KEYPAD = "keypad"
    }
}
