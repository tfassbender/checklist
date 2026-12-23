package com.tfassbender.checklist.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tfassbender.checklist.AppContainer
import com.tfassbender.checklist.ui.main.MainScreen
import com.tfassbender.checklist.ui.setup.LoadingScreen
import com.tfassbender.checklist.ui.setup.LoginScreen
import com.tfassbender.checklist.ui.setup.SetupScreen
import com.tfassbender.checklist.ui.theme.ChecklistTheme

@Composable
fun AppRoot(container: AppContainer) {
    val account: SessionViewModel = viewModel(factory = SessionViewModel.factory(container))
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { account.renewIfOld() }

    var showSettings by rememberSaveable { mutableStateOf(false) }
    val openSettings = { showSettings = true }
    // keeps what was typed and scrolled while the settings are open
    val screens = rememberSaveableStateHolder()

    ChecklistTheme {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            // in landscape the camera or the navigation bar may be at the side
            Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
                if (showSettings) {
                    SettingsPage(container.settings, account.serverUrl, account::serverVersion, onBack = { showSettings = false })
                } else screens.SaveableStateProvider("app") {
                    when (val state = account.state) {
                        SessionState.Starting -> LoadingScreen()
                        is SessionState.Setup -> SetupScreen(state, account::connect, account::cancelSetup, openSettings)
                        is SessionState.Login -> LoginScreen(state, account, openSettings)
                        is SessionState.Ready -> MainScreen(state.session, account, openSettings)
                    }
                }
            }
        }
    }
}
