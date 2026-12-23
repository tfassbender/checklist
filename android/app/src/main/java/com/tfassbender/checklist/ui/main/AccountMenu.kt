package com.tfassbender.checklist.ui.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tfassbender.checklist.R
import com.tfassbender.checklist.data.Session

@Composable
fun AccountMenu(session: Session, onOpenSettings: () -> Unit, onLogout: () -> Unit, onLogoutAll: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var confirmLogout by rememberSaveable { mutableStateOf(false) }
    var confirmLogoutAll by rememberSaveable { mutableStateOf(false) }

    Box {
        ActionIcon(R.drawable.ic_account, stringResource(R.string.account_title)) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(session.username, style = MaterialTheme.typography.titleSmall)
                Text(session.serverUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider()
            DropdownMenuItem(text = { Text(stringResource(R.string.settings_title)) }, onClick = { open = false; onOpenSettings() })
            DropdownMenuItem(text = { Text(stringResource(R.string.account_logout)) }, onClick = { open = false; confirmLogout = true })
            DropdownMenuItem(text = { Text(stringResource(R.string.account_logout_all)) }, onClick = { open = false; confirmLogoutAll = true })
        }
    }

    if (confirmLogout) {
        ConfirmDialog(
            title = stringResource(R.string.account_logout),
            text = stringResource(R.string.account_logout_message),
            confirm = stringResource(R.string.account_logout),
            onConfirm = onLogout,
            onDismiss = { confirmLogout = false },
        )
    }
    if (confirmLogoutAll) {
        ConfirmDialog(
            title = stringResource(R.string.account_logout_all),
            text = stringResource(R.string.account_logout_all_message),
            confirm = stringResource(R.string.account_logout),
            onConfirm = onLogoutAll,
            onDismiss = { confirmLogoutAll = false },
        )
    }
}
