package com.tfassbender.checklist.ui.setup

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.tfassbender.checklist.R
import com.tfassbender.checklist.ui.SessionState
import com.tfassbender.checklist.ui.SessionViewModel

@Composable
private fun CenteredForm(subtitle: String, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(painterResource(R.drawable.ic_checklist), contentDescription = null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

@Composable
private fun Message(@StringRes text: Int?, color: Color) {
    if (text != null) Text(stringResource(text), Modifier.fillMaxWidth(), color = color)
}

@Composable
private fun SubmitButton(label: String, busy: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth(), enabled = enabled && !busy) {
        if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = LocalContentColor.current, strokeWidth = 2.dp) else Text(label)
    }
}

@Composable
fun LoadingScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
fun SetupScreen(state: SessionState.Setup, onConnect: (String) -> Unit, onCancel: () -> Unit, onOpenSettings: () -> Unit) {
    var url by rememberSaveable { mutableStateOf(state.url) }
    CenteredForm(stringResource(R.string.setup_subtitle)) {
        Message(state.error, MaterialTheme.colorScheme.error)
        OutlinedTextField(
            value = url, onValueChange = { url = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.setup_address)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onConnect(url) }),
        )
        SubmitButton(stringResource(R.string.setup_connect), state.busy, enabled = url.isNotBlank()) { onConnect(url) }
        if (state.previous != null) {
            BackHandler(onBack = onCancel)
            TextButton(onClick = onCancel, enabled = !state.busy) { Text(stringResource(R.string.common_cancel)) }
        }
        TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.settings_title)) }
    }
}

@Composable
fun LoginScreen(state: SessionState.Login, account: SessionViewModel, onOpenSettings: () -> Unit) {
    var registering by rememberSaveable { mutableStateOf(false) }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    val complete = username.isNotBlank() && password.isNotEmpty()

    fun submit() {
        if (!complete) return
        if (registering) account.register(username, password) else account.login(username, password)
    }

    fun switchTo(register: Boolean) {
        registering = register
        account.clearError()
    }

    CenteredForm(stringResource(R.string.login_subtitle)) {
        PrimaryTabRow(selectedTabIndex = if (registering) 1 else 0, containerColor = Color.Transparent) {
            Tab(!registering, { switchTo(false) }, enabled = !state.busy, unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant, text = { Text(stringResource(R.string.login_login)) })
            Tab(registering, { switchTo(true) }, enabled = !state.busy, unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant, text = { Text(stringResource(R.string.login_register)) })
        }
        // above the fields: the keyboard covers what is below them
        Message(state.info, MaterialTheme.colorScheme.onSurfaceVariant)
        Message(state.error, MaterialTheme.colorScheme.error)
        OutlinedTextField(
            value = username, onValueChange = { username = it }, singleLine = true,
            modifier = Modifier.fillMaxWidth().semantics { contentType = if (registering) ContentType.NewUsername else ContentType.Username },
            label = { Text(stringResource(R.string.login_username)) },
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Next),
        )
        OutlinedTextField(
            value = password, onValueChange = { password = it }, singleLine = true,
            modifier = Modifier.fillMaxWidth().semantics { contentType = if (registering) ContentType.NewPassword else ContentType.Password },
            label = { Text(stringResource(R.string.login_password)) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { submit() }),
        )
        SubmitButton(
            stringResource(if (registering) R.string.login_create_account else R.string.login_login),
            state.busy, enabled = complete, onClick = ::submit,
        )
        Text(state.serverUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = account::changeServer, enabled = !state.busy) { Text(stringResource(R.string.setup_change_server)) }
        TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.settings_title)) }
    }
}
