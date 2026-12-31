package com.harelco.kesher.car

import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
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

    /** Favorites, one press to call, with the label chips on the strip above. */
    private fun favoritesContent(): Template {
        val visible = CarData.visibleFavorites().filter { it.numbers.isNotEmpty() }
        val items = ItemList.Builder().setNoItemsMessage(
            if (CarData.favorites.isEmpty()) str(R.string.car_no_favorites) else str(R.string.car_no_favorites_label)
        )
        for (contact in visible.take(6)) {
            if (contact.numbers.isEmpty()) continue
            items.addItem(
                GridItem.Builder()
                    .setTitle(contact.name)
                    .setImage(iconFor(carContext, contact) ?: CarIcons.letterTile(contact.initials), GridItem.IMAGE_TYPE_LARGE)
                    .setOnClickListener { callOrPick(contact) }
                    .build()
            )
        }

        // People only in the grid. Filtering lives on the action strip as an icon, because his
        // host allows zero actions with a custom title and a control tile among people reads as
        // a person. The active filter stays visible in the template title.
        return GridTemplate.Builder()
            .setTitle(CarData.selectedLabel?.let { str(R.string.car_favorites) + " · " + it } ?: str(R.string.car_favorites))
            .setSingleList(items.build())
            .setItemSize(GridTemplate.ITEM_SIZE_LARGE)
            .setItemImageShape(GridTemplate.ITEM_IMAGE_SHAPE_CIRCLE)
            .setActionStrip(favoritesStrip(showAll = visible.size > 6))
            .build()
    }

    /**
     * The controls of the favorites tab, as icon actions: no titles, which is the only kind his
     * host accepts, and no control tiles sitting among the people.
     */
    private fun favoritesStrip(showAll: Boolean): ActionStrip {
        val builder = ActionStrip.Builder()
        if (showAll) {
            builder.addAction(
                Action.Builder()
                    .setIcon(CarIcons.fromDrawable(carContext, R.drawable.ic_star))
                    .setOnClickListener { screenManager.push(CarAllFavoritesScreen(carContext)) }
                    .build()
            )
        }
        builder.addAction(
            Action.Builder()
                .setIcon(CarIcons.fromDrawable(carContext, R.drawable.ic_tune))
                .setOnClickListener { screenManager.push(CarFilterScreen(carContext)) }
                .build()
        )
        return builder.build()
    }

    private fun recentsContent(): Template {
        val items = ItemList.Builder().setNoItemsMessage(str(R.string.car_no_recents))
        for (entry in CarData.recents.take(25)) {
            val contact = entry.contactId?.let { id -> CarData.byId[id] }
            val row = Row.Builder()
                .setTitle(CarData.contactNameFor(entry))
                .addText(
                    str(Format.callTypeLabelRes(entry.type)) + " · " +
                        Format.time(entry.date, appLocale())
                )
                .setOnClickListener { call(entry.number) }
            (callTypeIcon(entry.type) ?: iconFor(carContext, contact))?.let { row.setImage(it) }
            items.addItem(row.build())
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
        for (contact in CarData.contacts.take(listLimit())) {
            if (contact.numbers.isEmpty()) continue
            val row = Row.Builder()
                .setTitle(contact.name)
                .addText(contactSubtitle(contact))
                .setOnClickListener { callOrPick(contact) }
            iconFor(carContext, contact)?.let { row.setImage(it) }
            items.addItem(row.build())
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
