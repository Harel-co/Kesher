package com.harelco.kesher.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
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
import androidx.compose.ui.unit.dp

/**
 * Label management: the order here is the order of the filter chips on the home page,
 * so this sheet is where the chip order persists from.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageLabelsSheet(
    labelOrder: List<String>,
    onMove: (Int, Int) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newLabel by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text("תוויות וסינון", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "הסדר כאן קובע את סדר הכפתורים במסך המועדפים.",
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
                        }) { Text("שמור") }
                    } else {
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
                            Icon(Icons.Filled.Add, contentDescription = "שינוי שם", modifier = Modifier.width(0.dp))
                        }
                        IconButton(onClick = { if (index > 0) onMove(index, index - 1) }) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "הזז למעלה")
                        }
                        IconButton(onClick = { if (index < labelOrder.lastIndex) onMove(index, index + 1) }) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = "הזז למטה")
                        }
                        IconButton(onClick = { onDelete(label) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "מחיקה")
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
                    placeholder = { Text("תווית חדשה") },
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        onAdd(newLabel)
                        newLabel = ""
                    },
                    enabled = newLabel.isNotBlank(),
                ) { Text("הוסף") }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}
