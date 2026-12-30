package com.harelco.kesher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.harelco.kesher.util.Calls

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
    val callLog by viewModel.callLog.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val labels by viewModel.labels.collectAsStateWithLifecycle()
    val labelOrder by viewModel.labelOrder.collectAsStateWithLifecycle()
    val directCall by viewModel.directCall.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(TAB_FAVORITES) }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedLabel by rememberSaveable { mutableStateOf<String?>(null) }
    var detailId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showLabelSheet by rememberSaveable { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    val placeCall: (String) -> Unit = { number -> Calls.place(context, number, directCall) }
    val detail = detailId?.let { id -> contacts.firstOrNull { it.id == id } }

    BackHandler(enabled = detail != null) { detailId = null }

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
        )
        if (showLabelSheet) {
            ManageLabelsSheet(
                labelOrder = labelOrder,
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
                title = { Text("קשר") },
                actions = {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "עוד")
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("תוויות וסינון") },
                            onClick = {
                                showMenu = false
                                showLabelSheet = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(if (directCall) "לחיצה מחייגת מיד: פעיל" else "לחיצה פותחת את החייגן") },
                            onClick = {
                                viewModel.setDirectCall(!directCall)
                                showMenu = false
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("חייגן המכשיר") },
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
            NavigationBar {
                NavigationBarItem(
                    selected = tab == TAB_FAVORITES,
                    onClick = { tab = TAB_FAVORITES },
                    icon = { Icon(Icons.Filled.Star, contentDescription = null) },
                    label = { Text("מועדפים") },
                )
                NavigationBarItem(
                    selected = tab == TAB_RECENTS,
                    onClick = { tab = TAB_RECENTS },
                    icon = { Icon(Icons.Filled.History, contentDescription = null) },
                    label = { Text("שיחות") },
                )
                NavigationBarItem(
                    selected = tab == TAB_CONTACTS,
                    onClick = { tab = TAB_CONTACTS },
                    icon = { Icon(Icons.Filled.People, contentDescription = null) },
                    label = { Text("אנשי קשר") },
                )
                NavigationBarItem(
                    selected = tab == TAB_KEYPAD,
                    onClick = { tab = TAB_KEYPAD },
                    icon = { Icon(Icons.Filled.Dialpad, contentDescription = null) },
                    label = { Text("חיוג") },
                )
            }
        },
        floatingActionButton = {
            if (tab == TAB_CONTACTS && query.isBlank()) {
                FloatingActionButton(onClick = { Calls.addContact(context) }) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = "הוספת איש קשר")
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SearchField(
                query = query,
                onQueryChange = { query = it },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
            Box(modifier = Modifier.fillMaxSize()) {
                if (query.isNotBlank()) {
                    SearchResults(
                        query = query,
                        contacts = contacts,
                        onOpenContact = { contact ->
                            query = ""
                            detailId = contact.id
                        },
                        onCallNumber = placeCall,
                        onAddContact = { number -> Calls.addContact(context, number) },
                    )
                } else {
                    when (tab) {
                        TAB_FAVORITES -> FavoritesScreen(
                            favorites = favorites,
                            labelOrder = labelOrder,
                            labels = labels,
                            selectedLabel = selectedLabel,
                            onSelectLabel = { selectedLabel = it },
                            onManageLabels = { showLabelSheet = true },
                            onCall = { contact -> contact.primaryNumber?.let(placeCall) },
                            onOpenContact = { contact -> detailId = contact.id },
                            onMove = viewModel::moveFavorite,
                        )
                        TAB_RECENTS -> RecentsScreen(
                            calls = callLog,
                            contactById = { id -> id?.let { cid -> contacts.firstOrNull { it.id == cid } } },
                            onOpenContact = { contact -> detailId = contact.id },
                            onCallNumber = placeCall,
                            onOpenNumber = { number -> Calls.addContact(context, number) },
                        )
                        TAB_CONTACTS -> ContactsScreen(
                            contacts = contacts,
                            onOpenContact = { contact -> detailId = contact.id },
                            onCall = { contact -> contact.primaryNumber?.let(placeCall) },
                        )
                        else -> KeypadScreen(
                            contacts = contacts,
                            onCall = placeCall,
                            onOpenContact = { contact -> detailId = contact.id },
                        )
                    }
                }
            }
        }
    }

    if (showLabelSheet) {
        ManageLabelsSheet(
            labelOrder = labelOrder,
            onMove = viewModel::moveLabel,
            onRename = viewModel::renameLabel,
            onDelete = viewModel::deleteLabel,
            onAdd = viewModel::addLabel,
            onDismiss = { showLabelSheet = false },
        )
    }
}
