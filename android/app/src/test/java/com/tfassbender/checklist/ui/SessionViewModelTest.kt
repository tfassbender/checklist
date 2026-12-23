package com.tfassbender.checklist.ui

import com.tfassbender.checklist.FakeCipher
import com.tfassbender.checklist.FakeDataStore
import com.tfassbender.checklist.MainThreadRule
import com.tfassbender.checklist.R
import com.tfassbender.checklist.data.Session
import com.tfassbender.checklist.data.SessionStore
import com.tfassbender.checklist.data.remote.AuthResponse
import com.tfassbender.checklist.errorJson
import com.tfassbender.checklist.json
import com.tfassbender.checklist.jwt
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class SessionViewModelTest {
    @get:Rule
    val main = MainThreadRule()

    private val server = MockWebServer()
    private val store = SessionStore(FakeDataStore(), FakeCipher)
    private lateinit var url: String

    @Before
    fun setUp() {
        server.start()
        url = server.url("/").toString()
    }

    @After
    fun tearDown() = server.shutdown()

    private fun start(): SessionViewModel {
        val vm = main.onMain { SessionViewModel(store, OkHttpClient(), "https://") }
        main.waitUntil("started") { vm.state != SessionState.Starting }
        return vm
    }

    private fun save(token: String) = runBlocking {
        store.setServerUrl(url)
        store.setLogin(AuthResponse(token, "Tobias"))
    }

    private fun savedToken() = runBlocking { store.login()?.token }

    private fun SessionViewModel.session(): Session = (state as SessionState.Ready).session

    @Test
    fun `the first start asks for the server, then for the login`() {
        val vm = start()
        assertEquals(SessionState.Setup("https://"), vm.state)

        server.enqueue(json("""{"application":"checklist","version":"1.1.0"}"""))
        main.onMain { vm.connect(url) }
        main.waitUntil("login") { vm.state is SessionState.Login }

        server.enqueue(errorJson(401, "INVALID_CREDENTIALS"))
        main.onMain { vm.login("tobias", "wrong") }
        main.waitUntil("error") { (vm.state as SessionState.Login).error == R.string.error_invalid_credentials }

        val token = jwt(0)
        server.enqueue(json("""{"token":"$token","username":"Tobias"}"""))
        main.onMain { vm.login(" tobias ", "right") }
        main.waitUntil("ready") { vm.state is SessionState.Ready }
        assertEquals("Tobias", vm.session().username)
        assertEquals(token, savedToken())
    }

    @Test
    fun `another application isn't accepted as server`() {
        val vm = start()
        server.enqueue(json("""{"application":"todo","version":"3.0.0"}"""))
        main.onMain { vm.connect(url) }
        main.waitUntil("error") { (vm.state as SessionState.Setup).error == R.string.setup_wrong_server }
        assertNull(runBlocking { store.serverUrl() })
    }

    @Test
    fun `a saved login is used without asking the server`() {
        save(jwt(ageHours = 1))
        server.shutdown()

        assertEquals("Tobias", start().session().username)
    }

    @Test
    fun `an old token is renewed at the start`() {
        val old = jwt(ageHours = 48)
        val new = jwt(ageHours = 0)
        save(old)
        server.enqueue(json("""{"token":"$new","username":"Tobias"}"""))

        val vm = start()
        main.waitUntil("renewed") { vm.session().token == new }
        main.waitUntil("saved") { savedToken() == new }
        val request = server.takeRequest()
        assertEquals("/api/auth/refresh", request.path)
        assertEquals("Bearer $old", request.getHeader("Authorization"))
    }

    @Test
    fun `a failed renewal keeps the login, only 401 ends it`() {
        val old = jwt(ageHours = 48)
        save(old)
        server.enqueue(MockResponse().setResponseCode(503))
        val vm = start()
        server.takeRequest()

        // the next resume tries again, as soon as the first attempt has finished
        server.enqueue(MockResponse().setResponseCode(401))
        main.waitUntil("second attempt") {
            vm.renewIfOld()
            server.requestCount == 2
        }
        main.waitUntil("logged out") { vm.state == SessionState.Login(url, info = R.string.login_session_expired) }
        main.waitUntil("forgotten") { savedToken() == null }
    }

    @Test
    fun `a late 401 of an earlier login is ignored`() {
        save(jwt(0))
        val vm = start()
        val first = vm.session()
        main.onMain { vm.logout() }
        server.enqueue(json("""{"token":"${jwt(0, "second")}","username":"Tobias"}"""))
        main.onMain { vm.login("Tobias", "pass") }
        main.waitUntil("ready") { vm.state is SessionState.Ready }

        val second = vm.session()
        main.onMain { vm.sessionExpired(first) }
        assertSame(second, vm.session())
    }

    @Test
    fun `logging out everywhere needs the server`() {
        save(jwt(0))
        val vm = start()
        var error: Int? = null
        server.enqueue(MockResponse().setResponseCode(500))
        main.onMain { vm.logoutAll { error = it } }
        main.waitUntil("error") { error == R.string.error_unknown }
        assertEquals("Tobias", vm.session().username)

        server.enqueue(MockResponse().setResponseCode(204))
        main.onMain { vm.logoutAll { } }
        main.waitUntil("logged out") { vm.state == SessionState.Login(url, info = R.string.login_logged_out_all) }
    }

    @Test
    fun `another server forgets the login`() {
        save(jwt(0))
        runBlocking { store.setServerUrl("https://other.example.com/") }
        assertNull(savedToken())
    }
}
