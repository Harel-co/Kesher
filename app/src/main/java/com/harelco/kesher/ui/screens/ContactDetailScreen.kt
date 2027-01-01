package com.harelco.kesher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import com.harelco.kesher.R
import com.harelco.kesher.util.daysUntilBirthday
import com.harelco.kesher.util.ltrIsolated
import com.harelco.kesher.util.turningAge
import java.time.LocalDate
import androidx.compose.ui.unit.dp
import com.harelco.kesher.data.CallEntry
import com.harelco.kesher.util.statsOf
import com.harelco.kesher.data.Contact
import com.harelco.kesher.ui.components.CallStatsLine
import com.harelco.kesher.ui.components.CaptionText
import com.harelco.kesher.ui.components.ContactAvatar
import com.harelco.kesher.ui.components.Format
import com.harelco.kesher.ui.components.SectionHeader
import androidx.compose.ui.res.stringResource

/**
 * One person: every number they have, the labels he assigned, and the call history
 * with them, laid out the way Google's contact card does it.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    onWhatsAppCall: (Boolean) -> Unit,
    onDeleteContact: () -> Unit,
    onDeleteFailed: () -> Unit,
    /** False for a number he never saved: the same card, without the contact-only actions. */
    isSavedContact: Boolean = true,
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
                    if (isSavedContact) {
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                painter = painterResource(id = if (isFavorite) R.drawable.ic_star else R.drawable.ic_star_outline),
                                contentDescription = stringResource(R.string.contact_favorite),
                                tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(onClick = onEditContact) {
                        Icon(
                            painter = painterResource(id = if (isSavedContact) R.drawable.ic_edit else R.drawable.ic_person_add),
                            contentDescription = stringResource(
                                if (isSavedContact) R.string.labels_edit else R.string.recents_save_contact
                            ),
                        )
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
                val context = LocalContext.current
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val clipboard = context.getSystemService(ClipboardManager::class.java)
                            clipboard?.setPrimaryClip(ClipData.newPlainText("phone", number.number))
                            Toast.makeText(context, context.getString(R.string.number_copied), Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        CaptionText(number.label)
                        // The number keeps Latin/digit order inside a Hebrew layout.
                        Text(ltrIsolated(number.number), style = MaterialTheme.typography.titleMedium)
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
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ContactActionButton(R.drawable.ic_message, stringResource(R.string.action_sms), Modifier.weight(1f)) { onSms(primary) }
                        ContactActionButton(R.drawable.ic_chat, stringResource(R.string.action_whatsapp), Modifier.weight(1f)) { onWhatsAppChat(primary) }
                        ContactActionButton(R.drawable.ic_videocam, stringResource(R.string.action_whatsapp_video), Modifier.weight(1f)) { onWhatsAppCall(true) }
                        ContactActionButton(R.drawable.ic_call, stringResource(R.string.action_whatsapp_voice), Modifier.weight(1f)) { onWhatsAppCall(false) }
                    }
                }
            }

            if (contact.birthday != null || !contact.note.isNullOrBlank() || !contact.nickname.isNullOrBlank()) item {
                // Read straight from the address book: Kesher shows these, it does not edit them.
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                    contact.birthday?.let { birthday ->
                        val today = LocalDate.now()
                        val days = daysUntilBirthday(birthday, today)
                        val whenText = when (days) {
                            0 -> stringResource(R.string.birthday_today)
                            1 -> stringResource(R.string.birthday_tomorrow)
                            else -> stringResource(R.string.birthday_in_days, ltrIsolated(days.toString()))
                        }
                        val age = turningAge(birthday, today)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.birthday_label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (age != null && days > 1) {
                                    stringResource(R.string.birthday_value_age, ltrIsolated(days.toString()), ltrIsolated(age.toString()))
                                } else {
                                    whenText
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    if (!contact.nickname.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.nickname_label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(text = contact.nickname, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (!contact.note.isNullOrBlank()) {
                        Text(
                            text = stringResource(R.string.note_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        Text(text = contact.note, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (isSavedContact) item {
                SectionHeader(stringResource(R.string.labels_section), modifier = Modifier.padding(top = 12.dp))
                // Chips wrap onto as many lines as they need: with many labels a single row ran
                // off the screen and left a scrollbar taller than the chips themselves.
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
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
            if (calls.isNotEmpty()) {
                item {
                    // The numbers come from the rows of the call log this card was built from, not
                    // from the beginning of time: the label says so instead of leaving it implied.
                    CaptionText(
                        stringResource(R.string.stats_window_note),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                    )
                }
                item {
                    CallStatsLine(
                        stats = statsOf(calls),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                }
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
            // Only a real contact can be deleted. On the card for an unsaved number the button
            // asked for confirmation and then did nothing, because there was nothing to delete.
            if (isSavedContact) item {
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

    // The button used to set a flag nothing read, so tapping delete did nothing at all.
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.contact_delete_confirm)) },
            text = { Text(stringResource(R.string.contact_delete_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDeleteContact()
                    },
                ) { Text(stringResource(R.string.contact_delete_yes), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.contact_delete_no))
                }
            },
        )
    }
}

/** One of the four quick actions under the number: icon with a caption underneath. */
@Composable
private fun ContactActionButton(iconRes: Int, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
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
