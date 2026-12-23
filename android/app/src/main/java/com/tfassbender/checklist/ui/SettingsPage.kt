package com.tfassbender.checklist.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.tfassbender.checklist.BuildConfig
import com.tfassbender.checklist.R
import com.tfassbender.checklist.data.AppLanguage
import com.tfassbender.checklist.data.AppSettings
import com.tfassbender.checklist.data.AppTheme
import com.tfassbender.checklist.ui.main.ActionIcon
import com.tfassbender.checklist.ui.main.BorderedCard

private const val DEVELOPER = "Tobias Faßbender"
private const val HOMEPAGE = "https://tobias-fassbender.com"
private const val REPOSITORY = "https://github.com/tfassbender/checklist"

/**
 * Theme and language (a choice is applied immediately) and information about the app.
 * [serverUrl] is null if the app isn't connected to a server yet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPage(settings: AppSettings, serverUrl: String?, loadServerVersion: suspend (String) -> String?, onBack: () -> Unit) {
    var theme by remember { mutableStateOf(settings.theme) }
    var language by remember { mutableStateOf(settings.language) }
    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { ActionIcon(R.drawable.ic_arrow_back, stringResource(R.string.settings_back), onClick = onBack) },
                title = { Text(stringResource(R.string.settings_title), fontWeight = FontWeight.Bold) },
            )
        },
    ) { padding ->
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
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
            About(serverUrl, loadServerVersion)
        }
    }
}

@Composable
private fun About(serverUrl: String?, loadServerVersion: suspend (String) -> String?) {
    val context = LocalContext.current
    fun open(url: String) = try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) { // no browser
    }

    BorderedCard {
        Text(stringResource(R.string.settings_about), Modifier.padding(16.dp, 16.dp, 16.dp, 4.dp), style = MaterialTheme.typography.titleMedium)
        InfoRow(stringResource(R.string.settings_app_version), BuildConfig.VERSION_NAME)
        if (serverUrl != null) {
            val unreachable = stringResource(R.string.settings_server_unreachable)
            val version by produceState("…", serverUrl, unreachable) { value = loadServerVersion(serverUrl) ?: unreachable }
            InfoRow(stringResource(R.string.settings_server_version), version)
        }
        InfoRow(stringResource(R.string.settings_developer), DEVELOPER) { open(HOMEPAGE) }
        InfoRow(stringResource(R.string.settings_source_code), REPOSITORY.removePrefix("https://")) { open(REPOSITORY) }
    }
}

/** With [onClick] it is a link. */
@Composable
private fun InfoRow(label: String, value: String, onClick: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, color = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun <T> Choice(title: String, selected: T, options: List<Pair<T, String>>, onSelect: (T) -> Unit) {
    BorderedCard {
        Text(title, Modifier.padding(16.dp, 16.dp, 16.dp, 4.dp), style = MaterialTheme.typography.titleMedium)
        Column(Modifier.selectableGroup().padding(bottom = 8.dp)) {
            for ((value, label) in options) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(value == selected, role = Role.RadioButton) { onSelect(value) }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RadioButton(value == selected, onClick = null)
                    Text(label)
                }
            }
        }
    }
}
