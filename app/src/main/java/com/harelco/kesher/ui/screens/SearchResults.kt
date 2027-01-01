package com.harelco.kesher.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.harelco.kesher.data.Contact
import com.harelco.kesher.ui.components.CaptionText
import com.harelco.kesher.ui.components.ContactAvatar
import com.harelco.kesher.ui.components.EmptyState
import com.harelco.kesher.util.TextUtils
import com.harelco.kesher.util.ltrIsolated
import androidx.compose.ui.res.painterResource
import com.harelco.kesher.R
import androidx.compose.ui.res.stringResource

/**
 * One search over names and numbers, in Hebrew and English. When the query is a
 * number it also offers to dial it directly, the way the Google dialer does.
 */
@Composable
fun SearchResults(
    query: String,
    contacts: List<Contact>,
    onOpenContact: (Contact) -> Unit,
    onCallNumber: (String) -> Unit,
    onAddContact: (String) -> Unit,
    selectedIds: Set<Long> = emptySet(),
    onToggleSelect: (Long) -> Unit = {},
    onStartSelect: (Long) -> Unit = {},
) {
    val matches = remember(query, contacts) {
        if (query.isBlank()) emptyList()
        else contacts.filter { contact ->
            TextUtils.nameMatches(contact.name, query) ||
                TextUtils.nameMatches(contact.nickname.orEmpty(), query) ||
                contact.numbers.any { TextUtils.numberMatches(it.number, query) }
        }.take(60)
    }
    val digits = query.filter { it.isDigit() }

    if (matches.isEmpty() && digits.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.search_no_results),
            subtitle = stringResource(R.string.search_no_results_hint),
        )
        return
    }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        if (digits.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCallNumber(digits) }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_call),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(ltrIsolated(digits), style = MaterialTheme.typography.titleMedium)
                        CaptionText(stringResource(R.string.search_call_number))
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(start = 56.dp))
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onAddContact(digits) }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_person_add),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(ltrIsolated(digits), style = MaterialTheme.typography.titleMedium)
                        CaptionText(stringResource(R.string.search_add_contact))
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(start = 56.dp))
            }
        }
        items(matches, key = { it.id }) { contact ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                    if (selectedIds.isEmpty()) onOpenContact(contact) else onToggleSelect(contact.id)
                }
                .then(
                    if (selectedIds.isEmpty()) Modifier else Modifier
                )
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ContactAvatar(
                    name = contact.name,
                    initials = contact.initials,
                    photoUri = contact.photoUri,
                    size = 44.dp,
                )
                Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(
                        text = contact.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    contact.numbers.firstOrNull()?.let { CaptionText("${it.label} · ${ltrIsolated(it.number)}") }
                }
                Icon(
                    painter = painterResource(id = R.drawable.ic_call),
                    contentDescription = stringResource(R.string.tab_keypad),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable { onCallNumber(contact.numbers.firstOrNull()?.number ?: "") }
                        .padding(8.dp),
                )
            }
            HorizontalDivider(modifier = Modifier.padding(start = 78.dp))
        }
    }
}
