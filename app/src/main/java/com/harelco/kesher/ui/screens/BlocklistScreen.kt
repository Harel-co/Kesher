package com.harelco.kesher.ui.screens

import android.content.Context
import android.content.Intent
import android.telecom.TelecomManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.harelco.kesher.R
import com.harelco.kesher.ui.components.EmptyState
import com.harelco.kesher.util.ltrIsolated

/**
 * Numbers Kesher refuses, and the role that makes refusing possible.
 *
 * Without the call-screening role the phone never binds the service, so the screen says that
 * plainly instead of showing a list that would quietly do nothing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlocklistScreen(
    blocked: Set<String>,
    isScreener: Boolean,
    onBlock: (String) -> Unit,
    onUnblock: (String) -> Unit,
    onRequestRole: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.blocklist_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.contact_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Text(
                text = if (isScreener) {
                    stringResource(R.string.blocklist_role_on)
                } else {
                    stringResource(R.string.blocklist_role_off)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (isScreener) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.error
                },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            if (!isScreener) {
                Button(
                    onClick = onRequestRole,
                    modifier = Modifier.padding(horizontal = 20.dp),
                ) { Text(stringResource(R.string.blocklist_role_ask)) }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text(stringResource(R.string.blocklist_add_hint)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onBlock(draft)
                            draft = ""
                        }
                    },
                ) { Text(stringResource(R.string.blocklist_add)) }
            }
            TextButton(
                onClick = { openSystemBlockedNumbers(context) },
                modifier = Modifier.padding(horizontal = 12.dp),
            ) { Text(stringResource(R.string.blocklist_open_system)) }

            if (blocked.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.blocklist_empty_title),
                    subtitle = stringResource(R.string.blocklist_empty_body),
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(blocked.sorted()) { number ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = ltrIsolated(number),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { onUnblock(number) }) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_delete),
                                    contentDescription = stringResource(R.string.blocklist_remove),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun openSystemBlockedNumbers(context: Context) {
    val telecom = context.getSystemService(TelecomManager::class.java) ?: return
    val intent = try {
        telecom.createManageBlockedNumbersIntent()
    } catch (t: Throwable) {
        null
    } ?: return
    try {
        context.startActivity(intent)
    } catch (t: Throwable) {
        // Nothing to open on this build; the screen still manages Kesher's own list.
    }
}
