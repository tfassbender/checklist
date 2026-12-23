package com.tfassbender.checklist.domain

/** The lists that match the search, and what the overview says about them. */
class Overview(lists: List<CheckListSummary>, query: String) {
    private val matching = query.trim().let { text ->
        if (text.isEmpty()) lists else lists.filter { it.name.contains(text, ignoreCase = true) }
    }
    val active: List<CheckListSummary> = matching.filter { it.active }
    val inactive: List<CheckListSummary> = matching.filter { !it.active }

    /** Active lists with unchecked items; empty lists don't count. */
    val incompleteCount: Int = active.count { it.itemCount > 0 && !it.complete }
    val allCompleted: Boolean = active.isNotEmpty() && active.all { it.complete }
    val isEmpty: Boolean = matching.isEmpty()
}
