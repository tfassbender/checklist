package com.tfassbender.checklist.data.remote

import com.tfassbender.checklist.domain.CheckList
import com.tfassbender.checklist.domain.CheckListItem
import com.tfassbender.checklist.domain.CheckListSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.UnknownServiceException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** The server's REST API, see README.md in the repo root. [token] is sent as Bearer token if it is set. */
class ChecklistApi(baseUrl: String, private val client: OkHttpClient, private val token: () -> String?) {
    private val base = baseUrl.toHttpUrl()

    // coerceInputValues: null for a field with a default value (e.g. the notes of an old list) gives the default
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    // --- server and login ---

    suspend fun version(): ApiResult<VersionResponse> = call("GET", "version")

    suspend fun login(username: String, password: String): ApiResult<AuthResponse> =
        call("POST", "auth", "login", body = body(CredentialsRequest(username, password, longLived = true)))

    suspend fun register(username: String, password: String): ApiResult<AuthResponse> =
        call("POST", "auth", "register", body = body(CredentialsRequest(username, password, longLived = true)))

    /** A fresh token with the same lifetime. */
    suspend fun refresh(): ApiResult<AuthResponse> = call("POST", "auth", "refresh", body = EMPTY)

    /** Makes all tokens of the user invalid, including this one. */
    suspend fun logoutAll(): ApiResult<Unit> = send("POST", "auth", "logout-all", body = EMPTY) { }

    // --- lists ---

    /** The last changed list comes first. */
    suspend fun lists(): ApiResult<List<CheckListSummary>> = call("GET", "lists")

    suspend fun list(id: String): ApiResult<CheckList> = call("GET", "lists", id)

    suspend fun createList(name: String): ApiResult<CheckList> = call("POST", "lists", body = body(CreateListRequest(name)))

    suspend fun renameList(id: String, name: String): ApiResult<CheckList> =
        call("PUT", "lists", id, body = body(UpdateListRequest(name = name)))

    suspend fun changeNotes(id: String, notes: String): ApiResult<CheckList> =
        call("PUT", "lists", id, body = body(UpdateListRequest(notes = notes)))

    suspend fun deleteList(id: String): ApiResult<Unit> = send("DELETE", "lists", id) { }

    /** Unchecks all items. */
    suspend fun resetList(id: String): ApiResult<CheckList> = call("POST", "lists", id, "reset", body = EMPTY)

    suspend fun activateList(id: String): ApiResult<CheckList> = call("PUT", "lists", id, "activate", body = EMPTY)

    /** Also unchecks all items. */
    suspend fun deactivateList(id: String): ApiResult<CheckList> = call("PUT", "lists", id, "deactivate", body = EMPTY)

    // --- items ---

    suspend fun addItem(listId: String, description: String): ApiResult<CheckListItem> =
        call("POST", "lists", listId, "items", body = body(CreateItemRequest(description)))

    suspend fun checkItem(listId: String, itemId: String, checked: Boolean): ApiResult<CheckListItem> =
        call("PUT", "lists", listId, "items", itemId, body = body(UpdateItemRequest(checked = checked)))

    suspend fun describeItem(listId: String, itemId: String, description: String): ApiResult<CheckListItem> =
        call("PUT", "lists", listId, "items", itemId, body = body(UpdateItemRequest(description = description)))

    suspend fun deleteItem(listId: String, itemId: String): ApiResult<Unit> = send("DELETE", "lists", listId, "items", itemId) { }

    suspend fun reorderItems(listId: String, itemIds: List<String>): ApiResult<CheckList> =
        call("PUT", "lists", listId, "items", "reorder", body = body(ReorderItemsRequest(itemIds)))

    // --- plumbing ---

    private inline fun <reified T> body(value: T): RequestBody = json.encodeToString(value).toRequestBody(JSON)

    private suspend inline fun <reified T> call(method: String, vararg path: String, body: RequestBody? = null): ApiResult<T> =
        send(method, *path, body = body) { json.decodeFromString<T>(it) }

    private suspend fun <T> send(method: String, vararg path: String, body: RequestBody? = null, parse: (String) -> T): ApiResult<T> = try {
        val url = base.newBuilder().addPathSegment("api").apply { path.forEach { addPathSegment(it) } }.build()
        val token = token()
        val request = Request.Builder().url(url).method(method, body)
            .apply { if (token != null) header("Authorization", "Bearer $token") }
            .build()
        client.newCall(request).await().use { response ->
            withContext(Dispatchers.IO) {
                val text = response.body?.string().orEmpty()
                when {
                    response.isSuccessful -> ApiResult.Success(parse(text))
                    // without a token it is a failed login, whose code says so
                    response.code == 401 && token != null -> ApiResult.Failure(ApiError.Unauthorized)
                    else -> ApiResult.Failure(ApiError.Server(response.code, errorCode(text)))
                }
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: UnknownServiceException) {
        ApiResult.Failure(ApiError.InsecureConnection)
    } catch (_: IOException) {
        ApiResult.Failure(ApiError.Network)
    } catch (_: IllegalArgumentException) { // also covers SerializationException
        ApiResult.Failure(ApiError.Unexpected)
    }

    private fun errorCode(body: String): String? = try {
        json.decodeFromString<ErrorResponse>(body).code
    } catch (_: IllegalArgumentException) { // e.g. the HTML error page of a proxy
        null
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onResponse(call: Call, response: Response) = continuation.resume(response) { _, value, _ -> value.close() }
            override fun onFailure(call: Call, e: IOException) {
                if (!continuation.isCancelled) continuation.resumeWithException(e)
            }
        })
    }

    companion object {
        /** The name a checklist server reports in [version]. */
        const val APPLICATION = "checklist"

        private val JSON = "application/json; charset=utf-8".toMediaType()
        private val EMPTY = ByteArray(0).toRequestBody(JSON)

        /** Adds the scheme if missing and makes sure the URL ends with "/"; null if it isn't a valid URL. */
        fun normalizeServerUrl(input: String): String? {
            val trimmed = input.trim()
            if (trimmed.isEmpty()) return null
            val withScheme = if (trimmed.contains("://")) trimmed else "https://$trimmed"
            return try {
                withScheme.toHttpUrl().newBuilder().query(null).fragment(null).build().toString().let { if (it.endsWith("/")) it else "$it/" }
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }
}
