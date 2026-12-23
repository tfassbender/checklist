package com.tfassbender.checklist.ui.main

import com.tfassbender.checklist.MainThreadRule
import com.tfassbender.checklist.R
import com.tfassbender.checklist.data.Session
import com.tfassbender.checklist.errorJson
import com.tfassbender.checklist.json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Semaphore

class ListViewModelTest {
    @get:Rule
    val main = MainThreadRule()

    private val server = MockWebServer()
    private val requests = CopyOnWriteArrayList<String>()
    private var expired = false

    /** Every change waits for a permit, so tests can look at the time before the server answers. */
    private val answers = Semaphore(0)

    /** What GET delivers. */
    @Volatile
    private var stored = list()

    /** The answers to changes, by "METHOD path-in-the-list"; a missing one is an error of the test. */
    private val changes = mutableMapOf<String, MockResponse>()

    @Before
    fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val key = "${request.method} ${request.path!!.removePrefix("/api/lists/l1")}".trim()
                requests += key
                if (request.method == "GET") return json(stored)
                answers.acquire()
                return changes[key] ?: MockResponse().setResponseCode(500)
            }
        }
        server.start()
    }

    @After
    fun tearDown() {
        answers.release(100)
        server.shutdown()
    }

    private fun list(active: Boolean = true, a: Boolean = false, b: Boolean = false, order: String = "ab"): String {
        val items = order.map { """{"id":"$it","description":"$it","checked":${if (it == 'a') a else b}}""" }
        return """{"id":"l1","name":"L","notes":"","active":$active,"items":$items}"""
    }

    private fun item(id: String, checked: Boolean) = json("""{"id":"$id","description":"$id","checked":$checked}""")

    private fun open(): ListViewModel {
        val session = Session(1, server.url("/").toString(), OkHttpClient(), "Tobias", "token")
        val vm = main.onMain { ListViewModel(session, "l1") { expired = true }.also { it.reload() } }
        main.waitUntil("loaded") { vm.list != null }
        return vm
    }

    private fun ListViewModel.checked() = list!!.items.filter { it.checked }.map { it.id }
    private fun ListViewModel.order() = list!!.items.joinToString("") { it.id }

    @Test
    fun `a checkmark shows at once and rolls back on an error`() {
        changes["PUT /items/a"] = errorJson(500, "STORAGE_FAILED")
        val vm = open()

        main.onMain { vm.check("a", true) }
        assertEquals(listOf("a"), main.onMain { vm.checked() })
        answers.release()
        main.waitUntil("rolled back") { vm.checked().isEmpty() && vm.message == R.string.error_storage_failed }
    }

    @Test
    fun `quick taps run in order and only the failed one rolls back`() {
        changes["PUT /items/a"] = MockResponse().setResponseCode(500)
        changes["PUT /items/b"] = item("b", true)
        val vm = open()

        main.onMain { vm.check("a", true); vm.check("b", true) }
        assertEquals(listOf("a", "b"), main.onMain { vm.checked() })
        stored = list(b = true)
        answers.release(2)
        main.waitUntil("only b") { vm.checked() == listOf("b") && vm.message != null }
        assertEquals(listOf("PUT /items/a", "PUT /items/b"), requests.filter { it.startsWith("PUT") })
    }

    @Test
    fun `a reload doesn't undo a change that is still running`() {
        changes["PUT /items/a"] = item("a", true)
        val vm = open()

        main.onMain { vm.check("a", true); vm.refresh() }
        Thread.sleep(50)
        assertEquals(listOf("GET", "PUT /items/a"), requests)
        assertEquals(listOf("a"), main.onMain { vm.checked() })
        stored = list(a = true)
        answers.release()
        main.waitUntil("reloaded") { !vm.refreshing }
        assertEquals(listOf("a"), main.onMain { vm.checked() })
    }

    @Test
    fun `checking an item activates an inactive list, only once`() {
        stored = list(active = false)
        changes["PUT /items/a"] = item("a", true)
        changes["PUT /items/b"] = item("b", true)
        changes["PUT /activate"] = json(list(active = true, a = true))
        val vm = open()

        main.onMain { vm.check("a", true); vm.check("b", true) }
        assertTrue(main.onMain { vm.list!!.active })
        answers.release(3)
        main.waitUntil("finished") { requests.size == 4 && vm.checked() == listOf("a", "b") }
        assertEquals(listOf("GET", "PUT /items/a", "PUT /activate", "PUT /items/b"), requests)
        assertTrue(main.onMain { vm.list!!.active })
    }

    @Test
    fun `unchecking an item leaves the list inactive`() {
        stored = list(active = false, a = true)
        changes["PUT /items/a"] = item("a", false)
        val vm = open()

        main.onMain { vm.check("a", false) }
        assertFalse(main.onMain { vm.list!!.active })
        answers.release()
        main.waitUntil("finished") { requests.size == 2 && vm.checked().isEmpty() }
    }

    @Test
    fun `moving and deleting show at once and roll back`() {
        val vm = open()

        main.onMain { vm.reorder(listOf("b", "a")) }
        assertEquals("ba", main.onMain { vm.order() })
        main.onMain { vm.deleteItem("a") }
        assertEquals("b", main.onMain { vm.order() })
        answers.release(2)
        main.waitUntil("rolled back") { vm.order() == "ab" }
    }

    @Test
    fun `a rejected name is reported to the dialog`() {
        changes["PUT"] = errorJson(409, "LIST_NAME_EXISTS")
        val vm = open()
        var error: Int? = null

        answers.release()
        main.onMain { vm.rename("Other") { error = it } }
        main.waitUntil("error") { error == R.string.error_list_name_exists }
        assertNull(vm.message)
        assertEquals("L", main.onMain { vm.list!!.name })
    }

    @Test
    fun `a rejected token ends the session`() {
        changes["PUT /items/a"] = MockResponse().setResponseCode(401)
        val vm = open()

        answers.release()
        main.onMain { vm.check("a", true) }
        main.waitUntil("expired") { expired }
        assertNull(vm.message)
    }
}
