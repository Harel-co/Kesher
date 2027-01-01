package com.harelco.kesher.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.harelco.kesher.R
import com.harelco.kesher.data.PrefsStore

/**
 * One place for the choices that belong to the app rather than to a contact:
 * appearance, language, how a tap dials, and the labels behind the filter chips.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: String,
    language: String,
    directCall: Boolean,
    missedBadges: Boolean = true,
    widgetHideNumbers: Boolean = false,
    favoritesColumns: Int = 3,
    onThemeMode: (String) -> Unit,
    onLanguage: (String) -> Unit,
    onDirectCall: (Boolean) -> Unit,
    onMissedBadges: (Boolean) -> Unit = {},
    onWidgetHideNumbers: (Boolean) -> Unit = {},
    onFavoritesColumns: (Int) -> Unit = {},
    onManageLabels: () -> Unit,
    labelOrder: List<String>,
    defaultFilterPhone: String?,
    defaultFilterCar: String?,
    onDefaultFilterPhone: (String?) -> Unit,
    onDefaultFilterCar: (String?) -> Unit,
    crashReportAvailable: Boolean = false,
    onShareCrashReport: () -> Unit = {},
    onExport: () -> Unit,
    onImport: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(id = R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.contact_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            SectionLabel(stringResource(R.string.settings_appearance))
            ChoiceRow(stringResource(R.string.appearance_system), themeMode == PrefsStore.THEME_SYSTEM) { onThemeMode(PrefsStore.THEME_SYSTEM) }
            ChoiceRow(stringResource(R.string.appearance_light), themeMode == PrefsStore.THEME_LIGHT) { onThemeMode(PrefsStore.THEME_LIGHT) }
            ChoiceRow(stringResource(R.string.appearance_dark), themeMode == PrefsStore.THEME_DARK) { onThemeMode(PrefsStore.THEME_DARK) }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SectionLabel(stringResource(R.string.settings_language_title))
            ChoiceRow(stringResource(R.string.language_hebrew), language == PrefsStore.LANGUAGE_HEBREW) { onLanguage(PrefsStore.LANGUAGE_HEBREW) }
            ChoiceRow(stringResource(R.string.language_english), language == PrefsStore.LANGUAGE_ENGLISH) { onLanguage(PrefsStore.LANGUAGE_ENGLISH) }
            Text(
                text = stringResource(R.string.language_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SectionLabel(stringResource(R.string.settings_default_filters))
            FilterChoice(
                title = stringResource(R.string.settings_default_filter_phone),
                labels = labelOrder,
                selected = defaultFilterPhone,
                onSelect = onDefaultFilterPhone,
            )
            FilterChoice(
                title = stringResource(R.string.settings_default_filter_car),
                labels = labelOrder,
                selected = defaultFilterCar,
                onSelect = onDefaultFilterCar,
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SectionLabel(stringResource(R.string.settings_dialing))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_direct_call), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(R.string.settings_direct_call_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(checked = directCall, onCheckedChange = onDirectCall)
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_missed_badges), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(R.string.settings_missed_badges_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(checked = missedBadges, onCheckedChange = onMissedBadges)
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_widget_hide_numbers), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(R.string.settings_widget_hide_numbers_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(checked = widgetHideNumbers, onCheckedChange = onWidgetHideNumbers)
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_favorites_columns), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(R.string.settings_favorites_columns_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                SingleChoiceSegmentedButtonRow {
                    listOf(3, 4).forEachIndexed { index, count ->
                        SegmentedButton(
                            selected = favoritesColumns == count,
                            onClick = { onFavoritesColumns(count) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
                        ) { Text(count.toString()) }
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SectionLabel(stringResource(R.string.settings_labels))
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onManageLabels).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.labels_manage), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Icon(painterResource(id = R.drawable.ic_label), contentDescription = null)
            }

            if (crashReportAvailable) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                SectionLabel(stringResource(R.string.settings_support))
                Row(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onShareCrashReport).padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.settings_share_crash),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SectionLabel(stringResource(R.string.settings_backup))
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onExport).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.settings_export), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onImport).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.settings_import), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            }

            Spacer(Modifier.height(24.dp))
            Text(
                // The version comes from the build, so it can never go stale the way a typed
                // "0.4" did.
                text = stringResource(R.string.settings_about, com.harelco.kesher.BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect)
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

/** A row that opens a menu of "All" plus his labels, used for the two open-on filters. */
@Composable
private fun FilterChoice(
    title: String,
    labels: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = true }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(
            text = selected ?: stringResource(R.string.labels_all),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Box {
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.labels_all)) },
                    onClick = {
                        onSelect(null)
                        expanded = false
                    },
                )
                for (label in labels) {
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            onSelect(label)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}
