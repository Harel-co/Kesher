package com.harelco.kesher.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.harelco.kesher.data.Contact
import com.harelco.kesher.ui.components.CaptionText
import com.harelco.kesher.ui.components.ContactAvatar
import com.harelco.kesher.ui.components.EmptyState
import com.harelco.kesher.ui.components.FilterChipsRow
import kotlin.math.roundToInt
import androidx.compose.ui.res.painterResource
import com.harelco.kesher.R
import androidx.compose.ui.res.stringResource

/**
 * The home page: his favorites as large photos, filtered by the label chips,
 * with a reorder mode that persists the order he leaves behind.
 */
@Composable
fun FavoritesScreen(
    favorites: List<Contact>,
    labelOrder: List<String>,
    labelIcons: Map<String, String>,
    labels: Map<Long, Set<String>>,
    selectedLabel: String?,
    onSelectLabel: (String?) -> Unit,
    onManageLabels: () -> Unit,
    onCall: (Contact) -> Unit,
    onOpenContact: (Contact) -> Unit,
    onMove: (Int, Int) -> Unit,
) {
    var reorderMode by remember { mutableStateOf(false) }
    val filtered = remember(favorites, labels, selectedLabel) {
        if (selectedLabel == null) favorites else favorites.filter { selectedLabel in labels[it.id].orEmpty() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (reorderMode) stringResource(R.string.title_reorder) else stringResource(R.string.tab_favorites),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            if (favorites.size > 1) {
                TextButton(onClick = { reorderMode = !reorderMode }) {
                    Text(if (reorderMode) stringResource(R.string.action_done) else stringResource(R.string.action_reorder))
                }
            }
        }
        FilterChipsRow(
            labelOrder = labelOrder,
            labelIcons = labelIcons,
            selected = selectedLabel,
            onSelect = onSelectLabel,
            onManageLabels = onManageLabels,
        )
        when {
            favorites.isEmpty() -> EmptyState(
                title = stringResource(R.string.empty_favorites_title),
                subtitle = stringResource(R.string.empty_favorites_body),
            )
            reorderMode -> ReorderableContactList(
                contacts = favorites,
                onMove = onMove,
                modifier = Modifier.fillMaxSize(),
            )
            filtered.isEmpty() -> EmptyState(
                title = stringResource(R.string.empty_favorites_filter_title),
                subtitle = stringResource(R.string.empty_favorites_filter_body),
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(filtered, key = { it.id }) { contact ->
                    FavoriteTile(
                        contact = contact,
                        label = labels[contact.id]?.firstOrNull(),
                        onClick = { onCall(contact) },
                        onLongClick = { onOpenContact(contact) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteTile(
    contact: Contact,
    label: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(MaterialTheme.shapes.large)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ContactAvatar(
            name = contact.name,
            initials = contact.initials,
            photoUri = contact.photoUri,
            size = 88.dp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = contact.name,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (label != null) {
            CaptionText(label, modifier = Modifier.padding(top = 1.dp))
        }
    }
}

/**
 * Drag-to-reorder list. Row height is fixed so the dragged row's offset converts
 * directly into a target index, which keeps the maths honest during a long drag.
 */
@Composable
fun ReorderableContactList(
    contacts: List<Contact>,
    onMove: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rowHeight = 72.dp
    val rowHeightPx = with(LocalDensity.current) { rowHeight.toPx() }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val currentContacts by rememberUpdatedState(contacts)

    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        contacts.forEach { contact ->
            val isDragging = draggingId == contact.id
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer { translationY = if (isDragging) dragOffset else 0f }
                    .background(
                        if (isDragging) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent
                    )
                    .pointerInput(contact.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggingId = contact.id
                                dragOffset = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffset += dragAmount.y
                                val from = currentContacts.indexOfFirst { it.id == draggingId }
                                if (from < 0) return@detectDragGesturesAfterLongPress
                                val shift = (dragOffset / rowHeightPx).roundToInt()
                                if (shift != 0) {
                                    val to = (from + shift).coerceIn(0, currentContacts.lastIndex)
                                    if (to != from) {
                                        onMove(from, to)
                                        dragOffset -= (to - from) * rowHeightPx
                                    }
                                }
                            },
                            onDragEnd = {
                                draggingId = null
                                dragOffset = 0f
                            },
                            onDragCancel = {
                                draggingId = null
                                dragOffset = 0f
                            },
                        )
                    }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ContactAvatar(
                    name = contact.name,
                    initials = contact.initials,
                    photoUri = contact.photoUri,
                    size = 44.dp,
                )
                Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        text = contact.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    contact.primaryNumber?.let { CaptionText(it) }
                }
                Icon(
                    painter = painterResource(id = R.drawable.ic_drag_handle),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(modifier = Modifier.padding(start = 72.dp))
        }
        Spacer(Modifier.height(24.dp))
    }
}
