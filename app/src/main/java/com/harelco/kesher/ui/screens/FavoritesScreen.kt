package com.harelco.kesher.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.harelco.kesher.data.Contact
import com.harelco.kesher.ui.components.CaptionText
import com.harelco.kesher.ui.components.ContactAvatar
import com.harelco.kesher.ui.components.EmptyState
import com.harelco.kesher.ui.components.FilterChipsRow
import com.harelco.kesher.util.ltrIsolated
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
    // Contacts whose last call was missed and not yet returned: they carry a dot on the tile.
    owedCallIds: Set<Long> = emptySet(),
    // Three across by default, four if he chose it in Settings.
    columns: Int = 3,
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
                columns = GridCells.Fixed(columns.coerceIn(3, 4)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(filtered, key = { it.id }) { contact ->
                    FavoriteTile(
                        contact = contact,
                        owedCall = contact.id in owedCallIds,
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
    owedCall: Boolean,
    label: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val missedCallLabel = stringResource(R.string.a11y_missed_call_badge)
    // At four across the cell is narrower than the avatar, and a circle clipped by its cell reads
    // as an oval. Take the cell width whenever it is the smaller of the two, so the avatar stays
    // square - and therefore round - at three across and at four.
    BoxWithConstraints {
        // The tile pads 4dp on each side, and that padding is inside this box, so the avatar has
        // to fit the cell minus it. One value for both dimensions, or the circle comes out an oval.
        val room = maxWidth - 8.dp
        val avatarSize = if (room < 88.dp) room else 88.dp
        Column(
            modifier = Modifier
                .clip(MaterialTheme.shapes.large)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onLongClickLabel = stringResource(R.string.a11y_long_press_open),
                )
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box {
                ContactAvatar(
                    name = contact.name,
                    initials = contact.initials,
                    photoUri = contact.photoUri,
                    size = avatarSize,
                )
                if (owedCall) {
                    // A missed call he has not returned: one dot, no numbers to read while walking.
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 2.dp, y = (-2).dp)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error)
                            .semantics { contentDescription = missedCallLabel },
                    )
                }
            }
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
}

/**
 * Drag-to-reorder list.
 *
 * The row pitch is fixed, and nothing is committed until he lets go: the dragged row
 * follows the finger for as long as he keeps dragging and the rows it passes slide out of
 * the way. The previous version reordered live on every row crossing, which restarted the
 * gesture after the first swap and made a long move impossible.
 */
@OptIn(ExperimentalFoundationApi::class)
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
    var startIndex by remember { mutableIntStateOf(-1) }

    val targetIndex = if (draggingId == null || startIndex < 0) {
        startIndex
    } else {
        (startIndex + (dragOffset / rowHeightPx).roundToInt()).coerceIn(0, contacts.lastIndex)
    }

    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        contacts.forEachIndexed { index, contact ->
            val isDragging = contact.id == draggingId
            val shiftPx = when {
                draggingId == null -> 0f
                isDragging -> dragOffset
                index > startIndex && index <= targetIndex -> -rowHeightPx
                index < startIndex && index >= targetIndex -> rowHeightPx
                else -> 0f
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer { translationY = shiftPx }
                    .background(if (isDragging) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                    .pointerInput(contact.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggingId = contact.id
                                startIndex = index
                                dragOffset = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffset += dragAmount.y
                            },
                            onDragEnd = {
                                val from = startIndex
                                val to = (from + (dragOffset / rowHeightPx).roundToInt())
                                    .coerceIn(0, contacts.lastIndex)
                                draggingId = null
                                dragOffset = 0f
                                startIndex = -1
                                if (from >= 0 && to != from) onMove(from, to)
                            },
                            onDragCancel = {
                                draggingId = null
                                dragOffset = 0f
                                startIndex = -1
                            },
                        )
                    },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).align(Alignment.CenterStart),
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
                        contact.primaryNumber?.let { CaptionText(ltrIsolated(it)) }
                    }
                    Icon(
                        painter = painterResource(id = R.drawable.ic_drag_handle),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 72.dp),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
