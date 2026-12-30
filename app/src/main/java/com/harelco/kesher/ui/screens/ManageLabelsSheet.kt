package com.harelco.kesher.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.size
import com.harelco.kesher.R
import com.harelco.kesher.ui.components.LabelIcons

/**
 * Label management: the order here is the order of the filter chips on the home page,
 * so this sheet is where the chip order persists from.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageLabelsSheet(
    labelOrder: List<String>,
    labelIcons: Map<String, String>,
    onSetIcon: (String, String?) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newLabel by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<String?>(null) }
    var iconPickerFor by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(stringResource(R.string.labels_manage), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.labels_order_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))

            labelOrder.forEachIndexed { index, label ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (renaming == label) {
                        OutlinedTextField(
                            value = renameText,
                            onValueChange = { renameText = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                        Button(onClick = {
                            onRename(label, renameText)
                            renaming = null
                        }) { Text(stringResource(R.string.labels_save)) }
                    } else {
                        IconButton(onClick = { iconPickerFor = label }) {
                            val iconRes = LabelIcons.drawableFor(labelIcons[label])
                            Icon(
                                painter = painterResource(id = iconRes ?: R.drawable.ic_label),
                                contentDescription = stringResource(R.string.label_icon),
                                tint = if (iconRes != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                renaming = label
                                renameText = label
                            },
                        ) {
                            Icon(painterResource(id = R.drawable.ic_add), contentDescription = stringResource(R.string.labels_rename), modifier = Modifier.width(0.dp))
                        }
                        IconButton(onClick = { if (index > 0) onMove(index, index - 1) }) {
                            Icon(painterResource(id = R.drawable.ic_arrow_up), contentDescription = stringResource(R.string.labels_move_up))
                        }
                        IconButton(onClick = { if (index < labelOrder.lastIndex) onMove(index, index + 1) }) {
                            Icon(painterResource(id = R.drawable.ic_arrow_down), contentDescription = stringResource(R.string.labels_move_down))
                        }
                        IconButton(onClick = { onDelete(label) }) {
                            Icon(painterResource(id = R.drawable.ic_delete), contentDescription = stringResource(R.string.labels_delete))
                        }
                    }
                }
                HorizontalDivider()
            }

            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newLabel,
                    onValueChange = { newLabel = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.labels_new)) },
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        onAdd(newLabel)
                        newLabel = ""
                    },
                    enabled = newLabel.isNotBlank(),
                ) { Text(stringResource(R.string.labels_add)) }
            }
            Spacer(Modifier.height(28.dp))
        }
    }

    val pickerLabel = iconPickerFor
    if (pickerLabel != null) {
        AlertDialog(
            onDismissRequest = { iconPickerFor = null },
            title = { Text(stringResource(R.string.label_icon)) },
            text = {
                // Every icon, grouped by kind, in a grid he can scroll through.
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier.heightIn(max = 420.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (category in LabelIcons.categories) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = stringResource(category.titleRes),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        items(category.keys, key = { it }) { key ->
                            IconChoice(key) {
                                onSetIcon(pickerLabel, key)
                                iconPickerFor = null
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSetIcon(pickerLabel, null)
                    iconPickerFor = null
                }) { Text(stringResource(R.string.label_icon_none)) }
            },
        )
    }
}

@Composable
private fun IconChoice(key: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val iconRes = LabelIcons.drawableFor(key)
        if (iconRes != null) {
            Icon(painterResource(id = iconRes), contentDescription = key)
        }
    }
}
