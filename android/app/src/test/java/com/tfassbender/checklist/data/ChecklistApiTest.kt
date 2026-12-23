package com.tfassbender.checklist.data

import com.tfassbender.checklist.data.remote.ApiError
import com.tfassbender.checklist.data.remote.ApiResult
import com.tfassbender.checklist.data.remote.ChecklistApi
import com.tfassbender.checklist.errorJson
import com.tfassbender.checklist.json
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ChecklistApiTest {
    private val server = MockWebServer()
    private var token: String? = "secret"
    private lateinit var api: ChecklistApi

    @Before
    fun setUp() {
        server.start()
        api = ChecklistApi(server.url("/").toString(), OkHttpClient()) { token }
    }

    @After
    fun tearDown() = server.shutdown()

    private fun <T> ApiResult<T>.value() = (this as ApiResult.Success).value
    private fun ApiResult<*>.error() = (this as ApiResult.Failure).error

    @Test
    fun `login asks for a long-lived token and sends no old one`() = runTest {
        token = null
        server.enqueue(json("""{"token":"t","username":"Tobias"}"""))

        assertEquals("Tobias", api.login("tobias", "pass").value().username)
        val request = server.takeRequest()
        assertEquals("POST /api/auth/login HTTP/1.1", request.requestLine)
        assertEquals("""{"username":"tobias","password":"pass","longLived":true}""", request.body.readUtf8())
        assertNull(request.getHeader("Authorization"))
    }

    @Test
    fun `a list is read as the server sends it`() = runTest {
        server.enqueue(json("""{"id":"l1","name":"Trip","notes":null,"active":false,"createdAt":"2026-12-22T08:12:30Z","updatedAt":"2026-12-22T08:12:30Z",
            "items":[{"id":"i1","description":"Passport","checked":true,"orderIndex":0}]}"""))

        val list = api.list("l1").value()
        assertEquals("", list.notes)
        assertEquals(false, list.active)
        assertEquals("Passport", list.items.single().description)
        val request = server.takeRequest()
        assertEquals("GET /api/lists/l1 HTTP/1.1", request.requestLine)
        assertEquals("Bearer secret", request.getHeader("Authorization"))
    }

    @Test
    fun `changes only contain the changed field`() = runTest {
        repeat(2) { server.enqueue(json("""{"id":"i1","description":"x","checked":true,"orderIndex":0}""")) }
        server.enqueue(json("""{"id":"l1","name":"x"}"""))

        api.checkItem("l1", "i1", true)
        api.describeItem("l1", "i1", "x")
        api.changeNotes("l1", "")
        server.takeRequest().let {
            assertEquals("PUT /api/lists/l1/items/i1 HTTP/1.1", it.requestLine)
            assertEquals("""{"checked":true}""", it.body.readUtf8())
        }
        assertEquals("""{"description":"x"}""", server.takeRequest().body.readUtf8())
        assertEquals("""{"notes":""}""", server.takeRequest().body.readUtf8())
    }

    @Test
    fun `requests without an answer body succeed`() = runTest {
        repeat(2) { server.enqueue(MockResponse().setResponseCode(204)) }

        assertTrue(api.deleteItem("l1", "i1") is ApiResult.Success)
        assertTrue(api.logoutAll() is ApiResult.Success)
    }

    @Test
    fun `a rejected token is told apart from a wrong password`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))
        assertEquals(ApiError.Unauthorized, api.lists().error())

        token = null
        server.enqueue(errorJson(401, "INVALID_CREDENTIALS"))
        assertEquals(ApiError.Server(401, "INVALID_CREDENTIALS"), api.login("a", "b").error())
    }

    @Test
    fun `errors keep the code of the server`() = runTest {
        server.enqueue(errorJson(409, "LIST_NAME_EXISTS"))
        server.enqueue(MockResponse().setResponseCode(502).setBody("<html>Bad gateway</html>"))
        server.enqueue(json("<html>another app</html>"))

        assertEquals(ApiError.Server(409, "LIST_NAME_EXISTS"), api.createList("x").error())
        assertEquals(ApiError.Server(502, null), api.lists().error())
        assertEquals(ApiError.Unexpected, api.version().error())
    }

    @Test
    fun `no server is a network error`() = runTest {
        server.shutdown()
        assertEquals(ApiError.Network, api.lists().error())
    }

    @Test
    fun `server addresses are normalized`() {
        assertEquals("https://checklist.example.com/", ChecklistApi.normalizeServerUrl(" checklist.example.com "))
        assertEquals("http://10.0.2.2:4715/", ChecklistApi.normalizeServerUrl("http://10.0.2.2:4715"))
        assertEquals("https://host/sub/", ChecklistApi.normalizeServerUrl("https://host/sub?a=b#c"))
        assertNull(ChecklistApi.normalizeServerUrl(""))
        assertNull(ChecklistApi.normalizeServerUrl("https://"))
    }
}
