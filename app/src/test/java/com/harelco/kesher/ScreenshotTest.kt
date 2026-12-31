package com.harelco.kesher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import com.harelco.kesher.ui.components.LabelIcons
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.LayoutDirection
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.harelco.kesher.data.CallEntry
import com.harelco.kesher.data.Birthday
import com.harelco.kesher.data.Contact
import com.harelco.kesher.data.PhoneNumber
import com.harelco.kesher.ui.screens.ContactDetailScreen
import com.harelco.kesher.ui.screens.ContactsScreen
import com.harelco.kesher.ui.screens.FavoritesScreen
import com.harelco.kesher.ui.screens.KeypadScreen
import com.harelco.kesher.ui.screens.RecentsScreen
import com.harelco.kesher.ui.screens.BlocklistScreen
import com.harelco.kesher.ui.screens.SettingsScreen
import com.harelco.kesher.ui.theme.KesherTheme
import com.harelco.kesher.util.withLanguage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * Renders the phone screens on the JVM so the layout can be checked without a device.
 * Screenshots land in app/build/reports/paparazzi/images.
 */
class ScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = true),
        showSystemUi = true,
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    private val now = System.currentTimeMillis()

    private fun contact(
        id: Long,
        name: String,
        number: String,
        label: String = "נייד",
        birthday: Birthday? = null,
        note: String? = null,
    ) = Contact(
        id = id,
        lookupKey = "key-$id",
        name = name,
        photoUri = null,
        starred = id < 4,
        numbers = listOf(PhoneNumber(number = number, normalized = number, label = label)),
        birthday = birthday,
        note = note,
    )

    private val contacts = listOf(
        contact(1, "דנה כהן", "052-1234567"),
        contact(2, "אמא", "054-9876543", "בית"),
        contact(3, "יוסי לוי", "050-5551234", "עבודה"),
        contact(4, "Maya Ben David", "058-4443322"),
        contact(5, "אבי מזרחי", "053-7778899"),
        contact(6, "רונית שפירא", "052-3334455"),
        contact(7, "Omer Katz", "054-2223344"),
        contact(8, "שירה אבידן", "050-9998877"),
        // The two shapes his real address book has that the fixtures were missing:
        // a service number that starts with a star, and a name holding only a direction mark.
        contact(9, "*25 הבידור", "*25"),
        contact(10, "\u200F", "052-0000000"),
    )

    private val labels = mapOf(
        1L to setOf("עבודה"),
        2L to setOf("אישי"),
        3L to setOf("עבודה"),
        5L to setOf("חברים"),
    )

    private val calls = listOf(
        CallEntry(1, "052-1234567", "0521234567", "דנה כהן", android.provider.CallLog.Calls.OUTGOING_TYPE, now - 1000 * 60 * 12, 143, 1),
        CallEntry(2, "054-9876543", "0549876543", "אמא", android.provider.CallLog.Calls.INCOMING_TYPE, now - 1000 * 60 * 90, 620, 2),
        CallEntry(3, "050-5551234", "0505551234", "יוסי לוי", android.provider.CallLog.Calls.MISSED_TYPE, now - 1000 * 60 * 200, 0, 3),
        CallEntry(4, "058-4443322", "0584443322", "Maya Ben David", android.provider.CallLog.Calls.OUTGOING_TYPE, now - 1000 * 60 * 60 * 26, 60, 4),
        CallEntry(5, "053-7778899", "0537778899", "אבי מזרחי", android.provider.CallLog.Calls.INCOMING_TYPE, now - 1000 * 60 * 60 * 30, 42, 5),
    )

    /**
     * The Hebrew frame carries a Hebrew configuration as well as RTL, the way MainActivity
     * does on the device, so dates and day names in the screenshot match what he sees.
     */
    @Composable
    private fun Hebrew(dark: Boolean = false, content: @Composable () -> Unit) {
        val localized = paparazzi.context.withLanguage("he")
        CompositionLocalProvider(
            LocalContext provides localized,
            LocalResources provides localized.resources,
            LocalConfiguration provides localized.resources.configuration,
            LocalLayoutDirection provides LayoutDirection.Rtl,
        ) {
            KesherTheme(dynamicColor = false, darkTheme = dark) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    content()
                }
            }
        }
    }

    @Test
    fun favorites() {
        paparazzi.snapshot(name = "favorites") {
            Hebrew {
                FavoritesScreen(
                    favorites = contacts.take(6),
                    labelOrder = listOf("עבודה", "אישי", "חברים"),
                    labelIcons = mapOf("עבודה" to "work", "אישי" to "home", "חברים" to "group"),
                    labels = labels,
                    selectedLabel = null,
                    onSelectLabel = {},
                    onManageLabels = {},
                    onCall = {},
                    onOpenContact = {},
                    onMove = { _, _ -> },
                )
            }
        }
    }

    @Test
    fun favoritesWithMissedCall() {
        paparazzi.snapshot(name = "favoritesWithMissedCall") {
            Hebrew {
                FavoritesScreen(
                    favorites = contacts.take(4),
                    labelOrder = listOf("עבודה", "אישי", "חברים"),
                    labelIcons = emptyMap(),
                    labels = mapOf(contacts[0].id to setOf("חברים")),
                    selectedLabel = null,
                    onSelectLabel = {},
                    onManageLabels = {},
                    onCall = {},
                    onOpenContact = {},
                    onMove = { _, _ -> },
                    owedCallIds = setOf(contacts[0].id, contacts[2].id),
                )
            }
        }
    }

    @Test
    fun recents() {
        paparazzi.snapshot(name = "recents") {
            Hebrew {
                RecentsScreen(
                    calls = calls,
                    contacts = contacts,
                    onOpenContact = {},
                    onCallNumber = {},
                    onOpenNumber = {},
                )
            }
        }
    }

    @Test
    fun contacts() {
        paparazzi.snapshot(name = "contacts") {
            Hebrew {
                ContactsScreen(contacts = contacts, onOpenContact = {}, onCall = {})
            }
        }
    }

    /**
     * The contacts list with the add-contact button in the spot the Scaffold puts it, which is
     * what he photographed: the button must not sit on top of the letter index.
     */
    /** Every label icon, so a broken vector shows up here instead of in his picker. */
    @Test
    fun labelIcons() {
        paparazzi.snapshot(name = "labelIcons") {
            Hebrew {
                Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                    for (category in LabelIcons.categories) {
                        Text(
                            text = stringResource(category.titleRes),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                        )
                        for (row in category.keys.chunked(8)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (key in row) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            painter = painterResource(LabelIcons.drawableFor(key)!!),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun contactsWithAddButton() {
        paparazzi.snapshot(name = "contactsWithAddButton") {
            Hebrew {
                Box(modifier = Modifier.fillMaxSize()) {
                    ContactsScreen(contacts = contacts, onOpenContact = {}, onCall = {})
                    FloatingActionButton(
                        onClick = {},
                        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                    ) {
                        Icon(painterResource(id = R.drawable.ic_person_add), contentDescription = null)
                    }
                }
            }
        }
    }

    @Test
    fun contactsFastScroll() {
        paparazzi.snapshot(name = "contactsFastScroll") {
            Hebrew {
                ContactsScreen(
                    contacts = contacts,
                    onOpenContact = {},
                    onCall = {},
                    previewDragLetter = "\u05d3",
                )
            }
        }
    }

    @Test
    fun contactsSelecting() {
        paparazzi.snapshot(name = "contactsSelecting") {
            Hebrew {
                ContactsScreen(
                    contacts = contacts,
                    onOpenContact = {},
                    onCall = {},
                    selectedIds = setOf(1L, 3L),
                    onToggleSelect = {},
                    onStartSelect = {},
                )
            }
        }
    }

    @Test
    fun contactDetailManyLabels() {
        paparazzi.snapshot(name = "contactDetailManyLabels") {
            Hebrew {
                ContactDetailScreen(
                    contact = contacts[0],
                    labels = setOf("עבודה", "אישי"),
                    labelOrder = listOf("עבודה", "אישי", "חברים", "משפחה", "חיילים", "שכנים", "לימודים"),
                    calls = calls.take(2),
                    isFavorite = true,
                    onBack = {},
                    onCall = {},
                    onToggleFavorite = {},
                    onToggleLabel = {},
                    onEditContact = {},
                    onManageLabels = {},
                    onShareContact = {},
                    onSms = {},
                    onWhatsAppChat = {},
                    onWhatsAppCall = { },
                    onDeleteContact = {},
                    onDeleteFailed = {},
                )
            }
        }
    }

    @Test
    fun favoritesFourColumns() {
        val longNames = listOf(
            contact(1, "אברהם מזרחי כהן לוי", "050-1111111"),
            contact(2, "Maya Ben David Hacohen", "052-2222222"),
            contact(3, "דנה כהן", "053-3333333"),
            contact(4, "יוסי לוי", "054-4444444"),
            contact(5, "רונית שפירא", "055-5555555"),
        )
        paparazzi.snapshot(name = "favoritesFourColumns") {
            Hebrew {
                FavoritesScreen(
                    favorites = longNames,
                    labelOrder = listOf("עבודה", "אישי"),
                    labelIcons = emptyMap(),
                    labels = emptyMap(),
                    selectedLabel = null,
                    onSelectLabel = {},
                    onManageLabels = {},
                    onCall = {},
                    onOpenContact = {},
                    onMove = { _, _ -> },
                    columns = 4,
                )
            }
        }
    }

    @Test
    fun favoritesFourColumnsEnglish() {
        val longNames = listOf(
            contact(1, "Avraham Mizrahi Cohen Levi", "050-1111111"),
            contact(2, "Maya Ben David Hacohen", "052-2222222"),
            contact(3, "Dana Cohen", "053-3333333"),
            contact(4, "Yossi Levi", "054-4444444"),
        )
        paparazzi.snapshot(name = "favoritesFourColumnsEnglish") {
            EnglishFrame {
                FavoritesScreen(
                    favorites = longNames,
                    labelOrder = listOf("Work", "Personal"),
                    labelIcons = emptyMap(),
                    labels = emptyMap(),
                    selectedLabel = null,
                    onSelectLabel = {},
                    onManageLabels = {},
                    onCall = {},
                    onOpenContact = {},
                    onMove = { _, _ -> },
                    columns = 4,
                )
            }
        }
    }

    @Test
    fun keypad() {
        paparazzi.snapshot(name = "keypad") {
            Hebrew {
                KeypadScreen(contacts = contacts, onCall = {}, onOpenContact = {})
            }
        }
    }

    @Test
    fun keypadWithSpeedDial() {
        paparazzi.snapshot(name = "keypadSpeedDial") {
            Hebrew {
                KeypadScreen(
                    contacts = contacts,
                    onCall = {},
                    onOpenContact = {},
                    speedDial = mapOf(2 to contacts[0].id, 5 to contacts[1].id),
                    speedDialNames = mapOf(2 to contacts[0].name, 5 to contacts[1].name),
                )
            }
        }
    }

    @Composable
    private fun EnglishFrame(dark: Boolean = false, content: @Composable () -> Unit) {
        val base = paparazzi.context
        val localized = base.withLanguage("en")
        CompositionLocalProvider(
            LocalContext provides localized,
            LocalResources provides localized.resources,
            LocalConfiguration provides localized.resources.configuration,
            LocalLayoutDirection provides LayoutDirection.Ltr,
        ) {
            KesherTheme(dynamicColor = false, darkTheme = dark) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    content()
                }
            }
        }
    }

    @Test
    fun favoritesEnglish() {
        paparazzi.snapshot(name = "favoritesEnglish") {
            EnglishFrame {
                FavoritesScreen(
                    favorites = contacts.take(6),
                    labelOrder = listOf("עבודה", "אישי", "חברים"),
                    labelIcons = mapOf("עבודה" to "work", "אישי" to "home", "חברים" to "group"),
                    labels = labels,
                    selectedLabel = null,
                    onSelectLabel = {},
                    onManageLabels = {},
                    onCall = {},
                    onOpenContact = {},
                    onMove = { _, _ -> },
                )
            }
        }
    }

    @Test
    fun contactDetailEnglish() {
        paparazzi.snapshot(name = "contactDetailEnglish") {
            EnglishFrame {
                ContactDetailScreen(
                    contact = contacts[0],
                    labels = setOf("עבודה"),
                    labelOrder = listOf("עבודה", "אישי", "חברים"),
                    calls = calls.take(3),
                    isFavorite = true,
                    onBack = {},
                    onCall = {},
                    onToggleFavorite = {},
                    onToggleLabel = {},
                    onEditContact = {},
                    onManageLabels = {},
                    onShareContact = {},
                    onSms = {},
                    onWhatsAppChat = {},
                    onWhatsAppCall = { },
                    onDeleteContact = {},
                    onDeleteFailed = {},
                )
            }
        }
    }

    @Test
    fun blocklist() {
        paparazzi.snapshot(name = "blocklist") {
            Hebrew {
                BlocklistScreen(
                    blocked = setOf("0501234567", "039876543", "0526667778"),
                    isScreener = true,
                    onBlock = {},
                    onUnblock = {},
                    onRequestRole = {},
                    onBack = {},
                )
            }
        }
    }

    @Test
    fun blocklistWithoutRole() {
        paparazzi.snapshot(name = "blocklistWithoutRole") {
            Hebrew {
                BlocklistScreen(
                    blocked = setOf("0501234567"),
                    isScreener = false,
                    onBlock = {},
                    onUnblock = {},
                    onRequestRole = {},
                    onBack = {},
                )
            }
        }
    }

    @Test
    fun settings() {
        paparazzi.snapshot(name = "settings") {
            Hebrew {
                SettingsScreen(
                    themeMode = "system",
                    language = "he",
                    directCall = true,
                    onThemeMode = {},
                    onLanguage = {},
                    onDirectCall = {},
                    onManageLabels = {},
                    labelOrder = listOf("עבודה", "אישי", "חברים"),
                    defaultFilterPhone = null,
                    defaultFilterCar = "עבודה",
                    onDefaultFilterPhone = {},
                    onDefaultFilterCar = {},
                    onExport = {},
                    onImport = {},
                    onBack = {},
                )
            }
        }
    }

    @Test
    fun settingsDarkEnglish() {
        paparazzi.snapshot(name = "settingsDarkEnglish") {
            EnglishFrame(dark = true) {
                SettingsScreen(
                    themeMode = "dark",
                    language = "en",
                    directCall = true,
                    onThemeMode = {},
                    onLanguage = {},
                    onDirectCall = {},
                    onManageLabels = {},
                    labelOrder = listOf("עבודה", "אישי", "חברים"),
                    defaultFilterPhone = null,
                    defaultFilterCar = "עבודה",
                    onDefaultFilterPhone = {},
                    onDefaultFilterCar = {},
                    onExport = {},
                    onImport = {},
                    onBack = {},
                )
            }
        }
    }

    @Test
    fun favoritesDark() {
        paparazzi.snapshot(name = "favoritesDark") {
            Hebrew(dark = true) {
                FavoritesScreen(
                    favorites = contacts.take(6),
                    labelOrder = listOf("עבודה", "אישי", "חברים"),
                    labelIcons = mapOf("עבודה" to "work", "אישי" to "home", "חברים" to "group"),
                    labels = labels,
                    selectedLabel = null,
                    onSelectLabel = {},
                    onManageLabels = {},
                    onCall = {},
                    onOpenContact = {},
                    onMove = { _, _ -> },
                )
            }
        }
    }

    @Test
    fun contactDetailDark() {
        paparazzi.snapshot(name = "contactDetailDark") {
            Hebrew(dark = true) {
                ContactDetailScreen(
                    contact = contacts[0],
                    labels = setOf("עבודה"),
                    labelOrder = listOf("עבודה", "אישי", "חברים"),
                    calls = calls.take(3),
                    isFavorite = true,
                    onBack = {},
                    onCall = {},
                    onToggleFavorite = {},
                    onToggleLabel = {},
                    onEditContact = {},
                    onManageLabels = {},
                    onShareContact = {},
                    onSms = {},
                    onWhatsAppChat = {},
                    onWhatsAppCall = { },
                    onDeleteContact = {},
                    onDeleteFailed = {},
                )
            }
        }
    }

    @Test
    fun contactDetailBirthdayAndNote() {
        val person = contact(
            9, "דנה כהן", "052-1234567",
            birthday = Birthday(1, 4, 1990),
            note = "אוהבת שיחות קצרות. לא להתקשר לפני תשע.",
        )
        paparazzi.snapshot(name = "contactDetailBirthdayAndNote") {
            Hebrew {
                ContactDetailScreen(
                    contact = person,
                    labels = setOf("עבודה"),
                    labelOrder = listOf("עבודה", "אישי", "חברים"),
                    calls = calls.take(2),
                    isFavorite = false,
                    onBack = {},
                    onCall = {},
                    onToggleFavorite = {},
                    onToggleLabel = {},
                    onEditContact = {},
                    onManageLabels = {},
                    onShareContact = {},
                    onSms = {},
                    onWhatsAppChat = {},
                    onWhatsAppCall = { },
                    onDeleteContact = {},
                    onDeleteFailed = {},
                )
            }
        }
    }

    @Test
    fun contactDetail() {
        paparazzi.snapshot(name = "contactDetail") {
            Hebrew {
                ContactDetailScreen(
                    contact = contacts[0],
                    labels = setOf("עבודה"),
                    labelOrder = listOf("עבודה", "אישי", "חברים"),
                    calls = calls.take(3),
                    isFavorite = true,
                    onBack = {},
                    onCall = {},
                    onToggleFavorite = {},
                    onToggleLabel = {},
                    onEditContact = {},
                    onManageLabels = {},
                    onShareContact = {},
                    onSms = {},
                    onWhatsAppChat = {},
                    onWhatsAppCall = { },
                    onDeleteContact = {},
                    onDeleteFailed = {},
                )
            }
        }
    }
}
