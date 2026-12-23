package com.tfassbender.checklist.domain

import kotlinx.serialization.Serializable

/** A list as the server delivers it, with its items in the user's order. */
@Serializable
data class CheckList(
    val id: String,
    val name: String,
    val notes: String = "",
    val active: Boolean = true,
    val items: List<CheckListItem> = emptyList(),
) {
    val checkedCount: Int get() = items.count { it.checked }
    val complete: Boolean get() = items.isNotEmpty() && items.all { it.checked }

    fun withItem(item: CheckListItem) = copy(items = items.map { if (it.id == item.id) item else it })

    fun withChecked(itemId: String, checked: Boolean) =
        copy(items = items.map { if (it.id == itemId) it.copy(checked = checked) else it })

    fun withoutItem(itemId: String) = copy(items = items.filter { it.id != itemId })

    /** Items that aren't in [itemIds] (added elsewhere in the meantime) go to the end. */
    fun withOrder(itemIds: List<String>): CheckList {
        val positions = itemIds.withIndex().associate { (index, id) -> id to index }
        return copy(items = items.sortedBy { positions[it.id] ?: Int.MAX_VALUE })
    }
}

@Serializable
data class CheckListItem(val id: String, val description: String, val checked: Boolean = false)

/** What the overview shows of a list. */
@Serializable
data class CheckListSummary(
    val id: String,
    val name: String,
    val itemCount: Int,
    val checkedCount: Int,
    val active: Boolean,
) {
    val complete: Boolean get() = itemCount > 0 && checkedCount == itemCount
}
