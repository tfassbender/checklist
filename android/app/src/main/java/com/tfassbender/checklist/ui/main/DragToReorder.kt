package com.tfassbender.checklist.ui.main

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Reordering of some items in a LazyColumn by dragging a handle. The ids are the items' keys in the LazyColumn, which
 * may contain other items, too. While an item is dragged, [order] has the new order; it is reported when it is dropped.
 */
class DragToReorder(private val listState: LazyListState) {
    /** The order to show during a drag, otherwise null. */
    var order by mutableStateOf<List<String>?>(null)
        private set
    var draggedId by mutableStateOf<String?>(null)
        private set

    private var orderBefore: List<String>? = null

    /** Where the finger holds the top of the dragged item, in the coordinates of the LazyColumn. */
    private var top by mutableFloatStateOf(0f)

    /** How far the dragged item is drawn from its place in the list. */
    fun offset(id: String): Float = if (id == draggedId) visibleItem(id)?.let { top - it.offset } ?: 0f else 0f

    fun start(id: String, currentOrder: List<String>) {
        top = (visibleItem(id) ?: return).offset.toFloat()
        orderBefore = currentOrder
        order = currentOrder
        draggedId = id
    }

    fun dragBy(distance: Float) {
        top += distance
        moveToFinger()
    }

    /** Returns the new order, or null if it is still the old one. */
    fun drop(): List<String>? = order.takeIf { it != orderBefore }.also { cancel() }

    fun cancel() {
        order = null
        draggedId = null
    }

    /** Swaps the dragged item with a neighbour as soon as it covers half of it. */
    private fun moveToFinger() {
        val ids = order ?: return
        val index = ids.indexOf(draggedId)
        val dragged = visibleItem(draggedId) ?: return
        val above = ids.getOrNull(index - 1)?.let(::visibleItem)
        val below = ids.getOrNull(index + 1)?.let(::visibleItem)
        // The positions are those of the last frame. They don't fit to an order that was changed since then, so
        // the next swap waits until they do.
        val target = when {
            above != null && above.index < dragged.index && top < above.middle -> index - 1
            below != null && below.index > dragged.index && top + dragged.size > below.middle -> index + 1
            else -> return
        }
        // otherwise the list would scroll along with its first visible item
        listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        order = ids.toMutableList().apply { add(target, removeAt(index)) }
    }

    /** Scrolls while the dragged item is held at the upper or lower edge. */
    suspend fun scrollAtEdges(edge: Float, maxStep: Float) {
        while (true) {
            withFrameNanos { }
            val dragged = visibleItem(draggedId) ?: continue
            val layout = listState.layoutInfo
            val overTop = top - (layout.viewportStartOffset + edge)
            val overBottom = top + dragged.size - (layout.viewportEndOffset - edge)
            val step = when {
                overTop < 0 -> overTop
                overBottom > 0 -> overBottom
                else -> continue
            }
            listState.scrollBy((step / edge).coerceIn(-1f, 1f) * maxStep)
            moveToFinger()
        }
    }

    private fun visibleItem(id: String?): LazyListItemInfo? = listState.layoutInfo.visibleItemsInfo.find { it.key == id }

    private val LazyListItemInfo.middle get() = offset + size / 2f
}

@Composable
fun rememberDragToReorder(listState: LazyListState): DragToReorder {
    val drag = remember(listState) { DragToReorder(listState) }
    val density = LocalDensity.current
    if (drag.draggedId != null) {
        LaunchedEffect(drag) { with(density) { drag.scrollAtEdges(edge = 48.dp.toPx(), maxStep = 12.dp.toPx()) } }
    }
    return drag
}

/** For the handle of the item [id]. */
@Composable
fun Modifier.dragHandle(drag: DragToReorder, id: String, currentOrder: List<String>, onReorder: (List<String>) -> Unit): Modifier {
    val latestOrder by rememberUpdatedState(currentOrder)
    val latestOnReorder by rememberUpdatedState(onReorder)
    return pointerInput(drag, id) {
        detectDragGestures(
            onDragStart = { drag.start(id, latestOrder) },
            onDrag = { change, amount ->
                change.consume()
                drag.dragBy(amount.y)
            },
            onDragEnd = { drag.drop()?.let { latestOnReorder(it) } },
            onDragCancel = { drag.cancel() },
        )
    }
}
