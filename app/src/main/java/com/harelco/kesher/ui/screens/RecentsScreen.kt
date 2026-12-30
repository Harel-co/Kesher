package com.harelco.kesher.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.harelco.kesher.data.CallEntry
import com.harelco.kesher.data.Contact
import com.harelco.kesher.ui.components.CaptionText
import com.harelco.kesher.ui.components.ContactAvatar
import com.harelco.kesher.ui.components.EmptyState
import com.harelco.kesher.ui.components.Format
import com.harelco.kesher.ui.components.SectionHeader
import com.harelco.kesher.util.ltrIsolated
import androidx.compose.ui.res.painterResource
import com.harelco.kesher.R
import androidx.compose.ui.res.stringResource

private sealed interface RecentsRow {
    data class Day(val label: String) : RecentsRow
    data class Call(val entry: CallEntry, val contact: Contact?) : RecentsRow
}

/** Call log grouped by day, with the contact card one tap away. */
@Composable
fun RecentsScreen(
    calls: List<CallEntry>,
    contactById: (Long?) -> Contact?,
    onOpenContact: (Contact) -> Unit,
    onCallNumber: (String) -> Unit,
    onOpenNumber: (String) -> Unit,
) {
    val locale = com.harelco.kesher.ui.components.Format.localeFor(
        com.harelco.kesher.util.LocalAppLanguage.current,
    )
    val rows = remember(calls, locale) {
        val out = mutableListOf<RecentsRow>()
        var lastDay = ""
        for (call in calls) {
            val day = Format.dayLabel(call.date, locale)
            if (day != lastDay) {
                out.add(RecentsRow.Day(day))
                lastDay = day
            }
            out.add(RecentsRow.Call(call, contactById(call.contactId)))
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
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CallRow(
    entry: CallEntry,
    contact: Contact?,
    onOpen: () -> Unit,
    onCall: () -> Unit,
) {
    val name = contact?.name ?: entry.displayName ?: ltrIsolated(entry.number)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onOpen, onLongClick = onCall)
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
