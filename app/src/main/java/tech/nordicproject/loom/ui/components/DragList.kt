package tech.nordicproject.loom.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import tech.nordicproject.loom.ui.theme.LoomColors

/** Key of a row that can be moved, made of its place in the list. */
data class RowKey(val index: Int, val id: String) : java.io.Serializable

/**
 * A row being dragged by its handle. The list itself does not change before the drop: the other rows
 * only make room, and a copy of the row follows the finger.
 */
@Stable
class DragList(private val list: LazyListState, private val scope: CoroutineScope) {
    /** Row in hand, or -1. */
    var from by mutableIntStateOf(-1)
        private set
    /** Where it would land. */
    var to by mutableIntStateOf(-1)
        private set
    /** Top of the copy, in the list. */
    var top by mutableFloatStateOf(0f)
        private set
    /** Height of the row in hand, with what comes under it. */
    var height by mutableIntStateOf(0)
        private set
    var held by mutableStateOf(false)
        private set
    private var settling: Job? = null

    val active: Boolean get() = from >= 0

    private fun rows(): List<LazyListItemInfo> = list.layoutInfo.visibleItemsInfo.filter { it.key is RowKey }

    private fun index(row: LazyListItemInfo) = (row.key as RowKey).index

    fun start(index: Int) {
        if (active) return
        val row = rows().firstOrNull { index(it) == index } ?: return
        settling?.cancel()
        height = row.size
        top = row.offset.toFloat()
        to = index
        from = index
        held = true
    }

    /** True when the landing place changed. */
    fun moveBy(dy: Float): Boolean {
        top += dy
        return aim()
    }

    private fun aim(): Boolean {
        val rows = rows()
        if (!active || rows.isEmpty()) return false
        val middle = top + height / 2f
        val over = rows.lastOrNull { it.offset <= middle } ?: rows.first()
        if (index(over) == to) return false
        to = index(over)
        return true
    }

    /** Near the edges, brings the rest of the list into view. */
    suspend fun scrollNearEdges(bottomCover: Float, edge: Float) {
        while (held) {
            withFrameNanos { }
            val above = edge - top
            val below = top + height - (list.layoutInfo.viewportSize.height - bottomCover - edge * 0.4f)
            val speed = ((below.coerceIn(0f, edge) - above.coerceIn(0f, edge)) * 0.14f)
            if (speed != 0f) {
                list.scrollBy(speed)
                aim()
            }
        }
    }

    /** Slides the row into its place, then hands over the move. */
    fun drop(onMove: (from: Int, to: Int) -> Unit) {
        if (!held) return
        held = false
        settling = scope.launch {
            val spot = rows().firstOrNull { index(it) == to }
            if (spot != null) {
                val goal = if (to > from) spot.offset + spot.size - height else spot.offset
                animate(top, goal.toFloat(), animationSpec = tween(140)) { value, _ -> top = value }
            }
            val (a, b) = from to to
            if (a != b) onMove(a, b) else clear()
        }
    }

    fun clear() {
        held = false
        from = -1
        to = -1
    }

    /** How far row [index] steps aside. */
    fun shift(index: Int): Float = when {
        !active -> 0f
        index in (from + 1)..to -> -height.toFloat()
        index in to until from -> height.toFloat()
        else -> 0f
    }
}

/**
 * For the parent of the list: follows the finger once a handle was touched, even after the row it
 * started on has scrolled away.
 */
fun Modifier.dragArea(drag: DragList, onStep: () -> Unit, onMove: (from: Int, to: Int) -> Unit): Modifier =
    pointerInput(drag) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (!drag.held) return@awaitEachGesture
            var y = down.position.y
            try {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (change.changedToUpIgnoreConsumed()) break
                    if (drag.moveBy(change.position.y - y)) onStep()
                    y = change.position.y
                }
            } finally {
                drag.drop(onMove)
            }
        }
    }

@Composable
fun DragHandle(title: String, onGrab: () -> Unit, onStep: ((by: Int) -> Unit)?, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(width = 36.dp, height = 48.dp)
            .pointerInput(onGrab) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    onGrab()
                }
            }
            .semantics {
                contentDescription = "Move $title"
                if (onStep != null) {
                    customActions = listOf(
                        CustomAccessibilityAction("Move up") { onStep(-1); true },
                        CustomAccessibilityAction("Move down") { onStep(1); true },
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.DragHandle, null, tint = LoomColors.TextMuted, modifier = Modifier.size(21.dp))
    }
}
