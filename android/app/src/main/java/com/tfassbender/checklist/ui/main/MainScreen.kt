package com.tfassbender.checklist.ui.main

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tfassbender.checklist.R
import com.tfassbender.checklist.data.Session
import com.tfassbender.checklist.ui.SessionViewModel

/** The app after the login. The lists follow in phase 4 of the plan. */
@Composable
fun MainScreen(session: Session, account: SessionViewModel) {
    Column(Modifier.safeDrawingPadding()) {
        Text(session.username)
        TextButton(onClick = account::logout) { Text(stringResource(R.string.account_logout)) }
    }
}
