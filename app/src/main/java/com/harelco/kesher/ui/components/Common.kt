package com.harelco.kesher.ui.components


import androidx.compose.material3.TextButton

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import com.harelco.kesher.util.ContactPhotos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import androidx.compose.ui.res.painterResource
import com.harelco.kesher.R
import com.harelco.kesher.util.CallStats
import com.harelco.kesher.util.ltrIsolated
import androidx.compose.ui.res.stringResource

/** Circular contact photo with an initials fallback, sized for grids and rows. */
@Composable
fun ContactAvatar(
    name: String,
    initials: String,
    photoUri: String?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val image: ImageBitmap? by produceState<ImageBitmap?>(initialValue = null, photoUri) {
        value = withContext(Dispatchers.IO) { ContactPhotos.loadImage(context, photoUri) }
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(avatarColor(name)),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = image
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = initials,
                color = Color.White,
                fontWeight = FontWeight.Medium,
                fontSize = (size.value * 0.3f).sp,
            )
        }
    }
}

private fun avatarColor(seed: String): Color {
    val palette = listOf(
        Color(0xFF1A73E8), Color(0xFF188038), Color(0xFFD93025), Color(0xFF9334E6),
        Color(0xFFE8710A), Color(0xFF007B83), Color(0xFFB80672), Color(0xFF5F6368),
    )
    if (seed.isEmpty()) return palette.last()
    return palette[abs(seed.hashCode()) % palette.size]
}

/**
 * YouTube-style filter chips over his labels.
 *
 * Each chip can carry an icon he picked, and a long press jumps straight to label
 * management - which is where the chip order is changed - so reordering is reachable
 * from the row itself rather than only from the menu.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FilterChipsRow(
    labelOrder: List<String>,
    labelIcons: Map<String, String>,
    selected: String?,
    onSelect: (String?) -> Unit,
    onManageLabels: () -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            LabelChip(
                text = stringResource(R.string.labels_all),
                iconKey = null,
                selected = selected == null,
                onClick = { onSelect(null) },
                onLongClick = onManageLabels,
            )
        }
        items(labelOrder, key = { it }) { label ->
            LabelChip(
                text = label,
                iconKey = labelIcons[label],
                selected = selected == label,
                onClick = { onSelect(if (selected == label) null else label) },
                onLongClick = onManageLabels,
            )
        }
        item {
            // Icon only, and the same 32dp height and border as the label chips so the whole
            // row sits on one line instead of the edit button standing taller than the rest.
            Surface(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onManageLabels),
                shape = RoundedCornerShape(8.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_tune),
                        contentDescription = stringResource(R.string.labels_edit),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LabelChip(
    text: String,
    iconKey: String?,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val container = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val content = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = Modifier
            .height(32.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(8.dp),
        color = container,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LabelIcons.drawableFor(iconKey)?.let { iconRes ->
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(text = text, style = MaterialTheme.typography.labelLarge, color = content)
        }
    }
}

/** Search field shown on every page, as he asked. */
@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.search_hint),
    focusRequester: FocusRequester? = null,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = if (focusRequester != null) {
            modifier.fillMaxWidth().focusRequester(focusRequester)
        } else {
            modifier.fillMaxWidth()
        },
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(painterResource(id = R.drawable.ic_search), contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(painterResource(id = R.drawable.ic_close), contentDescription = stringResource(R.string.search_clear))
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
    )
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
fun EmptyState(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Small caption line under a name, e.g. the number or a label list. */
@Composable
fun CaptionText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/**
 * One line of call arithmetic: how many calls, how many went unanswered, how long he talked.
 * The numbers are bidi-isolated, because they sit inside a Hebrew sentence.
 */
@Composable
fun CallStatsLine(stats: CallStats, modifier: Modifier = Modifier) {
    val parts = buildList {
        add(stringResource(R.string.stats_calls, ltrIsolated(stats.calls.toString())))
        if (stats.missed > 0) {
            add(stringResource(R.string.stats_missed, ltrIsolated(stats.missed.toString())))
        }
        if (stats.talkMinutes > 0) {
            add(stringResource(R.string.stats_talk, ltrIsolated(stats.talkMinutes.toString())))
        }
    }
    Text(
        text = parts.joinToString(" · "),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        modifier = modifier,
    )
}

@Composable
fun AvatarWithNameRow(
    name: String,
    initials: String,
    photoUri: String?,
    primary: String,
    secondary: String?,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ContactAvatar(name = name, initials = initials, photoUri = photoUri, size = 48.dp)
        Column(
            modifier = Modifier.weight(1f).padding(start = 14.dp, end = 8.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (secondary != null) {
                CaptionText(secondary)
            } else {
                CaptionText(primary)
            }
        }
        trailing()
    }
}

/**
 * The lookup button on a number that is not a contact: a popup with the three routes, instead of
 * jumping straight to Google. The two share entries open the messenger's own chat picker with the
 * number already in the message, which is how a Telegram bot can be asked about it at all - there
 * is no t.me/<bot>?text form to deep-link into.
 */
@Composable
fun NumberLookupDialog(
    number: String,
    onGoogle: () -> Unit,
    onTelegram: () -> Unit,
    onWhatsApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lookup_title)) },
        text = {
            Column {
                Text(
                    text = ltrIsolated(number),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = stringResource(R.string.lookup_disclosure),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                )
                TextButton(onClick = onGoogle, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.lookup_google), modifier = Modifier.fillMaxWidth())
                }
                TextButton(onClick = onTelegram, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.lookup_telegram), modifier = Modifier.fillMaxWidth())
                }
                TextButton(onClick = onWhatsApp, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.lookup_whatsapp), modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.lookup_cancel)) }
        },
    )
}
