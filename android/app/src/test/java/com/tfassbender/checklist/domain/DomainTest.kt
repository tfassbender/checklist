package com.tfassbender.checklist.domain

import com.tfassbender.checklist.jwt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainTest {
    private fun summary(name: String, items: Int, checked: Int, active: Boolean = true) =
        CheckListSummary(name, name, items, checked, active)

    @Test
    fun `the overview separates and counts the lists`() {
        val lists = listOf(summary("Done", 2, 2), summary("Open", 2, 1), summary("Empty", 0, 0), summary("Old", 3, 0, active = false))
        val overview = Overview(lists, "")

        assertEquals(listOf("Done", "Open", "Empty"), overview.active.map { it.name })
        assertEquals(listOf("Old"), overview.inactive.map { it.name })
        assertEquals(1, overview.incompleteCount)
        assertFalse(overview.allCompleted)
        assertTrue(Overview(lists, " done ").allCompleted)
        assertTrue(Overview(lists, "x").isEmpty)
    }

    @Test
    fun `an empty list isn't complete`() {
        assertFalse(summary("Empty", 0, 0).complete)
        assertFalse(CheckList("1", "Empty").complete)
    }

    @Test
    fun `items missing in the new order go to the end`() {
        val list = CheckList("1", "L", items = listOf("a", "b", "c", "d").map { CheckListItem(it, it) })
        assertEquals(listOf("d", "a", "b", "c"), list.withOrder(listOf("d", "gone", "a")).items.map { it.id })
    }

    @Test
    fun `a token is renewed after a day`() {
        assertFalse(shouldRenew(jwt(ageHours = 23)))
        assertTrue(shouldRenew(jwt(ageHours = 24)))
        assertTrue(shouldRenew("not a token"))
    }
}
