package com.tfassbender.checklist.ui.main

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tfassbender.checklist.data.Session
import com.tfassbender.checklist.data.remote.ApiError
import com.tfassbender.checklist.data.remote.ApiResult
import com.tfassbender.checklist.data.remote.ChecklistApi
import com.tfassbender.checklist.domain.CheckListSummary
import com.tfassbender.checklist.ui.text
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

class OverviewViewModel(private val session: Session, private val onSessionExpired: () -> Unit) : ViewModel() {
    /** Null until they are loaded for the first time. */
    var lists by mutableStateOf<List<CheckListSummary>?>(null)
        private set

    /** Why there are no [lists] to show. */
    @get:StringRes
    var loadError by mutableStateOf<Int?>(null)
        private set

    /** The user asked for new data (not set when it is reloaded in the background). */
    var refreshing by mutableStateOf(false)
        private set

    /** Shown once in the snackbar. */
    @get:StringRes
    var message by mutableStateOf<Int?>(null)

    fun reload() {
        viewModelScope.launch { load() }
    }

    fun refresh() {
        refreshing = true
        viewModelScope.launch {
            load()
            refreshing = false
        }
    }

    private suspend fun load() {
        when (val result = session.requests.withLock { session.api.lists() }) {
            is ApiResult.Success -> {
                lists = result.value
                loadError = null
            }
            is ApiResult.Failure -> failed(result.error) { if (lists == null) loadError = it else message = it }
        }
    }

    /** [onDone] gets the error, or null if the list was created. */
    fun create(name: String, onDone: (Int?) -> Unit) = change(onError = onDone, onSuccess = { onDone(null) }) { it.createList(name) }

    fun delete(id: String) = change { it.deleteList(id) }

    fun activate(id: String) = change { it.activateList(id) }

    fun deactivate(id: String) = change { it.deactivateList(id) }

    private fun change(
        onError: (Int) -> Unit = { message = it },
        onSuccess: () -> Unit = {},
        request: suspend (ChecklistApi) -> ApiResult<*>,
    ) {
        viewModelScope.launch {
            when (val result = session.requests.withLock { request(session.api) }) {
                is ApiResult.Success -> {
                    onSuccess()
                    load()
                }
                is ApiResult.Failure -> {
                    failed(result.error, onError)
                    // e.g. the list was deleted on another device
                    if (result.error is ApiError.Server) load()
                }
            }
        }
    }

    private fun failed(error: ApiError, show: (Int) -> Unit) {
        if (error == ApiError.Unauthorized) onSessionExpired() else show(error.text)
    }
}
