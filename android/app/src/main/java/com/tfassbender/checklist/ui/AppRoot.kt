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

    ChecklistTheme {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            // in landscape the camera or the navigation bar may be at the side
            Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
                when (val state = account.state) {
                    SessionState.Starting -> LoadingScreen()
                    is SessionState.Setup -> SetupScreen(state, account::connect, account::cancelSetup)
                    is SessionState.Login -> LoginScreen(state, account)
                    is SessionState.Ready -> MainScreen(state.session, account)
                }
            }
        }
    }
}
