package com.harelco.kesher.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harelco.kesher.ui.components.SearchField
import com.harelco.kesher.ui.screens.ContactDetailScreen
import com.harelco.kesher.ui.screens.ContactsScreen
import com.harelco.kesher.ui.screens.FavoritesScreen
import com.harelco.kesher.ui.screens.KeypadScreen
import com.harelco.kesher.ui.screens.ManageLabelsSheet
import com.harelco.kesher.ui.screens.RecentsScreen
import com.harelco.kesher.ui.screens.SearchResults
import com.harelco.kesher.ui.screens.BlocklistScreen
import com.harelco.kesher.util.isCallScreener
import com.harelco.kesher.ui.screens.SettingsScreen
import com.harelco.kesher.ui.screens.SpeedDialPickerSheet
import android.content.Intent
import android.widget.Toast
import com.harelco.kesher.KesherApp
import com.harelco.kesher.car.CarLog
import com.harelco.kesher.R
import com.harelco.kesher.data.KesherBackup
import com.harelco.kesher.data.Contact
import com.harelco.kesher.data.PhoneNumber
import com.harelco.kesher.data.PrefsStore
import com.harelco.kesher.data.contactsWithUnreturnedMissedCall
import com.harelco.kesher.util.TextUtils
import com.harelco.kesher.util.Reminders
import com.harelco.kesher.ui.screens.CallbackReminderSheet
import com.harelco.kesher.util.Calls
import com.harelco.kesher.util.ContactActions
import androidx.compose.ui.res.painterResource

private const val TAB_FAVORITES = 0
private const val TAB_RECENTS = 1
private const val TAB_CONTACTS = 2
private const val TAB_KEYPAD = 3

/** Phone UI shell: search on every page, three tabs, and the contact card on top. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KesherRoot(viewModel: KesherViewModel) {
    val context = LocalContext.current
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val callLog by viewModel.callLog.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    // Launcher shortcuts follow the favorites: first few people, rebuilt when the list changes.
    androidx.compose.runtime.LaunchedEffect(favorites) {
        com.harelco.kesher.util.FavoriteShortcuts.refresh(context, favorites)
    }

    // The home-screen widget follows the favorites: redraw it when the list changes.
    LaunchedEffect(favorites) {
        com.harelco.kesher.widget.FavoritesWidgetProvider.refresh(context)
    }
    val labels by viewModel.labels.collectAsStateWithLifecycle()
    val labelOrder by viewModel.labelOrder.collectAsStateWithLifecycle()
    val directCall by viewModel.directCall.collectAsStateWithLifecycle()
    val missedBadges by viewModel.missedBadges.collectAsStateWithLifecycle()
    val favoritesColumns by viewModel.favoritesColumns.collectAsStateWithLifecycle()

    val speedDial by viewModel.speedDial.collectAsStateWithLifecycle()

    val blockedNumbers by viewModel.blockedNumbers.collectAsState()
    // The role dialog needs an activity result owner, which the screen itself does not have.
    var roleRequested by remember { mutableStateOf(0) }
    val roleLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { roleRequested++ }
    val language by viewModel.language.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val labelIcons by viewModel.labelIcons.collectAsStateWithLifecycle()
    val defaultFilterPhone by viewModel.defaultFilterPhone.collectAsStateWithLifecycle()
    val defaultFilterCar by viewModel.defaultFilterCar.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(TAB_FAVORITES) }
    var query by rememberSaveable { mutableStateOf("") }
    // Opens on the filter he set in settings, and stays put while he browses.
    var selectedLabel by rememberSaveable { mutableStateOf<String?>(defaultFilterPhone) }
    var detailId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showLabelSheet by rememberSaveable { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    // Multi-select over contacts, working in the list and in search results alike.
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    // A number he never saved, shown in the same card a contact gets.
    var numberCard by rememberSaveable { mutableStateOf<String?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    // The call row whose reminder sheet is open: id, name, number.
    var reminderTarget by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var reminderVersion by remember { mutableIntStateOf(0) }

    // The dial key whose speed dial is being set, if the picker is open.
    var speedDialDigit by rememberSaveable { mutableStateOf<Int?>(null) }

    var showBlocklist by rememberSaveable { mutableStateOf(false) }

    // Deleting a contact needs WRITE_CONTACTS, which is not part of the startup gate: asking for
    // it up front would be a permission nobody uses. It is requested at the moment of the delete.
    var pendingDelete by remember { mutableStateOf<Contact?>(null) }
    val writeContactsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val target = pendingDelete
        pendingDelete = null
        if (granted && target != null) {
            if (ContactActions.deleteContact(context, target.lookupKey)) {
                detailId = null
                viewModel.refresh()
            } else {
                Toast.makeText(context, context.getString(R.string.contact_delete_failed), Toast.LENGTH_LONG).show()
            }
        } else if (!granted) {
            Toast.makeText(context, context.getString(R.string.contact_delete_failed), Toast.LENGTH_LONG).show()
        }
    }

    // Backup is a file he owns: export writes it wherever he picks, import reads one back.
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            // The toast follows the write, not the tap: a full or read-only destination used to
            // report a backup that never landed.
            val saved = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(viewModel.backupJson().toByteArray())
                } != null
            }.getOrDefault(false)
            Toast.makeText(
                context,
                context.getString(if (saved) R.string.backup_saved else R.string.backup_save_failed),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            val backup = text?.let { KesherBackup.fromJson(it) }
            if (backup == null) {
                Toast.makeText(context, context.getString(R.string.backup_failed), Toast.LENGTH_LONG).show()
            } else {
                viewModel.restoreBackup(backup)
                Toast.makeText(context, context.getString(R.string.backup_restored), Toast.LENGTH_SHORT).show()
            }
        }
    }

    // He wants the contacts tab to open ready to type: focus the search field and raise
    // the keyboard as soon as that tab is selected.
    val searchFocus = remember { FocusRequester() }
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val imeVisible by remember { derivedStateOf { imeInsets.getBottom(density) > 0 } }
    val keyboard = LocalSoftwareKeyboardController.current
    // A query belongs to the tab it was typed on; switching tabs starts clean.
    LaunchedEffect(tab) {
        query = ""
        selectedIds = emptySet()
    }
    LaunchedEffect(tab) {
        if (tab == TAB_CONTACTS) {
            searchFocus.requestFocus()
            keyboard?.show()
        }
    }

    // A favorite whose last call was missed and never returned gets a dot on its tile.
    // The dots are a setting, on by default: off means the favorites grid is exactly as it was.
    val owedCallIds = remember(callLog, missedBadges) {
        if (missedBadges) contactsWithUnreturnedMissedCall(callLog) else emptySet()
    }
    val placeCall: (String) -> Unit = { number -> Calls.place(context, number, directCall) }
    val detail = detailId?.let { id -> contacts.firstOrNull { it.id == id } }

    BackHandler(enabled = detail != null) { detailId = null }
    BackHandler(enabled = showSettings) { showSettings = false }
    BackHandler(enabled = showBlocklist) { showBlocklist = false }

    if (showBlocklist) {
        BlocklistScreen(
            blocked = blockedNumbers,
            isScreener = isCallScreener(context),
            onBlock = viewModel::blockNumber,
            onUnblock = viewModel::unblockNumber,
            onRequestRole = {
                val manager = context.getSystemService(android.app.role.RoleManager::class.java)
                if (manager != null && manager.isRoleAvailable(android.app.role.RoleManager.ROLE_CALL_SCREENING)) {
                    roleLauncher.launch(manager.createRequestRoleIntent(android.app.role.RoleManager.ROLE_CALL_SCREENING))
                }
            },
            onBack = { showBlocklist = false },
        )
        return
    }

    if (showSettings) {
        SettingsScreen(
            themeMode = themeMode,
            language = language,
            directCall = directCall,
            missedBadges = missedBadges,
            favoritesColumns = favoritesColumns,
            onThemeMode = viewModel::setThemeMode,
            onLanguage = viewModel::setLanguage,
            onDirectCall = viewModel::setDirectCall,
            onMissedBadges = viewModel::setMissedBadges,
            onFavoritesColumns = viewModel::setFavoritesColumns,

            blockedCount = blockedNumbers.size,
            onOpenBlocklist = { showBlocklist = true },
            onManageLabels = { showLabelSheet = true },
            labelOrder = labelOrder,
            defaultFilterPhone = defaultFilterPhone,
            defaultFilterCar = defaultFilterCar,
            onDefaultFilterPhone = viewModel::setDefaultFilterPhone,
            onDefaultFilterCar = viewModel::setDefaultFilterCar,
            crashReportAvailable = true,
            onShareCrashReport = {
                val report = KesherApp.problemReport(context)
                if (report.isNotBlank()) {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Kesher crash report")
                        putExtra(Intent.EXTRA_TEXT, report)
                        // The composable's context is the language-wrapped context, not an
                        // Activity, so a chooser without this flag threw and killed the app
                        // exactly when he tried to send the report.
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    val chooser = Intent.createChooser(intent, context.getString(R.string.settings_share_crash))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(chooser) }
                }
            },
            onExport = { exportLauncher.launch("kesher-backup.json") },
            onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
            onBack = { showSettings = false },
        )
        val pickingDigit = speedDialDigit
    if (pickingDigit != null) {
        SpeedDialPickerSheet(
            digit = pickingDigit,
            contacts = contacts,
            currentName = speedDial[pickingDigit]?.let { id -> contacts.firstOrNull { it.id == id }?.name },
            onPick = { contact ->
                viewModel.setSpeedDial(pickingDigit, contact.id)
                speedDialDigit = null
            },
            onClear = {
                viewModel.setSpeedDial(pickingDigit, null)
                speedDialDigit = null
            },
            onDismiss = { speedDialDigit = null },
        )
    }

    if (showLabelSheet) {
            ManageLabelsSheet(
                labelOrder = labelOrder,
                labelIcons = labelIcons,
                onSetIcon = viewModel::setLabelIcon,
                onMove = viewModel::moveLabel,
                onRename = viewModel::renameLabel,
                onDelete = viewModel::deleteLabel,
                onAdd = viewModel::addLabel,
                onDismiss = { showLabelSheet = false },
            )
        }
        return
    }

    val unsaved = numberCard
    if (unsaved != null) {
        val card = Contact(
            id = -1L,
            lookupKey = "",
            name = unsaved,
            photoUri = null,
            starred = false,
            numbers = listOf(PhoneNumber(unsaved, TextUtils.normalizeNumber(unsaved), "")),
        )
        ContactDetailScreen(
            contact = card,
            labels = emptySet(),
            labelOrder = labelOrder,
            calls = callLog.filter { it.number == unsaved || it.normalized == card.numbers.first().normalized },
            isFavorite = false,
            isSavedContact = false,
            onBack = { numberCard = null },
            onCall = placeCall,
            onToggleFavorite = {},
            onToggleLabel = {},
            onEditContact = { Calls.addContact(context, unsaved) },
            onManageLabels = {},
            onShareContact = { ContactActions.shareContact(context, card) },
            onSms = { number -> ContactActions.sms(context, number) },
            onWhatsAppChat = { number -> ContactActions.whatsAppChat(context, number) },
            onWhatsAppCall = { video -> ContactActions.whatsAppCall(context, -1L, unsaved, video) },
            onDeleteContact = {},
            onDeleteFailed = {},
        )
        return
    }

    if (detail != null) {
        ContactDetailScreen(
            contact = detail,
            labels = labels[detail.id].orEmpty(),
            labelOrder = labelOrder,
            calls = viewModel.callsFor(detail),
            isFavorite = detail.id in favorites.map { it.id },
            onBack = { detailId = null },
            onCall = placeCall,
            onToggleFavorite = { viewModel.toggleFavorite(detail.id) },
            onToggleLabel = { label -> viewModel.toggleLabel(detail.id, label) },
            onEditContact = { Calls.viewContact(context, detail.lookupKey) },
            onManageLabels = { showLabelSheet = true },
            onShareContact = { ContactActions.shareContact(context, detail) },
            onSms = { number -> ContactActions.sms(context, number) },
            onWhatsAppChat = { number -> ContactActions.whatsAppChat(context, number) },
            onWhatsAppCall = { video -> ContactActions.whatsAppCall(context, detail.id, detail.primaryNumber.orEmpty(), video) },
            onDeleteFailed = {
                Toast.makeText(context, context.getString(R.string.contact_delete_failed), Toast.LENGTH_LONG).show()
            },
            onDeleteContact = {
                val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                    context, android.Manifest.permission.WRITE_CONTACTS,
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                if (granted) {
                    if (ContactActions.deleteContact(context, detail.lookupKey)) {
                        detailId = null
                        viewModel.refresh()
                    } else {
                        Toast.makeText(context, context.getString(R.string.contact_delete_failed), Toast.LENGTH_LONG).show()
                    }
                } else {
                    pendingDelete = detail
                    writeContactsLauncher.launch(android.Manifest.permission.WRITE_CONTACTS)
                }
            },
        )
        if (showLabelSheet) {
            ManageLabelsSheet(
                labelOrder = labelOrder,
                labelIcons = labelIcons,
                onSetIcon = viewModel::setLabelIcon,
                onMove = viewModel::moveLabel,
                onRename = viewModel::renameLabel,
                onDelete = viewModel::deleteLabel,
                onAdd = viewModel::addLabel,
                onDismiss = { showLabelSheet = false },
            )
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(painterResource(id = R.drawable.ic_more_vert), contentDescription = stringResource(R.string.menu_more))
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.settings_title)) },
                            onClick = {
                                showMenu = false
                                showSettings = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_dialer)) },
                            onClick = {
                                showMenu = false
                                Calls.openDialer(context)
                            },
                        )
                    }
                },
            )
        },
        bottomBar = {
            // While the keyboard is up the navigation bar sits behind it, and Scaffold would keep
            // reserving its height: that empty band between the list and the keyboard. Hidden
            // while typing, back the moment the keyboard closes.
            if (!imeVisible) NavigationBar {
                NavigationBarItem(
                    selected = tab == TAB_FAVORITES,
                    onClick = { tab = TAB_FAVORITES },
                    icon = { Icon(painterResource(id = R.drawable.ic_star), contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_favorites)) },
                )
                NavigationBarItem(
                    selected = tab == TAB_RECENTS,
                    onClick = { tab = TAB_RECENTS },
                    icon = { Icon(painterResource(id = R.drawable.ic_history), contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_recents)) },
                )
                NavigationBarItem(
                    selected = tab == TAB_CONTACTS,
                    onClick = { tab = TAB_CONTACTS },
                    icon = { Icon(painterResource(id = R.drawable.ic_people), contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_contacts)) },
                )
                NavigationBarItem(
                    selected = tab == TAB_KEYPAD,
                    onClick = { tab = TAB_KEYPAD },
                    icon = { Icon(painterResource(id = R.drawable.ic_dialpad), contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_keypad)) },
                )
            }
        },
        floatingActionButton = {
            if (tab == TAB_CONTACTS && query.isBlank()) {
                // The keyboard is open on this tab, so the button floats above it instead of
                // disappearing behind it.
                FloatingActionButton(
                    onClick = { Calls.addContact(context) },
                    modifier = Modifier.imePadding(),
                ) {
                    Icon(painterResource(id = R.drawable.ic_person_add), contentDescription = stringResource(R.string.search_add_contact))
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).imePadding()) {
            // Search lives on Contacts only. Favorites has its label chips, Recents has its own
            // search over the call log, and the keypad filters as he types - a search field on
            // every tab was one control doing four jobs badly.
            if (tab == TAB_CONTACTS) {
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    focusRequester = searchFocus,
                )
            }
            if (selectedIds.isNotEmpty()) {
                SelectionBar(
                    count = selectedIds.size,
                    labels = labelOrder,
                    allFavorite = selectedIds.all { id -> favorites.any { it.id == id } },
                    onToggleFavorite = { viewModel.setFavoriteFor(selectedIds, !selectedIds.all { id -> favorites.any { it.id == id } }) },
                    onToggleLabel = { label, on -> viewModel.setLabelFor(selectedIds, label, on) },
                    onShare = {
                        ContactActions.shareContacts(context, contacts.filter { it.id in selectedIds })
                        selectedIds = emptySet()
                    },
                    onClose = { selectedIds = emptySet() },
                )
            }
            Box(modifier = Modifier.fillMaxSize()) {
                if (loading && contacts.isEmpty()) {
                    // First launch used to flash "no favorites" and "no contacts" before the
                    // address book arrived, which reads as an empty phone.
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.CircularProgressIndicator()
                    }
                } else if (tab == TAB_CONTACTS && query.isNotBlank()) {
                    SearchResults(
                        query = query,
                        contacts = contacts,
                        onOpenContact = { contact ->
                            query = ""
                            detailId = contact.id
                        },
                        onCallNumber = placeCall,
                        onAddContact = { number -> Calls.addContact(context, number) },
                        selectedIds = selectedIds,
                        onToggleSelect = { id -> selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id },
                        onStartSelect = { id -> selectedIds = selectedIds + id },
                    )
                } else {
                    when (tab) {
                        TAB_FAVORITES -> FavoritesScreen(
                            favorites = favorites,
                            labelOrder = labelOrder,
                            labelIcons = labelIcons,
                            labels = labels,
                            selectedLabel = selectedLabel,
                            onSelectLabel = { selectedLabel = it },
                            onManageLabels = { showLabelSheet = true },
                            onCall = { contact -> contact.primaryNumber?.let(placeCall) },
                            onOpenContact = { contact -> detailId = contact.id },
                            onMove = viewModel::moveFavorite,
                            owedCallIds = owedCallIds,
                            columns = favoritesColumns,
                        )
                        TAB_RECENTS -> RecentsScreen(
                            calls = callLog,
                            contacts = contacts,
                            onOpenContact = { contact -> detailId = contact.id },
                            onCallNumber = placeCall,
                            onOpenNumber = { number -> numberCard = number },
                            onSaveNumber = { number -> Calls.addContact(context, number) },
                            onLookupNumber = { number -> ContactActions.lookup(context, number) },
                            onRemind = { id, name, number -> reminderTarget = Triple(id, name, number) },
                        )
                        TAB_CONTACTS -> ContactsScreen(
                            contacts = contacts,
                            onOpenContact = { contact -> detailId = contact.id },
                            onCall = { contact -> contact.primaryNumber?.let(placeCall) },
                            selectedIds = selectedIds,
                            onToggleSelect = { id -> selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id },
                            onStartSelect = { id -> selectedIds = selectedIds + id },
                        )
                        else -> KeypadScreen(
                            contacts = contacts,
                            onCall = placeCall,
                            onOpenContact = { contact -> detailId = contact.id },
                            onAddContact = { Calls.addContact(context) },
                            speedDial = speedDial,
                            speedDialNames = speedDial.mapNotNull { (digit, id) ->
                                contacts.firstOrNull { it.id == id }?.let { digit to it.name }
                            }.toMap(),
                            onSpeedDialCall = { id ->
                                contacts.firstOrNull { it.id == id }?.primaryNumber?.let(placeCall)
                            },
                            onSpeedDialAssign = { digit -> speedDialDigit = digit },
                        )
                    }
                }
            }
        }
    }

    if (showLabelSheet) {
        ManageLabelsSheet(
            labelOrder = labelOrder,
            labelIcons = labelIcons,
            onSetIcon = viewModel::setLabelIcon,
            onMove = viewModel::moveLabel,
            onRename = viewModel::renameLabel,
            onDelete = viewModel::deleteLabel,
            onAdd = viewModel::addLabel,
            onDismiss = { showLabelSheet = false },
        )
    }
}

/**
 * Bulk actions over the contacts he selected: favorite, one label on or off, share, done.
 * It sits right under the search field, so it is reachable with or without a search.
 */
@Composable
private fun SelectionBar(
    count: Int,
    labels: List<String>,
    allFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleLabel: (String, Boolean) -> Unit,
    onShare: () -> Unit,
    onClose: () -> Unit,
) {
    var showLabels by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.selection_count, count),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.weight(1f).padding(start = 8.dp),
        )
        IconButton(onClick = onToggleFavorite) {
            Icon(
                painter = painterResource(id = if (allFavorite) R.drawable.ic_star else R.drawable.ic_star_outline),
                contentDescription = stringResource(
                    if (allFavorite) R.string.selection_unfavorite else R.string.selection_favorite
                ),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Box {
            IconButton(onClick = { showLabels = true }) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_label),
                    contentDescription = stringResource(R.string.selection_label),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            DropdownMenu(expanded = showLabels, onDismissRequest = { showLabels = false }) {
                for (label in labels) {
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            showLabels = false
                            onToggleLabel(label, true)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.selection_label_remove, label)) },
                        onClick = {
                            showLabels = false
                            onToggleLabel(label, false)
                        },
                    )
                }
            }
        }
        IconButton(onClick = onShare) {
            Icon(
                painter = painterResource(id = R.drawable.ic_share),
                contentDescription = stringResource(R.string.selection_share),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        IconButton(onClick = onClose) {
            Icon(
                painter = painterResource(id = R.drawable.ic_close),
                contentDescription = stringResource(R.string.selection_close),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}
