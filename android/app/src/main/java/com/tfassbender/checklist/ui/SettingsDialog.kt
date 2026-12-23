package com.tfassbender.checklist.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.tfassbender.checklist.R
import com.tfassbender.checklist.data.AppLanguage
import com.tfassbender.checklist.data.AppSettings
import com.tfassbender.checklist.data.AppTheme

/** Theme and language; a choice is applied immediately. */
@Composable
fun SettingsDialog(settings: AppSettings, onDismiss: () -> Unit) {
    var theme by remember { mutableStateOf(settings.theme) }
    var language by remember { mutableStateOf(settings.language) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Choice(
                    stringResource(R.string.settings_theme), theme,
                    listOf(
                        AppTheme.DEVICE to stringResource(R.string.settings_like_device),
                        AppTheme.LIGHT to stringResource(R.string.settings_light),
                        AppTheme.DARK to stringResource(R.string.settings_dark),
                    ),
                ) { theme = it; settings.theme = it }
                language?.let { current ->
                    Choice(
                        stringResource(R.string.settings_language), current,
                        // the languages in their own language, so everyone finds theirs
                        listOf(
                            AppLanguage.DEVICE to stringResource(R.string.settings_like_device),
                            AppLanguage.ENGLISH to "English",
                            AppLanguage.GERMAN to "Deutsch",
                        ),
                    ) { language = it; settings.language = it }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_done)) } },
    )
}

@Composable
private fun <T> Choice(title: String, selected: T, options: List<Pair<T, String>>, onSelect: (T) -> Unit) {
    Text(title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
    Column(Modifier.selectableGroup()) {
        for ((value, label) in options) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).selectable(value == selected, role = Role.RadioButton) { onSelect(value) },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RadioButton(value == selected, onClick = null)
                Text(label, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
