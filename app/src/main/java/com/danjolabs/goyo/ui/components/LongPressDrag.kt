package com.danjolabs.goyo.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import com.danjolabs.goyo.lib.Id

/**
 * Long-press, then drag.
 *
 * After the long-press every event of that pointer is consumed in the Initial pass, before children and later
 * modifiers see it: the release doesn't also count as a tap, and a scrolling parent doesn't scroll.
 * [onStart] gets the press position and returns false to ignore the gesture (nothing draggable there).
 * [onRelease] runs after [onEnd] when the finger lets go without having moved past the touch slop: a long-press
 * without a drag, which starts multi-select in Tasks.
 */
suspend fun PointerInputScope.detectLongPressDrag(
    onStart: (Offset) -> Boolean,
    onDrag: (position: Offset, delta: Offset) -> Unit,
    onEnd: () -> Unit,
    onCancel: () -> Unit = onEnd,
    onRelease: () -> Unit = {},
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
        if (!onStart(press.position)) return@awaitEachGesture
        press.consume()
        var ended = false
        var moved = false
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == press.id } ?: break
                if (!change.pressed) {
                    change.consume()
                    ended = true
                    onEnd()
                    if (!moved) onRelease()
                    break
                }
                val delta = change.positionChange()
                if ((change.position - press.position).getDistance() > viewConfiguration.touchSlop) moved = true
                change.consume()
                if (delta != Offset.Zero) onDrag(change.position, delta)
            }
        } finally {
            if (!ended) onCancel()
        }
    }
}

/**
 * Long-press reorder in a LazyColumn. The dragged row follows the finger; when its centre passes over a row with
 * the same drag key, the two swap in the custom order and the list re-lays out around it.
 */
@Stable
class ListDrag(private val list: LazyListState) {
    var key by mutableStateOf<Id?>(null)
        private set
    private var group: String? = null
    private var initialOffset = 0
    private var delta by mutableFloatStateOf(0f)

    private fun info(k: Any?) = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == k }

    /** How far the dragged row is drawn from where the list lays it out. */
    val displacement: Float
        get() = info(key)?.let { initialOffset + delta - it.offset } ?: 0f

    fun start(id: Id, dragGroup: String): Boolean {
        val item = info(id) ?: return false
        key = id
        group = dragGroup
        initialOffset = item.offset
        delta = 0f
        return true
    }

    fun drag(dy: Float, groupOf: (Id) -> String?, onMove: (from: Id, to: Id) -> Unit) {
        delta += dy
        val current = info(key) ?: return
        val middle = current.offset + displacement + current.size / 2f
        val target = list.layoutInfo.visibleItemsInfo.firstOrNull {
            it.key != current.key && it.key is String && middle.toInt() in it.offset..(it.offset + it.size) &&
                groupOf(it.key as Id) == group
        } ?: return
        onMove(current.key as Id, target.key as Id)
    }

    fun end() {
        key = null
        group = null
        delta = 0f
    }
}

/**
 * "Move up" and "Move down" as accessibility actions, for a row that otherwise only moves by long-press and drag:
 * TalkBack, Switch Access and keyboard users get them from the actions menu. [up] and [down] are null at an end.
 */
fun Modifier.moveActions(up: (() -> Unit)?, down: (() -> Unit)?): Modifier = if (up == null && down == null) {
    this
} else {
    semantics {
        customActions = listOfNotNull(
            up?.let {
                CustomAccessibilityAction("Move up") {
                    it()
                    true
                }
            },
            down?.let {
                CustomAccessibilityAction("Move down") {
                    it()
                    true
                }
            },
        )
    }
}

/** The item before and after [id] among [ids] that share its [group] (its drag key), for [moveActions]. */
fun <K> neighbours(ids: List<K>, id: K, group: (K) -> Any?): Pair<K?, K?> {
    val g = group(id)
    val same = ids.filter { group(it) == g }
    val i = same.indexOf(id)
    return same.getOrNull(i - 1) to same.getOrNull(i + 1)
}
