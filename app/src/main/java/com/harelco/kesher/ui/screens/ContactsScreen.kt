package com.harelco.kesher.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harelco.kesher.data.Contact
import com.harelco.kesher.ui.components.CaptionText
import com.harelco.kesher.ui.components.ContactAvatar
import com.harelco.kesher.ui.components.EmptyState
import com.harelco.kesher.util.TextUtils
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.harelco.kesher.R

private sealed interface ContactRow {
    data class Letter(val letter: String) : ContactRow
    data class Person(val contact: Contact) : ContactRow
}

/**
 * The full address book, grouped by first letter with a Hebrew-aware jump index
 * down the side. Only letters that actually have contacts appear.
 */
@Composable
fun ContactsScreen(
    contacts: List<Contact>,
    onOpenContact: (Contact) -> Unit,
    onCall: (Contact) -> Unit,
) {
    if (contacts.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.empty_contacts_title),
            subtitle = stringResource(R.string.empty_contacts_body),
        )
        return
    }

    val rows = remember(contacts) { buildRows(contacts) }
    val letterIndex = remember(rows) {
        buildMap {
            rows.forEachIndexed { index, row -> if (row is ContactRow.Letter) put(row.letter, index) }
        }
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    Row(modifier = Modifier.fillMaxSize()) {
        LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxHeight()) {
            itemsIndexed(rows) { _, row ->
                when (row) {
                    is ContactRow.Letter -> LetterHeader(row.letter)
                    is ContactRow.Person -> ContactRowView(
                        contact = row.contact,
                        onClick = { onOpenContact(row.contact) },
                        onLongClick = { onCall(row.contact) },
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight()
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            for ((letter, index) in letterIndex) {
                Text(
                    text = letter,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { scope.launch { listState.scrollToItem(index) } }
                        .padding(horizontal = 4.dp),
                )
            }
        }
    }
}

private fun buildRows(contacts: List<Contact>): List<ContactRow> {
    val grouped = contacts.groupBy { letterOf(it.name) }
    val letters = grouped.keys.sortedWith { a, b -> TextUtils.compareNames(a, b) }
    val rows = mutableListOf<ContactRow>()
    for (letter in letters) {
        rows.add(ContactRow.Letter(letter))
        grouped[letter]?.forEach { rows.add(ContactRow.Person(it)) }
    }
    return rows
}

private fun letterOf(name: String): String {
    val folded = TextUtils.fold(name)
    val first = folded.firstOrNull() ?: return "#"
    return if (first.isLetter()) first.uppercase() else "#"
}

@Composable
private fun LetterHeader(letter: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContactRowView(
    contact: Contact,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ContactAvatar(
            name = contact.name,
            initials = contact.initials,
            photoUri = contact.photoUri,
            size = 44.dp,
        )
        Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
            Text(
                text = contact.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            contact.numbers.firstOrNull()?.let { CaptionText("${it.label} · ${it.number}") }
        }
    }
    HorizontalDivider(modifier = Modifier.padding(start = 74.dp))
}
