package com.tfassbender.checklist.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tfassbender.checklist.AppContainer
import com.tfassbender.checklist.BuildConfig
import com.tfassbender.checklist.R
import com.tfassbender.checklist.data.Session
import com.tfassbender.checklist.data.SessionStore
import com.tfassbender.checklist.data.remote.ApiError
import com.tfassbender.checklist.data.remote.ApiResult
import com.tfassbender.checklist.data.remote.AuthResponse
import com.tfassbender.checklist.data.remote.ChecklistApi
import com.tfassbender.checklist.domain.shouldRenew
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

/** Which screen the app shows: the server address, the login, or the lists. */
sealed interface SessionState {
    data object Starting : SessionState

    /** [previous]: the login the user came from and can go back to. */
    data class Setup(
        val url: String,
        val previous: Login? = null,
        @param:StringRes val error: Int? = null,
        val busy: Boolean = false,
    ) : SessionState

    data class Login(
        val serverUrl: String,
        @param:StringRes val error: Int? = null,
        @param:StringRes val info: Int? = null,
        val busy: Boolean = false,
    ) : SessionState

    data class Ready(val session: Session) : SessionState
}

/**
 * Server address → login → lists. A saved login goes straight to the lists, also without a connection; it only ends
 * when the user logs out or the server rejects the token.
 */
class SessionViewModel(
    private val store: SessionStore,
    private val httpClient: OkHttpClient,
    private val defaultServerUrl: String,
) : ViewModel() {
    var state by mutableStateOf<SessionState>(SessionState.Starting)
        private set

    private var sessions = 0
    private var renewal: Job? = null

    init {
        viewModelScope.launch {
            val url = store.serverUrl()
            val login = store.login()
            when {
                url == null -> state = SessionState.Setup(defaultServerUrl)
                login == null -> state = SessionState.Login(url)
                else -> showLists(url, login)
            }
        }
    }

    fun connect(input: String) {
        val setup = state as? SessionState.Setup ?: return
        if (setup.busy) return
        val url = ChecklistApi.normalizeServerUrl(input)
        if (url == null) {
            state = setup.copy(url = input, error = R.string.setup_invalid_address)
            return
        }
        state = setup.copy(url = input, error = null, busy = true)
        viewModelScope.launch {
            val error = when (val result = ChecklistApi(url, httpClient) { null }.version()) {
                is ApiResult.Success -> if (result.value.application == ChecklistApi.APPLICATION) null else R.string.setup_wrong_server
                is ApiResult.Failure -> when (result.error) {
                    ApiError.Network, ApiError.InsecureConnection -> result.error.text
                    else -> R.string.setup_wrong_server
                }
            }
            if (error == null) {
                store.setServerUrl(url)
                state = SessionState.Login(url)
            } else {
                state = setup.copy(url = input, error = error, busy = false)
            }
        }
    }

    /** The server the app is connected to, null before the first connection. */
    val serverUrl: String?
        get() = when (val current = state) {
            SessionState.Starting -> null
            is SessionState.Setup -> current.previous?.serverUrl
            is SessionState.Login -> current.serverUrl
            is SessionState.Ready -> current.session.serverUrl
        }

    /** Null if the server can't be reached. */
    suspend fun serverVersion(url: String): String? =
        (ChecklistApi(url, httpClient) { null }.version() as? ApiResult.Success)?.value?.version

    fun changeServer() {
        val login = state as? SessionState.Login ?: return
        if (!login.busy) state = SessionState.Setup(login.serverUrl, previous = login.copy(error = null))
    }

    /** Back from "Change server" without changing it. */
    fun cancelSetup() {
        val setup = state as? SessionState.Setup ?: return
        if (!setup.busy) state = setup.previous ?: return
    }

    fun login(username: String, password: String) = authenticate { it.login(username.trim(), password) }

    fun register(username: String, password: String) = authenticate { it.register(username.trim(), password) }

    private fun authenticate(request: suspend (ChecklistApi) -> ApiResult<AuthResponse>) {
        val login = state as? SessionState.Login ?: return
        if (login.busy) return
        state = login.copy(busy = true, error = null, info = null)
        viewModelScope.launch {
            when (val result = request(ChecklistApi(login.serverUrl, httpClient) { null })) {
                is ApiResult.Success -> {
                    store.setLogin(result.value)
                    showLists(login.serverUrl, result.value)
                }
                is ApiResult.Failure -> state = login.copy(busy = false, info = null, error = result.error.text)
            }
        }
    }

    /** Hides the error of the last attempt, e.g. when switching between login and registration. */
    fun clearError() {
        (state as? SessionState.Login)?.let { state = it.copy(error = null) }
    }

    private fun showLists(url: String, login: AuthResponse) {
        state = SessionState.Ready(Session(++sessions, url, httpClient, login.username, login.token))
        renewIfOld()
    }

    /**
     * Replaces the token by a fresh one if it is older than a day, so users who open the app regularly never have
     * to log in again. If that fails, the old token stays valid and the next resume tries again.
     */
    fun renewIfOld() {
        val session = (state as? SessionState.Ready)?.session ?: return
        if (renewal?.isActive == true || !shouldRenew(session.token)) return
        renewal = viewModelScope.launch {
            when (val result = session.api.refresh()) {
                is ApiResult.Success -> if (isCurrent(session)) {
                    session.token = result.value.token
                    store.setLogin(result.value)
                }
                is ApiResult.Failure -> if (result.error == ApiError.Unauthorized) sessionExpired(session)
            }
        }
    }

    /** Logs out on this device only. */
    fun logout() {
        val session = (state as? SessionState.Ready)?.session ?: return
        endSession(session, info = null)
    }

    fun logoutAll(onError: (Int) -> Unit) {
        val session = (state as? SessionState.Ready)?.session ?: return
        viewModelScope.launch {
            when (val result = session.api.logoutAll()) {
                is ApiResult.Success -> endSession(session, R.string.login_logged_out_all)
                is ApiResult.Failure ->
                    if (result.error == ApiError.Unauthorized) sessionExpired(session) else onError(result.error.text)
            }
        }
    }

    /** The server rejected the token of [session]: it expired or was revoked on another device. */
    fun sessionExpired(session: Session) = endSession(session, R.string.login_session_expired)

    private fun endSession(session: Session, @StringRes info: Int?) {
        if (!isCurrent(session)) return // a late answer to an earlier login
        state = SessionState.Login(session.serverUrl, info = info)
        viewModelScope.launch { store.clearLogin() }
    }

    private fun isCurrent(session: Session) = (state as? SessionState.Ready)?.session === session

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { SessionViewModel(container.sessionStore, container.httpClient, BuildConfig.DEFAULT_SERVER_URL) }
        }
    }
}
