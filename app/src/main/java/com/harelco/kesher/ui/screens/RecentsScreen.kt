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
import com.harelco.kesher.util.Reminder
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
    // Long-press asks when to be reminded, instead of calling: a long-press that dials is the one
    // gesture you cannot undo if it was meant to be a reminder.
    onRemind: (String, String, String) -> Unit = { _, _, _ -> },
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
                    onLongPress = {
                        onRemind(
                            row.entry.normalized.ifBlank { row.entry.number },
                            row.contact?.name ?: row.entry.displayName.orEmpty(),
                            row.entry.number,
                        )
                    },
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
    onLongPress: () -> Unit = {},
) {
    val name = contact?.name ?: entry.displayName ?: ltrIsolated(entry.number)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onOpen,
                onLongClick = { onLongPress() },
                onLongClickLabel = stringResource(R.string.reminder_sheet_title),
            )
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

/**
 * When to be reminded about one person. Three answers cover what people actually want from a
 * call-back, and the same sheet is where an existing reminder is cancelled - a reminder you cannot
 * cancel from the same place you set it is a trap.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallbackReminderSheet(
    name: String,
    number: String,
    existing: Reminder?,
    onPick: (Long) -> Unit,
    onCancelReminder: () -> Unit,
    onDismiss: () -> Unit,
) {
    val now = System.currentTimeMillis()
    val tonight = java.util.Calendar.getInstance().apply {
        timeInMillis = now
        set(java.util.Calendar.HOUR_OF_DAY, 20)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        if (timeInMillis <= now) add(java.util.Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis
    val tomorrow = java.util.Calendar.getInstance().apply {
        timeInMillis = now
        add(java.util.Calendar.DAY_OF_YEAR, 1)
        set(java.util.Calendar.HOUR_OF_DAY, 9)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
    }.timeInMillis

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                text = if (name.isBlank()) number else name,
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(8.dp))
            if (existing != null) {
                Text(
                    text = stringResource(R.string.reminder_set_for, Format.time(existing.atMillis, com.harelco.kesher.ui.components.Format.localeFor(com.harelco.kesher.util.LocalAppLanguage.current))),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            listOf(
                R.string.reminder_in_hour to now + 60 * 60 * 1000L,
                R.string.reminder_tonight to tonight,
                R.string.reminder_tomorrow to tomorrow,
            ).forEach { (label, at) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(at) }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(id = R.drawable.ic_history), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
                }
            }
            if (existing != null) {
                TextButton(onClick = onCancelReminder, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.reminder_cancel))
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
