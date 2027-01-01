package com.harelco.kesher.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.harelco.kesher.data.CallEntry
import com.harelco.kesher.data.Contact
import com.harelco.kesher.ui.components.CallStatsLine
import com.harelco.kesher.ui.components.CaptionText
import com.harelco.kesher.ui.components.ContactAvatar
import com.harelco.kesher.ui.components.EmptyState
import com.harelco.kesher.ui.components.Format
import com.harelco.kesher.ui.components.SearchField
import com.harelco.kesher.ui.components.SectionHeader
import com.harelco.kesher.util.TextUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.TextButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import com.harelco.kesher.util.ltrIsolated
import androidx.compose.ui.res.painterResource
import com.harelco.kesher.R
import androidx.compose.ui.res.stringResource

private sealed interface RecentsRow {
    data class Day(val label: String) : RecentsRow
    data class Call(val entry: CallEntry, val contact: Contact?) : RecentsRow
}

/** The quick views above the log: everything, the ones he owes a call, known and unknown. */
private enum class RecentsFilter { ALL, MISSED, INCOMING, CONTACTS, UNKNOWN }

/** Call log grouped by day, with the contact card one tap away. */
@Composable
fun RecentsScreen(
    calls: List<CallEntry>,
    contacts: List<Contact>,
    onOpenContact: (Contact) -> Unit,
    onCallNumber: (String) -> Unit,
    onOpenNumber: (String) -> Unit,
    onSaveNumber: (String) -> Unit = {},
    onLookupNumber: (String) -> Unit = {},
) {
    var filter by rememberSaveable { mutableStateOf(RecentsFilter.ALL) }
    // Search over the call history itself: a name, or any run of digits in the number. The app
    // search above the tabs searches contacts, which is a different question.
    var query by rememberSaveable { mutableStateOf("") }
    // Keyed on the contact list as well: a rename or a deleted contact has to reach the rows,
    // and the resolved names are part of what this list is built from.
    val byId = remember(contacts) { contacts.associateBy { it.id } }
    val visible = remember(calls, filter, query, byId) {
        calls.filter { call ->
            val matchesQuery = query.isBlank() || run {
                val name = call.displayName ?: call.contactId?.let { byId[it]?.name }
                val nickname = call.contactId?.let { byId[it]?.nickname }
                (name != null && TextUtils.nameMatches(name, query)) ||
                    TextUtils.nameMatches(nickname.orEmpty(), query) ||
                    TextUtils.numberMatches(call.number, query)
            }
            if (!matchesQuery) return@filter false
            when (filter) {
                RecentsFilter.ALL -> true
                RecentsFilter.MISSED -> call.type == android.provider.CallLog.Calls.MISSED_TYPE ||
                    call.type == android.provider.CallLog.Calls.REJECTED_TYPE
                // Incoming means calls he actually took. A missed call is incoming too, but it has
                // its own filter, so counting it here would make the two chips overlap and neither
                // of them mean what the word says.
                RecentsFilter.INCOMING -> call.type == android.provider.CallLog.Calls.INCOMING_TYPE &&
                    call.durationSec > 0
                RecentsFilter.CONTACTS -> call.contactId != null
                RecentsFilter.UNKNOWN -> call.contactId == null
            }
        }
    }
    val weekStats = remember(calls) {
        com.harelco.kesher.util.statsOf(
            com.harelco.kesher.util.recentCalls(calls, System.currentTimeMillis()),
        )
    }
    val locale = com.harelco.kesher.ui.components.Format.localeFor(
        com.harelco.kesher.util.LocalAppLanguage.current,
    )
    val rows = remember(visible, locale, calls, byId) {
        val out = mutableListOf<RecentsRow>()
        var lastDay = ""
        for (call in visible) {
            val day = Format.dayLabel(call.date, locale)
            if (day != lastDay) {
                out.add(RecentsRow.Day(day))
                lastDay = day
            }
            out.add(RecentsRow.Call(call, call.contactId?.let { byId[it] }))
        }
        out
    }

    if (calls.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.empty_recents_title),
            subtitle = stringResource(R.string.empty_recents_body),
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = stringResource(R.string.search_recents_hint),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
        // What the last week adds up to. The log is the source, so the summary moves with it.
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CaptionText(stringResource(R.string.stats_recent))
            CaptionText(" · ")
            CallStatsLine(stats = weekStats)
        }
        // Scrolls sideways rather than shrinking: with five chips the last one ("Unknown") was
        // squeezed to one letter per line at the screen edge instead of staying a readable pill.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RecentsFilterChip(stringResource(R.string.recents_filter_all), filter == RecentsFilter.ALL) { filter = RecentsFilter.ALL }
            RecentsFilterChip(stringResource(R.string.recents_filter_missed), filter == RecentsFilter.MISSED) { filter = RecentsFilter.MISSED }
            RecentsFilterChip(stringResource(R.string.recents_filter_incoming), filter == RecentsFilter.INCOMING) { filter = RecentsFilter.INCOMING }
            RecentsFilterChip(stringResource(R.string.recents_filter_contacts), filter == RecentsFilter.CONTACTS) { filter = RecentsFilter.CONTACTS }
            RecentsFilterChip(stringResource(R.string.recents_filter_unknown), filter == RecentsFilter.UNKNOWN) { filter = RecentsFilter.UNKNOWN }
        }
        if (visible.isEmpty()) {
            // A search that finds nothing says so; it must not read as an empty call log.
            if (query.isNotBlank()) {
                EmptyState(
                    title = stringResource(R.string.recents_search_empty_title),
                    subtitle = stringResource(R.string.recents_search_empty_body),
                )
            } else {
                EmptyState(
                    title = stringResource(R.string.recents_filter_empty_title),
                    subtitle = stringResource(R.string.recents_filter_empty_body),
                )
            }
            return@Column
        }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(rows) { row ->
            when (row) {
                is RecentsRow.Day -> SectionHeader(row.label)
                is RecentsRow.Call -> CallRow(
                    entry = row.entry,
                    contact = row.contact,
                    onOpen = {
                        if (row.contact != null) onOpenContact(row.contact) else onOpenNumber(row.entry.number)
                    },
                    onCall = { onCallNumber(row.entry.number) },
                    onSave = { onSaveNumber(row.entry.number) },
                    onLookup = { onLookupNumber(row.entry.number) },
                )
            }
        }
        }
    }
}

@Composable
private fun RecentsFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.FilterChip(
        modifier = Modifier.widthIn(min = 72.dp),
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CallRow(
    entry: CallEntry,
    contact: Contact?,
    onOpen: () -> Unit,
    onCall: () -> Unit,
    onSave: () -> Unit,
    onLookup: () -> Unit,
) {
    val name = contact?.name ?: entry.displayName ?: ltrIsolated(entry.number)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ContactAvatar(
            name = name,
            initials = contact?.initials ?: "#",
            photoUri = contact?.photoUri,
            size = 44.dp,
        )
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(id = Format.callTypeIcon(entry.type)),
                    contentDescription = Format.callTypeLabel(entry.type),
                    tint = Format.callTypeColor(entry.type),
                    modifier = Modifier.padding(end = 4.dp).then(Modifier),
                )
                CaptionText(
                    text = buildString {
                        append(Format.time(entry.date))
                        val duration = Format.duration(entry.durationSec)
                        if (duration.isNotEmpty()) append(" · ").append(duration)
                    },
                )
            }
        }
        // A number that is not a contact gets a save button next to the dial button, so saving
        // it is one press and never a surprise jump away from the log.
        if (contact == null) {
            IconButton(onClick = onLookup) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_search),
                    contentDescription = stringResource(R.string.recents_lookup_actions),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onSave) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_person_add),
                    contentDescription = stringResource(R.string.recents_save_contact),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(onClick = onCall) {
            Icon(
                painter = painterResource(id = R.drawable.ic_call),
                contentDescription = stringResource(R.string.tab_keypad),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
    HorizontalDivider(modifier = Modifier.padding(start = 72.dp))
}
