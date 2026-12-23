package com.tfassbender.checklist.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import com.tfassbender.checklist.data.Session
import com.tfassbender.checklist.ui.SessionViewModel

/** The app after the login: the overview, or one list over it. */
@Composable
fun MainScreen(session: Session, account: SessionViewModel, onOpenSettings: () -> Unit) {
    var openList by rememberSaveable { mutableStateOf<String?>(null) }
    // keeps the search and the scroll position of the overview while a list is open
    val screens = rememberSaveableStateHolder()

    when (val id = openList) {
        null -> screens.SaveableStateProvider("overview") {
            OverviewScreen(session, account, onOpen = { openList = it }, onOpenSettings = onOpenSettings)
        }
        else -> {
            BackHandler { openList = null }
            ListScreen(session, id, account, onBack = { openList = null })
        }
    }
}
