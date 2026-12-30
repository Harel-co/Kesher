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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.harelco.kesher.R
import androidx.compose.ui.unit.dp
import com.harelco.kesher.data.CallEntry
import com.harelco.kesher.data.Contact
import com.harelco.kesher.ui.components.CaptionText
import com.harelco.kesher.ui.components.ContactAvatar
import com.harelco.kesher.ui.components.Format
import com.harelco.kesher.ui.components.SectionHeader
import androidx.compose.ui.res.stringResource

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
    onShareContact: () -> Unit,
    onSms: (String) -> Unit,
    onWhatsAppChat: (String) -> Unit,
    onWhatsAppCall: (String, Boolean) -> Unit,
    onDeleteContact: () -> Unit,
    onDeleteFailed: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(contact.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(id = R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.contact_back))
                    }
                },
                actions = {
                    IconButton(onClick = onShareContact) {
                        Icon(painterResource(id = R.drawable.ic_share), contentDescription = stringResource(R.string.contact_share))
                    }
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            painter = painterResource(id = if (isFavorite) R.drawable.ic_star else R.drawable.ic_star_outline),
                            contentDescription = stringResource(R.string.contact_favorite),
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onEditContact) {
                        Icon(painterResource(id = R.drawable.ic_edit), contentDescription = stringResource(R.string.labels_edit))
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
                        Icon(painterResource(id = R.drawable.ic_call), contentDescription = stringResource(R.string.call_dial) + " " + number.number)
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(start = 20.dp))
            }

            item {
                val primary = contact.numbers.firstOrNull()?.number
                if (primary != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        ContactActionButton(R.drawable.ic_message, stringResource(R.string.action_sms)) { onSms(primary) }
                        ContactActionButton(R.drawable.ic_chat, stringResource(R.string.action_whatsapp)) { onWhatsAppChat(primary) }
                        ContactActionButton(R.drawable.ic_videocam, stringResource(R.string.action_whatsapp_video)) { onWhatsAppCall(primary, true) }
                        ContactActionButton(R.drawable.ic_call, stringResource(R.string.action_whatsapp_voice)) { onWhatsAppCall(primary, false) }
                    }
                }
            }

            item {
                SectionHeader(stringResource(R.string.labels_section), modifier = Modifier.padding(top = 12.dp))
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
                        Icon(painterResource(id = R.drawable.ic_label), contentDescription = stringResource(R.string.labels_manage_short))
                    }
                }
            }

            item {
                SectionHeader(stringResource(R.string.call_history_section), modifier = Modifier.padding(top = 16.dp))
            }
            if (calls.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.call_history_empty),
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
                            painter = painterResource(id = Format.callTypeIcon(call.type)),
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
                                painter = painterResource(id = R.drawable.ic_call),
                                contentDescription = stringResource(R.string.call_back),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            item {
                TextButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    Icon(
                        painterResource(id = R.drawable.ic_delete),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.contact_delete), color = MaterialTheme.colorScheme.error)
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

/** One of the four quick actions under the number: icon with a caption underneath. */
@Composable
private fun ContactActionButton(iconRes: Int, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = label,
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
