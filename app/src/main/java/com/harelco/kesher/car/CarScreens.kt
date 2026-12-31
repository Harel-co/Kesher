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
import com.harelco.kesher.util.withLanguage
import com.harelco.kesher.util.ContactPhotos
import com.harelco.kesher.util.TextUtils
import com.harelco.kesher.util.ltrIsolated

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

    /**
     * What a driver sees when a screen cannot be built. Not the exception: that goes to the
     * car log for the settings screen. A raw stack message on a head unit reads like a crash,
     * and there is nothing a driver can do with it.
     */
    private fun errorTemplate(error: Throwable): Template {
        val row = Row.Builder()
            .setTitle(CarText.create(str(R.string.car_error_body)))
        if (com.harelco.kesher.BuildConfig.DEBUG) {
            row.addText((error.message ?: error.javaClass.simpleName).take(120))
        }
        return ListTemplate.Builder()
            .setHeader(
                Header.Builder()
                    .setTitle(str(R.string.car_error_title))
                    .apply { backActionIfPushed()?.let { setStartHeaderAction(it) } }
                    .build()
            )
            .setSingleList(ItemList.Builder().addItem(row.build()).build())
            .build()
    }

    /** The icon a call log row deserves: missed and blocked calls are the ones worth seeing. */
    protected fun callTypeIcon(type: Int): CarIcon? = when (type) {
        android.provider.CallLog.Calls.MISSED_TYPE -> CarIcons.fromDrawable(carContext, R.drawable.ic_call_missed)
        android.provider.CallLog.Calls.REJECTED_TYPE,
        android.provider.CallLog.Calls.BLOCKED_TYPE -> CarIcons.fromDrawable(carContext, R.drawable.ic_call_blocked)
        else -> null
    }

    /** Strings follow the app's chosen language, including English, while the contact data stays Hebrew. */
    /**
     * The car app's strings follow the language chosen in the app, not the phone's locale.
     * The host hands us its own context, so the choice has to be applied here.
     */
    private val appLanguage: String
        get() = (carContext.applicationContext as? com.harelco.kesher.KesherApp)
            ?.prefs?.language?.value
            ?: com.harelco.kesher.data.PrefsStore.LANGUAGE_HEBREW

    private val stringsContext: Context by lazy {
        runCatching { carContext.withLanguage(appLanguage) }.getOrDefault(carContext)
    }

    protected fun str(resId: Int): String = stringsContext.getString(resId)

    /** Plurals come from the same language context, for the same reason. */
    protected fun plurals(resId: Int, count: Int): String =
        stringsContext.resources.getQuantityString(resId, count, count)

    /** Dates and times in the app's language, not the phone's default locale. */
    protected fun appLocale(): java.util.Locale =
        com.harelco.kesher.ui.components.Format.localeFor(appLanguage)

    /**
     * Every screen that was pushed onto the stack gets an explicit back action. The host is
     * supposed to draw one by itself, but it only does that when the template carries no header
     * action of its own, and several of these screens are plain templates where the arrow never
     * appeared. Drawing it ourselves means the way back is never the host's decision.
     */
    protected fun backAction(): Action = Action.Builder(Action.BACK).build()

    /**
     * BACK only when there is something to go back to. The root screen has an empty stack, and
     * a BACK action there is at best ignored and at worst rejected by the host.
     */
    protected fun backActionIfPushed(): Action? =
        if (runCatching { screenManager.stackSize }.getOrDefault(0) > 1) backAction() else null

    protected fun headerWithBack(title: String): Header = Header.Builder()
        .setTitle(title)
        .setStartHeaderAction(backAction())
        .build()

    /**
     * How many items this host will actually show in a grid or a list.
     *
     * The old code capped the favorites grid at six because six is what one host showed, which
     * silently hid every other favorite. The limit belongs to the host and it can be asked for:
     * ConstraintManager arrived in car API level 7, so below that there is no answer and nothing
     * is capped.
     */
    protected fun contentLimit(type: Int): Int {
        val api = runCatching { carContext.carAppApiLevel }.getOrDefault(1)
        if (api < 7) return Int.MAX_VALUE
        return runCatching {
            carContext.getCarService(androidx.car.app.constraints.ConstraintManager::class.java)
                .getContentLimit(type)
        }.getOrDefault(Int.MAX_VALUE).takeIf { it > 0 } ?: Int.MAX_VALUE
    }

    protected fun gridLimit(): Int = contentLimit(androidx.car.app.constraints.ConstraintManager.CONTENT_LIMIT_TYPE_GRID)

    protected fun listLimit(): Int = contentLimit(androidx.car.app.constraints.ConstraintManager.CONTENT_LIMIT_TYPE_LIST)

    protected fun ensureLoaded() {
        if (!CarData.loaded) CarData.load(carContext) { invalidate() }
    }

    protected fun call(number: String) {
        if (number.isBlank()) return
        // Without CALL_PHONE the phone app falls back to ACTION_DIAL, which opens a dialer on
        // the phone's screen - invisible to a driver. Say so on the car instead.
        // placeFromCar goes through telecom, because an activity intent from a car app service is
        // blocked on Android 10+ and fails with nothing on screen.
        if (!Calls.placeFromCar(carContext, number)) {
            screenManager.push(
                CarNoticeScreen(
                    carContext,
                    str(R.string.car_cannot_call_title),
                    str(R.string.car_cannot_call_body),
                )
            )
        }
    }

    protected fun iconFor(context: Context, contact: Contact?): CarIcon? {
        if (contact == null) return null
        return CarIcons.circularAvatar(context, contact.name, contact.initials, contact.photoUri)
    }

    /**
     * What a contact row says under the name: his labels, the number type, and the number -
     * the same information Google's car dialer puts there, in our order.
     */
    protected fun contactSubtitle(contact: Contact): String {
        val labels = CarData.labels[contact.id].orEmpty()
        val number = contact.numbers.firstOrNull()
        return buildList {
            if (labels.isNotEmpty()) add(labels.joinToString(", "))
            if (number != null) add(number.label)
            if (number != null) add(ltrIsolated(number.number))
        }.joinToString(" · ")
    }

    /**
     * A contact with one number is called on tap. With several, the tap opens a picker first:
     * dialing the wrong one of two numbers is worse than one extra tap in a car.
     */
    protected fun callOrPick(contact: Contact) {
        val numbers = contact.numbers
        if (numbers.size <= 1) {
            call(numbers.firstOrNull()?.number.orEmpty())
        } else {
            screenManager.push(CarContactNumbersScreen(carContext, contact.id))
        }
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
                    .addText(
                        plurals(R.plurals.car_favorite_count, CarData.favorites.size)
                    )
                    .setBrowsable(true)
                    .setOnClickListener { screenManager.push(CarFavoritesScreen(carContext)) }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle(str(R.string.car_recents))
                    .addText(
                        plurals(R.plurals.car_recent_count, CarData.recents.size)
                    )
                    .setBrowsable(true)
                    .setOnClickListener { screenManager.push(CarRecentsScreen(carContext)) }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle(str(R.string.car_contacts))
                    .addText(
                        plurals(R.plurals.car_contact_count, CarData.contacts.size)
                    )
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

        // No custom-titled action in the header: some hosts allow none at all, and the filter
        // is reachable as the first tile instead.
        val header = Header.Builder()
            .setTitle(
                CarData.selectedLabel?.let { str(R.string.car_favorites) + " · " + it } ?: str(R.string.car_favorites)
            )
            .setStartHeaderAction(backAction())
            .build()

        val visible = CarData.visibleFavorites().filter { it.numbers.isNotEmpty() }
        val gridItems = ItemList.Builder()
            .setNoItemsMessage(
                if (CarData.favorites.isEmpty()) str(R.string.car_no_favorites)
                else str(R.string.car_no_favorites_label)
            )

        val limit = gridLimit()

        // Label chips, the way the phone has them: tiles across the top of the same grid, "All"
        // first, the active one marked. They only appear when they fit without pushing a favorite
        // off the screen - a chip row that hides people would be worse than no chip row, and the
        // filter screen stays one press away on the action strip either way.
        val labels = CarData.labelOrder
        val showChips = labels.isNotEmpty() && visible.size + labels.size + 1 <= limit
        if (showChips) {
            gridItems.addItem(
                GridItem.Builder()
                    .setTitle(if (CarData.selectedLabel == null) "✓ " + str(R.string.labels_all) else str(R.string.labels_all))
                    .setImage(CarIcons.letterTile("★"), GridItem.IMAGE_TYPE_ICON)
                    .setOnClickListener { CarData.selectedLabel = null; invalidate() }
                    .build()
            )
            for (label in labels) {
                gridItems.addItem(
                    GridItem.Builder()
                        .setTitle(if (CarData.selectedLabel == label) "✓ $label" else label)
                        .setImage(CarIcons.letterTile(label.take(1)), GridItem.IMAGE_TYPE_ICON)
                        .setOnClickListener { CarData.selectedLabel = label; invalidate() }
                        .build()
                )
            }
        }

        // Every favorite has to be reachable even when the host shows few tiles at once: the grid
        // fills up to the host's limit and the last tile opens the paged list of the rest.
        val shown = if (visible.size > limit) visible.take((limit - 1).coerceAtLeast(1)) else visible
        for (contact in shown) {
            if (contact.numbers.isEmpty()) continue
            val builder = GridItem.Builder()
                .setTitle(contact.name)
                .setOnClickListener { callOrPick(contact) }
            iconFor(carContext, contact)?.let { builder.setImage(it, GridItem.IMAGE_TYPE_LARGE) }
            gridItems.addItem(builder.build())
        }
        if (visible.size > shown.size) {
            gridItems.addItem(
                GridItem.Builder()
                    .setTitle(str(R.string.car_all_favorites))
                    .setImage(CarIcons.fromDrawable(carContext, R.drawable.ic_people), GridItem.IMAGE_TYPE_LARGE)
                    .setOnClickListener { screenManager.push(CarAllFavoritesScreen(carContext)) }
                    .build()
            )
        }

        return GridTemplate.Builder()
            .setHeader(header)
            .setSingleList(gridItems.build())
            // Medium, not large: the host decides the column count from the item size, and large
            // gave three across on his head unit where the native dialer shows five. Medium is the
            // closest the library gets to that density.
            .setItemSize(GridTemplate.ITEM_SIZE_MEDIUM)
            .setItemImageShape(GridTemplate.ITEM_IMAGE_SHAPE_CIRCLE)
            .setActionStrip(
                androidx.car.app.model.ActionStrip.Builder()
                    .addAction(
                        Action.Builder()
                            .setIcon(CarIcons.fromDrawable(carContext, R.drawable.ic_tune))
                            .setOnClickListener { screenManager.push(CarFilterScreen(carContext)) }
                            .build()
                    )
                    .build()
            )
            .build()
    }
}

/**
 * Every favorite as a list row, in pages the size the host allows, so the list never silently
 * stops at the host's limit. The last row of the last page is the head unit's own numbers - the
 * car API level and the two content limits - which is the only way to see what a given host
 * actually permits without a debugger.
 */
class CarAllFavoritesScreen(
    carContext: CarContext,
    private val offset: Int = 0,
) : KesherCarScreen(carContext) {

    override fun buildTemplate(): Template {
        ensureLoaded()
        val all = CarData.visibleFavorites().filter { it.numbers.isNotEmpty() }
        val pageSize = (listLimit() - 1).coerceAtLeast(1)
        val page = all.drop(offset).take(pageSize)
        val list = ItemList.Builder().setNoItemsMessage(str(R.string.car_no_favorites))
        for (contact in page) {
            if (contact.numbers.isEmpty()) continue
            val row = Row.Builder()
                .setTitle(contact.name)
                .addText(contactSubtitle(contact))
                .setOnClickListener { callOrPick(contact) }
            iconFor(carContext, contact)?.let { row.setImage(it) }
            list.addItem(row.build())
        }
        val next = offset + page.size
        if (next < all.size) {
            list.addItem(
                Row.Builder()
                    .setTitle(str(R.string.car_more_favorites))
                    .setBrowsable(true)
                    .setOnClickListener { screenManager.push(CarAllFavoritesScreen(carContext, next)) }
                    .build()
            )
        }
        return ListTemplate.Builder()
            .setHeader(headerWithBack(str(R.string.car_all_favorites)))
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
        for (entry in CarData.recents.take(listLimit())) {
            val name = CarData.contactNameFor(entry)
            val contact = entry.contactId?.let { id -> CarData.byId[id] }
            val row = Row.Builder()
                .setTitle(name)
                .addText(
                    str(Format.callTypeLabelRes(entry.type)) + " · " +
                        Format.time(entry.date, appLocale())
                )
                .setOnClickListener { call(entry.number) }
            // The photo stays the row's image, in a circle; the call type goes to the end slot
            // where the host supports it, and the subtitle already spells it out either way.
            (iconFor(carContext, contact) ?: callTypeIcon(entry.type))?.let { row.setImage(it) }
            if (runCatching { carContext.carAppApiLevel }.getOrDefault(1) >= 8) {
                callTypeIcon(entry.type)?.let { icon -> runCatching { row.setEndImage(icon) } }
            }
            list.addItem(row.build())
        }
        return ListTemplate.Builder()
            .setHeader(headerWithBack(str(R.string.car_recents)))
            .setSingleList(list.build())
            .build()
    }
}

/** Letter index, built only from letters that actually have contacts, Hebrew included. */
class CarLettersScreen(carContext: CarContext) : KesherCarScreen(carContext) {

    override fun buildTemplate(): Template {
        ensureLoaded()
        if (!CarData.loaded) return loadingTemplate(str(R.string.car_contacts))

        val letters = CarData.letters + listOfNotNull("#".takeIf { CarData.otherCount > 0 })

        val list = ItemList.Builder().setNoItemsMessage(str(R.string.car_no_contacts))
        for (letter in letters) {
            val count = if (letter == "#") CarData.otherCount else CarData.countFor(letter)
            list.addItem(
                Row.Builder()
                    .setTitle(letter)
                    .addText(plurals(R.plurals.car_contact_count, count))
                    .setBrowsable(true)
                    .setOnClickListener { screenManager.push(CarLetterContactsScreen(carContext, letter)) }
                    .build()
            )
        }
        return ListTemplate.Builder()
            .setHeader(headerWithBack(str(R.string.car_contacts)))
            .setSingleList(list.build())
            .build()
    }
}

/**
 * The letters as a keyboard of keys, Hebrew first, then Latin, then # for everything that
 * starts with a digit or a symbol. Only letters that have contacts appear. Android Auto's own
 * jump-to-letter widget is Latin-only and cannot be relabelled, so this replaces it.
 */
class CarLetterGridScreen(carContext: CarContext) : KesherCarScreen(carContext) {

    override fun buildTemplate(): Template {
        ensureLoaded()
        if (!CarData.loaded) return loadingTemplate(str(R.string.car_letter_grid))

        val names = CarData.contacts.map { it.name }
        val letters = TextUtils.lettersWithMatches(names, TextUtils.hebrewLetters) +
            TextUtils.lettersWithMatches(names, TextUtils.latinLetters) +
            listOfNotNull("#".takeIf { names.any { name -> TextUtils.fold(name).firstOrNull()?.isLetter() != true } })

        val items = ItemList.Builder().setNoItemsMessage(str(R.string.car_no_contacts))
        for (letter in letters) {
            val count = CarData.contacts.count { TextUtils.startsWithLetter(it.name, letter) }
            items.addItem(
                GridItem.Builder()
                    .setTitle(letter)
                    .setImage(CarIcons.letterTile(letter), GridItem.IMAGE_TYPE_ICON)
                    .setText(plurals(R.plurals.car_contact_count, count))
                    .setOnClickListener { screenManager.push(CarLetterContactsScreen(carContext, letter)) }
                    .build()
            )
        }
        return GridTemplate.Builder()
            .setHeader(headerWithBack(str(R.string.car_letter_grid)))
            .setSingleList(items.build())
            .setItemSize(GridTemplate.ITEM_SIZE_MEDIUM)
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
            if (contact.numbers.isEmpty()) continue
            val row = Row.Builder()
                .setTitle(contact.name)
                .addText(contactSubtitle(contact))
                .setOnClickListener { callOrPick(contact) }
            iconFor(carContext, contact)?.let { row.setImage(it) }
            list.addItem(row.build())
        }
        return ListTemplate.Builder()
            .setHeader(headerWithBack(letter))
            .setSingleList(list.build())
            .build()
    }
}

/**
 * The numbers of one contact, one row each, so a tap in the list never guesses between two
 * numbers. This is the car version of Google's contact detail view, trimmed to what a driver
 * needs: the numbers, labelled, one tap each.
 */
class CarContactNumbersScreen(
    carContext: CarContext,
    private val contactId: Long,
) : KesherCarScreen(carContext) {

    override fun buildTemplate(): Template {
        ensureLoaded()
        val contact = CarData.contacts.firstOrNull { it.id == contactId }
            ?: return loadingTemplate(str(R.string.car_contacts))

        val list = ItemList.Builder()
        for (number in contact.numbers) {
            val row = Row.Builder()
                .setTitle(ltrIsolated(number.number))
                .addText(number.label)
                .setOnClickListener { call(number.number) }
            iconFor(carContext, contact)?.let { row.setImage(it) }
            list.addItem(row.build())
        }
        return ListTemplate.Builder()
            .setHeader(headerWithBack(contact.name))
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
        // The head unit's own numbers live here, not at the end of the favorites list: that list
        // is only reachable when the grid cannot hold every favorite, which on a generous host it
        // always can - and then the numbers would be unreachable exactly when they are wanted.
        val api = runCatching { carContext.carAppApiLevel }.getOrDefault(1)
        list.addItem(
            Row.Builder()
                .setTitle("Car API $api · grid ${gridLimit().takeIf { it != Int.MAX_VALUE } ?: "no limit"} · list ${listLimit().takeIf { it != Int.MAX_VALUE } ?: "no limit"}")
                .addText(str(R.string.car_diagnostics_body))
                .build()
        )
        return ListTemplate.Builder()
            .setHeader(headerWithBack(str(R.string.car_filter_title)))
            .setSingleList(list.build())
            .build()
    }
}


/**
 * Finding a person, the way the native car apps do it: the host draws the search field and its
 * own keyboard, we answer with a list. That replaces the Hebrew letter grid, which made the
 * driver read a keyboard and press twice before seeing a name.
 */
class CarSearchScreen(carContext: CarContext) : KesherCarScreen(carContext) {

    private var query: String = ""

    private val callback = object : androidx.car.app.model.SearchTemplate.SearchCallback {
        override fun onSearchTextChanged(text: String) {
            query = text
            invalidate()
        }

        override fun onSearchSubmitted(text: String) {
            query = text
            invalidate()
        }
    }

    override fun buildTemplate(): Template {
        ensureLoaded()
        val list = ItemList.Builder().setNoItemsMessage(str(R.string.car_search_empty))
        for (contact in matches()) {
            if (contact.numbers.isEmpty()) continue
            val row = Row.Builder()
                .setTitle(contact.name)
                .addText(contactSubtitle(contact))
                .setOnClickListener { callOrPick(contact) }
            iconFor(carContext, contact)?.let { row.setImage(it) }
            list.addItem(row.build())
        }
        return androidx.car.app.model.SearchTemplate.Builder(callback)
            .setHeaderAction(backAction())
            .setSearchHint(str(R.string.car_search_hint))
            .setShowKeyboardByDefault(query.isEmpty())
            .setInitialSearchText(query)
            .setItemList(list.build())
            .build()
    }

    private fun matches(): List<Contact> = CarData.search(query)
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
            .setOnClickListener {
                // The number is cleared once the call is placed: a dial pad that opens with the
                // last number still in it invites a redial from a stray press.
                call(typed)
                typed = ""
                invalidate()
            }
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
            .setHeader(headerWithBack(str(R.string.car_dialpad)))
            .setPhoneNumber(typed)
            .setKeySecondaryTexts(secondary)
            .build()
    }
}

/** A plain message with a way back: used when something cannot be done from the car. */
class CarNoticeScreen(
    carContext: CarContext,
    private val title: String,
    private val body: String,
) : KesherCarScreen(carContext) {

    override fun buildTemplate(): Template = ListTemplate.Builder()
        .setHeader(headerWithBack(title))
        .setSingleList(
            ItemList.Builder()
                .addItem(Row.Builder().setTitle(CarText.create(body)).build())
                .build()
        )
        .build()
}
