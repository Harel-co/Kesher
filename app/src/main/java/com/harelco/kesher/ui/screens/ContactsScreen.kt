package com.harelco.kesher.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harelco.kesher.data.Contact
import com.harelco.kesher.ui.components.CaptionText
import com.harelco.kesher.ui.components.ContactAvatar
import com.harelco.kesher.ui.components.EmptyState
import com.harelco.kesher.util.TextUtils
import com.harelco.kesher.util.ltrIsolated
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.harelco.kesher.R

private sealed interface ContactRow {
    data class Letter(val letter: String) : ContactRow
    data class Person(val contact: Contact) : ContactRow
}

/**
 * The full address book, grouped by first letter with a Hebrew-aware jump index
 * down the side. Only letters that actually have contacts appear.
 */
@Composable
fun ContactsScreen(
    contacts: List<Contact>,
    onOpenContact: (Contact) -> Unit,
    onCall: (Contact) -> Unit,
    selectedIds: Set<Long> = emptySet(),
    onToggleSelect: (Long) -> Unit = {},
    onStartSelect: (Long) -> Unit = {},
    // Only the screenshot test passes this: a fast-scroll drag cannot be performed on a
    // rendered frame, so the test seeds the state the drag would have produced.
    previewDragLetter: String? = null,
) {
    if (contacts.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.empty_contacts_title),
            subtitle = stringResource(R.string.empty_contacts_body),
        )
        return
    }

    val rows = remember(contacts) { buildRows(contacts) }
    val letterIndex = remember(rows) {
        buildMap {
            rows.forEachIndexed { index, row -> if (row is ContactRow.Letter) put(row.letter, index) }
        }
    }
    // Which section each row sits in, so the index can highlight the letter he is looking at.
    val letterForRow = remember(rows) {
        val out = ArrayList<String>(rows.size)
        var current = ""
        for (row in rows) {
            if (row is ContactRow.Letter) current = row.letter
            out.add(current)
        }
        out
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // Keyed on the sections: without the key the state captured the first list it ever saw, so
    // after a contacts refresh the highlighted letter was computed against the old sections.
    val currentLetter by remember(letterForRow) {
        derivedStateOf { letterForRow.getOrNull(listState.firstVisibleItemIndex) }
    }

    // A Material fast scroller: the letter rail is both tappable and draggable, and while a drag
    // is in progress the letter under the finger shows in a bubble beside it, the way Android's
    // own contacts list does. Tapping a letter still jumps straight to that section.
    val letters = letterIndex.keys.toList()
    var railHeightPx by remember { mutableIntStateOf(0) }
    var railTopPx by remember { mutableIntStateOf(0) }
    val haptics = LocalHapticFeedback.current
    var dragLetter by remember { mutableStateOf(previewDragLetter) }
    var dragFraction by remember { mutableFloatStateOf(if (previewDragLetter != null) 0.45f else 0f) }
    val density = LocalDensity.current

    fun letterAt(y: Float, height: Int): String? {
        if (letters.isEmpty() || height <= 0) return null
        val slot = (y / height * letters.size).toInt().coerceIn(0, letters.size - 1)
        return letters[slot]
    }
    fun jumpTo(letter: String?) {
        val index = letter?.let { letterIndex[it] } ?: return
        scope.launch { listState.scrollToItem(index) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxSize()) {
            LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxHeight()) {
                itemsIndexed(rows) { _, row ->
                    when (row) {
                        is ContactRow.Letter -> LetterHeader(row.letter)
                        is ContactRow.Person -> ContactRowView(
                            contact = row.contact,
                            selected = row.contact.id in selectedIds,
                            selecting = selectedIds.isNotEmpty(),
                            onClick = {
                                if (selectedIds.isEmpty()) onOpenContact(row.contact) else onToggleSelect(row.contact.id)
                            },
                            onLongClick = { onStartSelect(row.contact.id) },
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    // Wider than the letters need: the rail is a touch target, and a 28dp column
                    // of 10sp letters was far below the 48dp minimum in both directions.
                    .width(40.dp)
                    .fillMaxHeight()
                    // The add-contact button sits at the bottom of this same edge, so the index
                    // stops above it instead of running underneath it.
                    .padding(top = 6.dp, bottom = 84.dp)
                    .onSizeChanged { railHeightPx = it.height }
                    .onGloballyPositioned { railTopPx = it.positionInParent().y.roundToInt() }
                    .pointerInput(letters) {
                        detectVerticalDragGestures(
                            onDragStart = { offset ->
                                dragFraction = if (railHeightPx > 0) offset.y / railHeightPx else 0f
                                dragLetter = letterAt(offset.y, railHeightPx) ?: currentLetter
                                jumpTo(dragLetter)
                            },
                            onDragEnd = { dragLetter = null },
                            onDragCancel = { dragLetter = null },
                        ) { change, _ ->
                            change.consume()
                            dragFraction = if (railHeightPx > 0) change.position.y / railHeightPx else 0f
                            val letter = letterAt(change.position.y, railHeightPx)
                            if (letter != dragLetter) {
                                dragLetter = letter
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                jumpTo(letter)
                            }
                        }
                    },
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // The Material thumb: a pill on the rail that widens while it is being dragged,
                // so the rail reads as something to grab rather than a column of small letters.
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(if (dragLetter != null) 10.dp else 6.dp)
                        .height(if (dragLetter != null) 48.dp else 32.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = if (dragLetter != null) 0.9f else 0.45f)),
                )
                for ((letter, index) in letterIndex) {
                    val active = letter == currentLetter
                    Box(
                        // One touch target per letter, as tall as the rail allows and as wide as
                        // the rail, with the letter centred inside it. TalkBack gets a label that
                        // says what the tap does instead of a bare letter.
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 22.dp)
                            .clip(CircleShape)
                            .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable(
                                onClickLabel = stringResource(R.string.contacts_jump_to_letter, letter),
                            ) { scope.launch { listState.scrollToItem(index) } },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = letter,
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        val shown = dragLetter
        if (shown != null) {
            // Position from the rail's own measured top and height, in the same coordinate space
            // the finger reports, so the bubble sits under the finger instead of near it.
            val bubblePx = with(density) { 56.dp.toPx() }
            val centre = railTopPx + railHeightPx * dragFraction
            val minY = railTopPx.toFloat()
            val maxY = (railTopPx + railHeightPx - bubblePx).coerceAtLeast(minY)
            val top = with(density) { (centre - bubblePx / 2).coerceIn(minY, maxY).toDp() }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shadowElevation = 4.dp,
                modifier = Modifier
                    // The rail is the Row's last child, so it sits on the End edge (left in
                    // Hebrew, right in English); the bubble follows the same edge.
                    .align(Alignment.TopEnd)
                    .padding(end = 30.dp)
                    .offset(y = top)
                    .size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(shown, fontSize = 26.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

private fun buildRows(contacts: List<Contact>): List<ContactRow> {
    val grouped = contacts.groupBy { letterOf(it.name) }
    val letters = grouped.keys.sortedWith { a, b -> TextUtils.compareNames(a, b) }
    val rows = mutableListOf<ContactRow>()
    for (letter in letters) {
        rows.add(ContactRow.Letter(letter))
        grouped[letter]?.forEach { rows.add(ContactRow.Person(it)) }
    }
    return rows
}

private fun letterOf(name: String): String {
    val folded = TextUtils.fold(name)
    val first = folded.firstOrNull() ?: return "#"
    return if (first.isLetter()) first.uppercase() else "#"
}

@Composable
private fun LetterHeader(letter: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 16.dp, vertical = 5.dp),
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContactRowView(
    contact: Contact,
    selected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f) else Color.Transparent
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = stringResource(R.string.a11y_long_press_select),
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selecting) {
            Icon(
                painter = painterResource(
                    id = if (selected) R.drawable.ic_check_circle else R.drawable.ic_check_empty
                ),
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(end = 12.dp),
            )
        }
        ContactAvatar(
            name = contact.name,
            initials = contact.initials,
            photoUri = contact.photoUri,
            size = 44.dp,
        )
        Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
            Text(
                text = contact.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // A contact with no name shows its number as the title, so the number must not
            // then be repeated underneath it.
            val first = contact.numbers.firstOrNull()
            if (first != null && TextUtils.normalizeNumber(first.number) != TextUtils.normalizeNumber(contact.name)) {
                CaptionText("${first.label} · ${ltrIsolated(first.number)}")
            }
        }
    }
    HorizontalDivider(modifier = Modifier.padding(start = 74.dp))
}
