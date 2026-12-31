package com.harelco.kesher.car

import android.content.Context
import android.graphics.Bitmap
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.annotations.ExperimentalCarApi
import androidx.car.app.dialer.TelephoneKeypadTemplate
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.CarText
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.core.graphics.drawable.IconCompat
import com.harelco.kesher.R
import com.harelco.kesher.data.Contact
import com.harelco.kesher.ui.components.Format
import com.harelco.kesher.util.Calls
import com.harelco.kesher.util.ContactPhotos
import com.harelco.kesher.util.TextUtils

/** Base for every car screen: shared data loading, calling and image helpers. */
abstract class KesherCarScreen(carContext: CarContext) : Screen(carContext) {

    /**
     * What this screen wants to show. The host never sees an exception from it: a throw here
     * becomes the host's generic error screen with the stack trace dropped, so [onGetTemplate]
     * catches it, records it for the settings screen, and shows the failure on the car instead.
     */
    abstract fun buildTemplate(): Template

    final override fun onGetTemplate(): Template = try {
        buildTemplate()
    } catch (error: Throwable) {
        CarLog.error(carContext, this::class.java.simpleName, error)
        errorTemplate(error)
    }

    private fun errorTemplate(error: Throwable): Template {
        val detail = (error.message ?: error.javaClass.simpleName).take(180)
        return ListTemplate.Builder()
            .setTitle(str(R.string.car_error_title))
            .setSingleList(
                ItemList.Builder()
                    .addItem(
                        Row.Builder()
                            .setTitle(CarText.create(str(R.string.car_error_body)))
                            .addText(detail)
                            .build()
                    )
                    .build()
            )
            .build()
    }

    /** Strings follow the app's chosen language, including English, while the contact data stays Hebrew. */
    protected fun str(resId: Int): String = carContext.getString(resId)

    protected fun ensureLoaded() {
        if (!CarData.loaded) CarData.load(carContext) { invalidate() }
    }

    protected fun call(number: String) {
        if (number.isNotBlank()) Calls.place(carContext, number, direct = true)
    }

    protected fun iconFor(context: Context, contact: Contact?): CarIcon? {
        if (contact == null) return null
        return CarIcons.forContact(context, contact.name, contact.initials, contact.photoUri)
    }

    protected fun loadingTemplate(title: String): Template =
        ListTemplate.Builder()
            .setTitle(title)
            .setLoading(true)
            .setSingleList(ItemList.Builder().build())
            .build()
}

/** Root screen: four ways in, one tap each. */
class CarHomeScreen(carContext: CarContext) : KesherCarScreen(carContext) {

    override fun buildTemplate(): Template {
        ensureLoaded()
        val list = ItemList.Builder()
            .addItem(
                Row.Builder()
                    .setTitle(str(R.string.car_favorites))
                    .addText(str(R.string.car_favorites_sub))
                    .setBrowsable(true)
                    .setOnClickListener { screenManager.push(CarFavoritesScreen(carContext)) }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle(str(R.string.car_recents))
                    .addText(str(R.string.car_recents_sub))
                    .setBrowsable(true)
                    .setOnClickListener { screenManager.push(CarRecentsScreen(carContext)) }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle(str(R.string.car_contacts))
                    .addText(str(R.string.car_contacts_sub))
                    .setBrowsable(true)
                    .setOnClickListener { screenManager.push(CarLettersScreen(carContext)) }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle(str(R.string.car_dialpad))
                    .addText(str(R.string.car_dialpad_sub))
                    .setBrowsable(true)
                    .setOnClickListener { screenManager.push(CarDialPadScreen(carContext)) }
                    .build()
            )
            .build()

        return ListTemplate.Builder()
            .setTitle(str(R.string.car_root_title))
            .setSingleList(list)
            .build()
    }
}

/** Favorites as a photo grid, keeping his order and the active label filter. */
class CarFavoritesScreen(carContext: CarContext) : KesherCarScreen(carContext) {

    override fun buildTemplate(): Template {
        ensureLoaded()
        if (!CarData.loaded) return loadingTemplate(str(R.string.car_favorites))

        val filterAction = Action.Builder()
            .setTitle(str(R.string.car_filter))
            .setOnClickListener { screenManager.push(CarFilterScreen(carContext)) }
            .build()

        val header = Header.Builder()
            .setTitle(
                CarData.selectedLabel?.let { str(R.string.car_favorites) + " · " + it } ?: str(R.string.car_favorites)
            )
            .addEndHeaderAction(filterAction)
            .build()

        val visible = CarData.visibleFavorites()
        val gridItems = ItemList.Builder()
            .setNoItemsMessage(
                if (CarData.favorites.isEmpty()) str(R.string.car_no_favorites)
                else str(R.string.car_no_favorites_label)
            )

        for (contact in visible.take(6)) {
            val number = contact.primaryNumber ?: continue
            val builder = GridItem.Builder()
                .setTitle(contact.name)
                .setOnClickListener { call(number) }
            iconFor(carContext, contact)?.let { builder.setImage(it, GridItem.IMAGE_TYPE_LARGE) }
            gridItems.addItem(builder.build())
        }

        val builder = GridTemplate.Builder()
            .setHeader(header)
            .setSingleList(gridItems.build())
            .setItemSize(GridTemplate.ITEM_SIZE_LARGE)
            .setItemImageShape(GridTemplate.ITEM_IMAGE_SHAPE_CIRCLE)

        if (visible.size > 6) {
            builder.addAction(
                Action.Builder()
                    .setTitle(str(R.string.car_all_favorites))
                    .setOnClickListener { screenManager.push(CarAllFavoritesScreen(carContext)) }
                    .build()
            )
        }
        return builder.build()
    }
}

/** Every favorite as a list row, for when the grid cannot hold them all. */
class CarAllFavoritesScreen(carContext: CarContext) : KesherCarScreen(carContext) {

    override fun buildTemplate(): Template {
        ensureLoaded()
        val list = ItemList.Builder().setNoItemsMessage(str(R.string.car_no_favorites))
        for (contact in CarData.visibleFavorites()) {
            val number = contact.primaryNumber ?: continue
            val row = Row.Builder()
                .setTitle(contact.name)
                .addText(contact.numbers.firstOrNull()?.let { "${it.label} · ${it.number}" } ?: number)
                .setOnClickListener { call(number) }
            iconFor(carContext, contact)?.let { row.setImage(it) }
            list.addItem(row.build())
        }
        return ListTemplate.Builder()
            .setTitle(str(R.string.car_all_favorites))
            .setSingleList(list.build())
            .build()
    }
}

/** Recent calls, newest first, one tap to call back. */
class CarRecentsScreen(carContext: CarContext) : KesherCarScreen(carContext) {

    override fun buildTemplate(): Template {
        ensureLoaded()
        if (!CarData.loaded) return loadingTemplate(str(R.string.car_recents))
        val list = ItemList.Builder().setNoItemsMessage(str(R.string.car_no_recents))
        for (entry in CarData.recents.take(25)) {
            val name = CarData.contactNameFor(entry)
            val contact = entry.contactId?.let { id -> CarData.contacts.firstOrNull { it.id == id } }
            val row = Row.Builder()
                .setTitle(name)
                .addText(
                    carContext.getString(Format.callTypeLabelRes(entry.type)) + " · " +
                        Format.time(entry.date, java.util.Locale.getDefault())
                )
                .setOnClickListener { call(entry.number) }
            iconFor(carContext, contact)?.let { row.setImage(it) }
            list.addItem(row.build())
        }
        return ListTemplate.Builder()
            .setTitle(str(R.string.car_recents))
            .setSingleList(list.build())
            .build()
    }
}

/** Letter index, built only from letters that actually have contacts, Hebrew included. */
class CarLettersScreen(carContext: CarContext) : KesherCarScreen(carContext) {

    override fun buildTemplate(): Template {
        ensureLoaded()
        if (!CarData.loaded) return loadingTemplate(str(R.string.car_contacts))

        val names = CarData.contacts.map { it.name }
        val letters = TextUtils.lettersWithMatches(names, TextUtils.hebrewLetters) +
            TextUtils.lettersWithMatches(names, TextUtils.latinLetters)

        val list = ItemList.Builder().setNoItemsMessage(str(R.string.car_no_contacts))
        for (letter in letters) {
            val count = CarData.contacts.count { TextUtils.startsWithLetter(it.name, letter) }
            list.addItem(
                Row.Builder()
                    .setTitle(letter)
                    .addText(carContext.resources.getQuantityString(R.plurals.car_contact_count, count, count))
                    .setBrowsable(true)
                    .setOnClickListener { screenManager.push(CarLetterContactsScreen(carContext, letter)) }
                    .build()
            )
        }
        return ListTemplate.Builder()
            .setTitle(str(R.string.car_contacts))
            .setSingleList(list.build())
            .build()
    }
}

/** Everyone whose name starts with one letter. */
class CarLetterContactsScreen(
    carContext: CarContext,
    private val letter: String,
) : KesherCarScreen(carContext) {

    override fun buildTemplate(): Template {
        ensureLoaded()
        val list = ItemList.Builder().setNoItemsMessage(str(R.string.car_no_letter_contacts))
        for (contact in CarData.contacts.filter { TextUtils.startsWithLetter(it.name, letter) }) {
            val number = contact.primaryNumber ?: continue
            val row = Row.Builder()
                .setTitle(contact.name)
                .addText(contact.numbers.firstOrNull()?.number ?: number)
                .setOnClickListener { call(number) }
            iconFor(carContext, contact)?.let { row.setImage(it) }
            list.addItem(row.build())
        }
        return ListTemplate.Builder()
            .setTitle(letter)
            .setSingleList(list.build())
            .build()
    }
}

/** Label filter for the car, mirroring the phone's chips. */
class CarFilterScreen(carContext: CarContext) : KesherCarScreen(carContext) {

    override fun buildTemplate(): Template {
        ensureLoaded()
        val list = ItemList.Builder()
            .addItem(
                Row.Builder()
                    .setTitle(str(R.string.labels_all))
                    .setOnClickListener {
                        CarData.selectedLabel = null
                        screenManager.pop()
                    }
                    .build()
            )
        for (label in CarData.labelOrder) {
            list.addItem(
                Row.Builder()
                    .setTitle(label)
                    .setOnClickListener {
                        CarData.selectedLabel = label
                        screenManager.pop()
                    }
                    .build()
            )
        }
        return ListTemplate.Builder()
            .setTitle(str(R.string.car_filter_title))
            .setSingleList(list.build())
            .build()
    }
}

/**
 * The car dial pad. The host draws the keys; the Hebrew letters ride along as the
 * secondary key text so a Hebrew speaker sees the same layout as on the phone.
 */
@OptIn(ExperimentalCarApi::class)
class CarDialPadScreen(carContext: CarContext) : KesherCarScreen(carContext) {

    private var typed: String = ""

    override fun buildTemplate(): Template {
        // A car keypad's primary action is an icon action; custom-titled actions are rejected.
        val callAction = Action.Builder()
            .setIcon(CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_call)).build())
            .setBackgroundColor(androidx.car.app.model.CarColor.GREEN)
            .setOnClickListener { call(typed) }
            .build()

        val secondary = mapOf(
            TelephoneKeypadTemplate.KEY_TWO to CarText.Builder("אבג"),
            TelephoneKeypadTemplate.KEY_THREE to CarText.Builder("דהו"),
            TelephoneKeypadTemplate.KEY_FOUR to CarText.Builder("זחט"),
            TelephoneKeypadTemplate.KEY_FIVE to CarText.Builder("יכלמ"),
            TelephoneKeypadTemplate.KEY_SIX to CarText.Builder("נסעפ"),
            TelephoneKeypadTemplate.KEY_SEVEN to CarText.Builder("צקרש"),
            TelephoneKeypadTemplate.KEY_EIGHT to CarText.Builder("ת"),
        ).mapValues { it.value.build() }

        return TelephoneKeypadTemplate.Builder(callAction) { number ->
            typed = number
        }
            .setHeader(Header.Builder().setTitle(str(R.string.car_dialpad)).build())
            .setPhoneNumber(typed)
            .setKeySecondaryTexts(secondary)
            .build()
    }
}
