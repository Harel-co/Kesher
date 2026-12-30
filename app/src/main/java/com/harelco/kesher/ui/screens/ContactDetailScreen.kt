package com.harelco.kesher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.harelco.kesher.data.CallEntry
import com.harelco.kesher.data.Contact
import com.harelco.kesher.ui.components.CaptionText
import com.harelco.kesher.ui.components.ContactAvatar
import com.harelco.kesher.ui.components.Format
import com.harelco.kesher.ui.components.SectionHeader

/**
 * One person: every number they have, the labels he assigned, and the call history
 * with them, laid out the way Google's contact card does it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactDetailScreen(
    contact: Contact,
    labels: Set<String>,
    labelOrder: List<String>,
    calls: List<CallEntry>,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onCall: (String) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleLabel: (String) -> Unit,
    onEditContact: () -> Unit,
    onManageLabels: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(contact.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "חזרה")
                    }
                },
                actions = {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = "מועדף",
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onEditContact) {
                        Icon(Icons.Filled.Edit, contentDescription = "עריכה")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ContactAvatar(
                        name = contact.name,
                        initials = contact.initials,
                        photoUri = contact.photoUri,
                        size = 112.dp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = contact.name,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    if (labels.isNotEmpty()) {
                        CaptionText(labels.joinToString(" · "))
                    }
                }
            }

            items(contact.numbers) { number ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        CaptionText(number.label)
                        Text(number.number, style = MaterialTheme.typography.titleMedium)
                    }
                    FilledIconButton(onClick = { onCall(number.number) }) {
                        Icon(Icons.Filled.Call, contentDescription = "חיוג ${number.number}")
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(start = 20.dp))
            }

            item {
                SectionHeader("תוויות", modifier = Modifier.padding(top = 12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (label in labelOrder) {
                            FilterChip(
                                selected = label in labels,
                                onClick = { onToggleLabel(label) },
                                label = { Text(label) },
                            )
                        }
                    }
                    IconButton(onClick = onManageLabels) {
                        Icon(Icons.Filled.Label, contentDescription = "ניהול תוויות")
                    }
                }
            }

            item {
                SectionHeader("היסטוריית שיחות", modifier = Modifier.padding(top = 16.dp))
            }
            if (calls.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "אין שיחות מוקלטות עם איש הקשר הזה.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(calls.take(50)) { call ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Format.callTypeIcon(call.type),
                            contentDescription = Format.callTypeLabel(call.type),
                            tint = Format.callTypeColor(call.type),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${Format.dayLabel(call.date)} · ${Format.time(call.date)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            val duration = Format.duration(call.durationSec)
                            if (duration.isNotEmpty()) CaptionText(duration)
                        }
                        IconButton(onClick = { onCall(call.number) }) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = "חיוג חזרה",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
