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
import com.harelco.kesher.data.Contact
import com.harelco.kesher.ui.components.Format
import com.harelco.kesher.util.Calls
import com.harelco.kesher.util.ContactPhotos
import com.harelco.kesher.util.TextUtils

/** Base for every car screen: shared data loading, calling and image helpers. */
abstract class KesherCarScreen(carContext: CarContext) : Screen(carContext) {

    protected fun ensureLoaded() {
        if (!CarData.loaded) CarData.load(carContext) { invalidate() }
    }

    protected fun call(number: String) {
        if (number.isNotBlank()) Calls.place(carContext, number, direct = true)
    }

    protected fun iconFor(context: Context, contact: Contact?): CarIcon? {
        val bitmap: Bitmap = contact?.let { ContactPhotos.loadBitmap(context, it.photoUri, 160) } ?: return null
        return CarIcon.Builder(IconCompat.createWithBitmap(bitmap)).build()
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

    override fun onGetTemplate(): Template {
        ensureLoaded()
        val list = ItemList.Builder()
            .addItem(
                Row.Builder()
                    .setTitle("מועדפים")
                    .addText("האנשים שסימנת, בסדר שקבעת")
                    .setBrowsable(true)
                    .setOnClickListener { screenManager.push(CarFavoritesScreen(carContext)) }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("שיחות אחרונות")
                    .addText("לחזור לשיחה בלחיצה")
                    .setBrowsable(true)
                    .setOnClickListener { screenManager.push(CarRecentsScreen(carContext)) }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("כל אנשי הקשר")
                    .addText("לפי אות, כולל עברית")
                    .setBrowsable(true)
                    .setOnClickListener { screenManager.push(CarLettersScreen(carContext)) }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("חייגן")
                    .addText("חיוג מספר")
                    .setBrowsable(true)
                    .setOnClickListener { screenManager.push(CarDialPadScreen(carContext)) }
                    .build()
            )
            .build()

        return ListTemplate.Builder()
            .setTitle("קשר")
            .setSingleList(list)
            .build()
    }
}

/** Favorites as a photo grid, keeping his order and the active label filter. */
class CarFavoritesScreen(carContext: CarContext) : KesherCarScreen(carContext) {

    override fun onGetTemplate(): Template {
        ensureLoaded()
        if (!CarData.loaded) return loadingTemplate("מועדפים")

        val filterAction = Action.Builder()
            .setTitle("סינון")
            .setOnClickListener { screenManager.push(CarFilterScreen(carContext)) }
            .build()

        val header = Header.Builder()
            .setTitle(
                CarData.selectedLabel?.let { "מועדפים · $it" } ?: "מועדפים"
            )
            .addEndHeaderAction(filterAction)
            .build()

        val visible = CarData.visibleFavorites()
        val gridItems = ItemList.Builder()
            .setNoItemsMessage(
                if (CarData.favorites.isEmpty()) "אין מועדפים עדיין. אפשר להוסיף מהטלפון."
                else "אין מועדפים בתווית הזו."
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
                    .setTitle("כל המועדפים")
                    .setOnClickListener { screenManager.push(CarAllFavoritesScreen(carContext)) }
                    .build()
            )
        }
        return builder.build()
    }
}

/** Every favorite as a list row, for when the grid cannot hold them all. */
class CarAllFavoritesScreen(carContext: CarContext) : KesherCarScreen(carContext) {

    override fun onGetTemplate(): Template {
        ensureLoaded()
        val list = ItemList.Builder().setNoItemsMessage("אין מועדפים.")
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
            .setTitle("כל המועדפים")
            .setSingleList(list.build())
            .build()
    }
}

/** Recent calls, newest first, one tap to call back. */
class CarRecentsScreen(carContext: CarContext) : KesherCarScreen(carContext) {

    override fun onGetTemplate(): Template {
        ensureLoaded()
        if (!CarData.loaded) return loadingTemplate("שיחות אחרונות")
        val list = ItemList.Builder().setNoItemsMessage("אין שיחות אחרונות.")
        for (entry in CarData.recents.take(25)) {
            val name = CarData.contactNameFor(entry)
            val contact = entry.contactId?.let { id -> CarData.contacts.firstOrNull { it.id == id } }
            val row = Row.Builder()
                .setTitle(name)
                .addText("${Format.callTypeLabel(entry.type)} · ${Format.time(entry.date)}")
                .setOnClickListener { call(entry.number) }
            iconFor(carContext, contact)?.let { row.setImage(it) }
            list.addItem(row.build())
        }
        return ListTemplate.Builder()
            .setTitle("שיחות אחרונות")
            .setSingleList(list.build())
            .build()
    }
}

/** Letter index, built only from letters that actually have contacts, Hebrew included. */
class CarLettersScreen(carContext: CarContext) : KesherCarScreen(carContext) {

    override fun onGetTemplate(): Template {
        ensureLoaded()
        if (!CarData.loaded) return loadingTemplate("אנשי קשר")

        val names = CarData.contacts.map { it.name }
        val letters = TextUtils.lettersWithMatches(names, TextUtils.hebrewLetters) +
            TextUtils.lettersWithMatches(names, TextUtils.latinLetters)

        val list = ItemList.Builder().setNoItemsMessage("אין אנשי קשר.")
        for (letter in letters) {
            val count = CarData.contacts.count { TextUtils.startsWithLetter(it.name, letter) }
            list.addItem(
                Row.Builder()
                    .setTitle(letter)
                    .addText("$count אנשי קשר")
                    .setBrowsable(true)
                    .setOnClickListener { screenManager.push(CarLetterContactsScreen(carContext, letter)) }
                    .build()
            )
        }
        return ListTemplate.Builder()
            .setTitle("אנשי קשר")
            .setSingleList(list.build())
            .build()
    }
}

/** Everyone whose name starts with one letter. */
class CarLetterContactsScreen(
    carContext: CarContext,
    private val letter: String,
) : KesherCarScreen(carContext) {

    override fun onGetTemplate(): Template {
        ensureLoaded()
        val list = ItemList.Builder().setNoItemsMessage("אין אנשי קשר באות הזו.")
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

    override fun onGetTemplate(): Template {
        ensureLoaded()
        val list = ItemList.Builder()
            .addItem(
                Row.Builder()
                    .setTitle("הכל")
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
            .setTitle("סינון לפי תווית")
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

    override fun onGetTemplate(): Template {
        val callAction = Action.Builder()
            .setTitle("התקשר")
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
            .setHeader(Header.Builder().setTitle("חייגן").build())
            .setPhoneNumber(typed)
            .setKeySecondaryTexts(secondary)
            .build()
    }
}
