package com.tfassbender.checklist

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.tfassbender.checklist.data.TokenCipher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import okhttp3.mockwebserver.MockResponse
import org.junit.Assert.fail
import org.junit.rules.ExternalResource
import java.util.Base64
import java.util.concurrent.Executors

/** Preferences in memory. */
class FakeDataStore : DataStore<Preferences> {
    private val mutex = Mutex()
    override val data = MutableStateFlow(emptyPreferences())
    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
        mutex.withLock { transform(data.value).also { data.value = it } }
}

/** Reverses the text, so tests can tell encrypted and plain text apart. */
object FakeCipher : TokenCipher {
    override fun encrypt(plain: String) = plain.reversed()
    override fun decrypt(stored: String) = stored.reversed()
}

/** A real thread as main thread, for view models that talk to a MockWebServer. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainThreadRule : ExternalResource() {
    private lateinit var main: ExecutorCoroutineDispatcher

    override fun before() {
        main = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        Dispatchers.setMain(main)
    }

    override fun after() {
        Dispatchers.resetMain()
        main.close()
    }

    fun <T> onMain(action: () -> T): T = runBlocking { withContext(main) { action() } }

    /** Waits until the condition is true on the main thread. */
    fun waitUntil(what: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 5_000_000_000
        while (!onMain(condition)) {
            if (System.nanoTime() > deadline) fail("Timeout: $what")
            Thread.sleep(5)
        }
    }
}

fun json(body: String, status: Int = 200): MockResponse =
    MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(body)

fun errorJson(status: Int, code: String): MockResponse = json("""{"message":"x","status":$status,"code":"$code"}""", status)

/** A JWT (without a valid signature) that was issued [ageHours] ago. */
fun jwt(ageHours: Long, name: String = "t"): String {
    val issuedAt = System.currentTimeMillis() / 1000 - ageHours * 3600
    val payload = Base64.getUrlEncoder().withoutPadding().encodeToString("""{"upn":"$name","iat":$issuedAt}""".toByteArray())
    return "header.$payload.signature"
}
