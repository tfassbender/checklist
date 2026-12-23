package com.tfassbender.checklist.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.tfassbender.checklist.data.remote.AuthResponse
import kotlinx.coroutines.flow.first

/** What the app keeps between starts: the server address and the login (its token encrypted). */
class SessionStore(private val dataStore: DataStore<Preferences>, private val cipher: TokenCipher) {

    suspend fun serverUrl(): String? = dataStore.data.first()[SERVER_URL]

    suspend fun setServerUrl(url: String) {
        dataStore.edit {
            if (it[SERVER_URL] != url) { // a login only belongs to its server
                it.remove(TOKEN)
                it.remove(USERNAME)
            }
            it[SERVER_URL] = url
        }
    }

    suspend fun login(): AuthResponse? {
        val data = dataStore.data.first()
        val token = data[TOKEN]?.let(cipher::decrypt) ?: return null
        return AuthResponse(token, data[USERNAME] ?: return null)
    }

    suspend fun setLogin(login: AuthResponse) {
        dataStore.edit {
            it[TOKEN] = cipher.encrypt(login.token)
            it[USERNAME] = login.username
        }
    }

    suspend fun clearLogin() {
        dataStore.edit {
            it.remove(TOKEN)
            it.remove(USERNAME)
        }
    }

    private companion object {
        val SERVER_URL = stringPreferencesKey("server_url")
        val TOKEN = stringPreferencesKey("session_token")
        val USERNAME = stringPreferencesKey("username")
    }
}
