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
    onAddContact: (String) -> Unit = {},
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
            // Selectable like any text: a number on this screen used to be readable and nothing
            // else, so a number he wanted to paste elsewhere had to be retyped. Selection does not
            // touch the dial pad itself - the keys, the call button and the backspace are unchanged.
            androidx.compose.foundation.text.selection.SelectionContainer(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 56.dp),
            ) {
                Text(
                    text = typed.ifEmpty { stringResource(R.string.keypad_hint) }.let { if (typed.isEmpty()) it else ltrIsolated(it) },
                    fontSize = 30.sp,
                    fontWeight = if (typed.isEmpty()) FontWeight.Normal else FontWeight.Medium,
                    color = if (typed.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            // Adding a contact from here too, at the top of the screen, as he asked.
            FloatingActionButton(
                // The typed number goes with him: the contact form used to open empty.
                onClick = { onAddContact(typed) },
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
            // The same button at the other end, so the row reads symmetrically even with nothing
            // typed. It dims when there is nothing to copy rather than disappearing, which would
            // leave the row lopsided in its normal state.
            val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
            FloatingActionButton(
                onClick = { if (typed.isNotEmpty()) clipboard.setText(androidx.compose.ui.text.AnnotatedString(typed)) },
                modifier = Modifier.align(Alignment.CenterEnd).size(48.dp),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (typed.isEmpty()) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                } else {
                    MaterialTheme.colorScheme.primary
                },
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_copy),
                    contentDescription = stringResource(R.string.keypad_copy),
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
                        DialKeyButton(
                            key = key,
                            onClick = { if (typed.length < 24) typed += key.digit },
                        )
                    }
                }
            }
            // Laid out exactly like a key row - three 68dp slots, SpaceEvenly - with the first
            // slot empty. Centring a fixed-width row instead put the call button under the middle
            // column by luck and the delete button 7dp off the right column, which is what he saw:
            // the delete has to sit on the same centre line as 3, 6, 9 and #.
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The slot the native dialer leaves empty.
                Box(modifier = Modifier.size(68.dp))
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
                // The whole circle is the target, not just the glyph inside it: a backspace that
                // needs a precise tap is a backspace people miss.
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        // Same circle as the dial keys and the call button, so the row is one line
                        // of equal targets instead of a bare glyph sitting beside a filled circle.
                        .background(MaterialTheme.colorScheme.surfaceVariant)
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
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        }
    }
}

@Composable
private fun DialKeyButton(key: DialKey, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(key.digit, fontSize = 24.sp, fontWeight = FontWeight.Medium)
        if (key.latin.isNotEmpty() || key.hebrew.isNotEmpty()) {
            Text(
                text = listOf(key.latin, key.hebrew).filter { it.isNotEmpty() }.joinToString(" "),
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
