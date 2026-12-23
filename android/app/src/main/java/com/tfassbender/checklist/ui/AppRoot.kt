package com.tfassbender.checklist.ui

import androidx.compose.foundation.layout.fillMaxSize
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
            when (val state = account.state) {
                SessionState.Starting -> LoadingScreen()
                is SessionState.Setup -> SetupScreen(state, account::connect, account::cancelSetup)
                is SessionState.Login -> LoginScreen(state, account)
                is SessionState.Ready -> MainScreen(state.session, account)
            }
        }
    }
}
