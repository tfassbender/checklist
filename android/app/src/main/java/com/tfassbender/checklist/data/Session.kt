package com.tfassbender.checklist.data

import com.tfassbender.checklist.data.remote.ChecklistApi
import kotlinx.coroutines.sync.Mutex
import okhttp3.OkHttpClient

/**
 * A login at a server. Every login has its own token and [api], so a token is never sent to another server and a
 * late answer to an earlier login can be told apart. [id] is a new number for every login.
 */
class Session(
    val id: Int,
    val serverUrl: String,
    client: OkHttpClient,
    val username: String,
    @Volatile var token: String,
) {
    val api = ChecklistApi(serverUrl, client) { token }

    /**
     * Held during every request for lists and items, so they run one after the other: quick taps arrive in the
     * right order, and reloaded data always contains the changes made before.
     */
    val requests = Mutex()
}
