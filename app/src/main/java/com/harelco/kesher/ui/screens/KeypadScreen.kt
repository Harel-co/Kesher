package com.harelco.kesher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.harelco.kesher.ui.components.SearchField
import androidx.compose.material3.TextButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harelco.kesher.data.Contact
import com.harelco.kesher.ui.components.CaptionText
import com.harelco.kesher.ui.components.ContactAvatar
import com.harelco.kesher.util.TextUtils
import com.harelco.kesher.util.ltrIsolated
import androidx.compose.ui.res.painterResource
import com.harelco.kesher.R
import androidx.compose.ui.res.stringResource

private data class DialKey(
    val digit: String,
    val latin: String = "",
    val hebrew: String = "",
)

private val KEYS = listOf(
    listOf(DialKey("1", "", ""), DialKey("2", "ABC", "אבג"), DialKey("3", "DEF", "דהו")),
    listOf(DialKey("4", "GHI", "זחט"), DialKey("5", "JKL", "יכלמ"), DialKey("6", "MNO", "נסעפ")),
    listOf(DialKey("7", "PQRS", "צקר ש"), DialKey("8", "TUV", "ת"), DialKey("9", "WXYZ", "")),
    listOf(DialKey("*", "", ""), DialKey("0", "+", ""), DialKey("#", "", "")),
)

/**
 * Dial pad that filters the address book as digits are typed, matching both the
 * number itself and the T9 spelling of a name in Hebrew or English.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeypadScreen(
    contacts: List<Contact>,
    onCall: (String) -> Unit,
    onOpenContact: (Contact) -> Unit,
    onAddContact: () -> Unit = {},
    // Speed dial: digit -> contact id. Long-press an assigned key to call it, an empty one to set it.
    speedDial: Map<Int, Long> = emptyMap(),
    speedDialNames: Map<Int, String> = emptyMap(),
    onSpeedDialCall: (Long) -> Unit = {},
    onSpeedDialAssign: (Int) -> Unit = {},
) {
    var typed by rememberSaveable { mutableStateOf("") }

    val matches = remember(typed, contacts) {
        if (typed.isBlank()) emptyList()
        else contacts.filter { contact ->
            contact.numbers.any { TextUtils.normalizeNumber(it.number).contains(typed) } ||
                TextUtils.t9(contact.name).contains(typed)
        }.take(20)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = typed.ifEmpty { stringResource(R.string.keypad_hint) }.let { if (typed.isEmpty()) it else ltrIsolated(it) },
                fontSize = 30.sp,
                fontWeight = if (typed.isEmpty()) FontWeight.Normal else FontWeight.Medium,
                color = if (typed.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 56.dp),
            )
            // Adding a contact from here too, at the top of the screen, as he asked.
            FloatingActionButton(
                onClick = onAddContact,
                modifier = Modifier.align(Alignment.CenterStart).size(48.dp),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.primary,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_person_add),
                    contentDescription = stringResource(R.string.search_add_contact),
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        if (matches.isNotEmpty()) {
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                items(matches, key = { it.id }) { contact ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenContact(contact) }
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ContactAvatar(
                            name = contact.name,
                            initials = contact.initials,
                            photoUri = contact.photoUri,
                            size = 40.dp,
                        )
                        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(contact.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            contact.numbers.firstOrNull()?.let { CaptionText(ltrIsolated(it.number)) }
                        }
                        Icon(
                            painter = painterResource(id = R.drawable.ic_call),
                            contentDescription = stringResource(R.string.keypad_call),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onCall(contact.numbers.firstOrNull()?.number ?: "") }
                                .padding(8.dp),
                        )
                    }
                }
            }
        } else {
            Spacer(Modifier.weight(1f))
        }

        // A dial pad keeps 1-2-3 left to right even in a Hebrew layout, exactly like
        // Google's dialer: the keys are digits, not text, so they must not mirror.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (row in KEYS) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (key in row) {
                        val digit = key.digit.toIntOrNull()
                        val assignedTo = digit?.let { speedDial[it] }
                        DialKeyButton(
                            key = key,
                            onClick = { if (typed.length < 24) typed += key.digit },
                            speedDialName = digit?.let { speedDialNames[it] },
                            onLongClick = if (digit == null) null else {
                                {
                                    if (assignedTo != null) onSpeedDialCall(assignedTo) else onSpeedDialAssign(digit)
                                }
                            },
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Same circle as the dial keys, so the call button matches the pad.
                Box(modifier = Modifier.size(68.dp))
                Spacer(Modifier.width(20.dp))
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable { if (typed.isNotEmpty()) onCall(typed) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_call),
                        contentDescription = stringResource(R.string.keypad_call),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(Modifier.width(20.dp))
                // The whole circle is the target, not just the glyph inside it: a backspace that
                // needs a precise tap is a backspace people miss.
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .combinedClickable(
                            onClick = { typed = typed.dropLast(1) },
                            onLongClick = { typed = "" },
                            onLongClickLabel = stringResource(R.string.a11y_long_press_clear),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_backspace),
                        contentDescription = stringResource(R.string.keypad_delete),
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DialKeyButton(
    key: DialKey,
    onClick: () -> Unit,
    speedDialName: String? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val longPressLabel = stringResource(
        if (speedDialName == null) R.string.keypad_speed_dial_set else R.string.keypad_speed_dial_call,
    )
    Column(
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .background(
                if (speedDialName != null) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = if (onLongClick != null) longPressLabel else null,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(key.digit, fontSize = 24.sp, fontWeight = FontWeight.Medium)
        if (speedDialName != null) {
            Text(
                text = speedDialName,
                fontSize = 8.sp,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        } else if (key.latin.isNotEmpty() || key.hebrew.isNotEmpty()) {
            Text(
                text = listOf(key.latin, key.hebrew).filter { it.isNotEmpty() }.joinToString(" "),
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/**
 * Choosing who a dial key calls. A plain list with a search field: nine slots do not justify a
 * screen of their own, and the keyboard is already up on this tab.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedDialPickerSheet(
    digit: Int,
    contacts: List<Contact>,
    currentName: String?,
    onPick: (Contact) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val matches = remember(query, contacts) {
        if (query.isBlank()) contacts
        else contacts.filter { c ->
            TextUtils.nameMatches(c.name, query) || c.numbers.any { n -> TextUtils.numberMatches(n.number, query) }
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(
                text = stringResource(R.string.speed_dial_title, digit),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            SearchField(query = query, onQueryChange = { query = it })
            if (currentName != null) {
                TextButton(onClick = onClear, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.speed_dial_clear, currentName))
                }
            }
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                items(matches, key = { it.id }) { contact ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(contact) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ContactAvatar(
                            name = contact.name,
                            initials = contact.initials,
                            photoUri = contact.photoUri,
                            size = 40.dp,
                        )
                        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(contact.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            contact.primaryNumber?.let { CaptionText(ltrIsolated(it)) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
