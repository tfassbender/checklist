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
import com.tfassbender.checklist.domain.CheckList
import com.tfassbender.checklist.ui.text
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

private typealias Change = (CheckList) -> CheckList

/**
 * One list. Checking, moving and deleting items shows at once: such a change is applied on top of the server's list
 * until the server has answered. If it fails, only this change disappears again, whatever else happened meanwhile.
 */
class ListViewModel(
    private val session: Session,
    private val listId: String,
    private val onSessionExpired: () -> Unit,
) : ViewModel() {
    private val api = session.api

    /** The list as the server knows it, and the changes it hasn't confirmed yet. */
    private var saved by mutableStateOf<CheckList?>(null)
    private var pending by mutableStateOf<List<Change>>(emptyList())

    /** Null until it is loaded for the first time. */
    val list: CheckList? get() = saved?.let { pending.fold(it) { list, change -> change(list) } }

    /** Why there is no [list] to show. */
    @get:StringRes
    var loadError by mutableStateOf<Int?>(null)
        private set

    /** The user asked for new data (not set when it is reloaded in the background). */
    var refreshing by mutableStateOf(false)
        private set

    /** Shown once in the snackbar. */
    @get:StringRes
    var message by mutableStateOf<Int?>(null)

    // --- loading ---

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

    private suspend fun load() = session.requests.withLock {
        when (val result = api.list(listId)) {
            is ApiResult.Success -> {
                saved = result.value
                loadError = null
            }
            is ApiResult.Failure -> {
                // deleted on another device: don't keep showing it
                if ((result.error as? ApiError.Server)?.status == 404) saved = null
                failed(result.error) { if (saved == null) loadError = it else message = it }
            }
        }
    }

    // --- changes that show at once ---

    /** Checking an item of an inactive list also activates the list. */
    fun check(itemId: String, checked: Boolean) {
        val show: Change = { it.withChecked(itemId, checked).copy(active = it.active || checked) }
        showAtOnce(show) {
            when (val result = api.checkItem(listId, itemId, checked)) {
                is ApiResult.Failure -> result
                is ApiResult.Success -> {
                    saved = saved?.withItem(result.value)
                    if (checked && saved?.active == false) api.activateList(listId).onSuccess { saved = it } else result
                }
            }
        }
    }

    fun deleteItem(itemId: String) =
        showAtOnce({ it.withoutItem(itemId) }) { api.deleteItem(listId, itemId).onSuccess { saved = saved?.withoutItem(itemId) } }

    fun reorder(itemIds: List<String>) =
        showAtOnce({ it.withOrder(itemIds) }) { api.reorderItems(listId, itemIds).onSuccess { saved = it } }

    /** [request] also updates [saved] if it succeeds. */
    private fun showAtOnce(change: Change, request: suspend () -> ApiResult<*>) {
        pending = pending + change
        viewModelScope.launch {
            val result = session.requests.withLock {
                request().also { pending = pending.filter { it !== change } }
            }
            if (result is ApiResult.Failure) changeFailed(result.error) { message = it }
        }
    }

    // --- changes that show when they are saved ---

    fun reset() = save { api.resetList(listId).onSuccess { saved = it } }

    fun activate() = save { api.activateList(listId).onSuccess { saved = it } }

    fun deactivate() = save { api.deactivateList(listId).onSuccess { saved = it } }

    /** [onDone] gets the error, or null if it worked; the same for the other changes with a text. */
    fun rename(name: String, onDone: (Int?) -> Unit) = save(onDone) { api.renameList(listId, name).onSuccess { saved = it } }

    fun changeNotes(notes: String, onDone: (Int?) -> Unit) = save(onDone) { api.changeNotes(listId, notes).onSuccess { saved = it } }

    fun addItem(description: String, onDone: (Int?) -> Unit) = save(onDone) {
        api.addItem(listId, description).onSuccess { item -> saved = saved?.let { it.copy(items = it.items + item) } }
    }

    fun describeItem(itemId: String, description: String, onDone: (Int?) -> Unit) = save(onDone) {
        api.describeItem(listId, itemId, description).onSuccess { saved = saved?.withItem(it) }
    }

    private fun save(onDone: (Int?) -> Unit = { message = it }, request: suspend () -> ApiResult<*>) {
        viewModelScope.launch {
            when (val result = session.requests.withLock { request() }) {
                is ApiResult.Success -> onDone(null)
                is ApiResult.Failure -> changeFailed(result.error, onDone)
            }
        }
    }

    // --- errors ---

    private suspend fun changeFailed(error: ApiError, show: (Int) -> Unit) {
        failed(error, show)
        // e.g. the item was deleted on another device
        if (error is ApiError.Server) load()
    }

    private fun failed(error: ApiError, show: (Int) -> Unit) {
        if (error == ApiError.Unauthorized) onSessionExpired() else show(error.text)
    }

    private inline fun <T> ApiResult<T>.onSuccess(action: (T) -> Unit): ApiResult<T> = also { if (it is ApiResult.Success) action(it.value) }
}
