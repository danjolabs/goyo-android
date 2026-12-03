package com.danjolabs.goyo.feature.tasks

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange

/**
 * Long-press, then drag (no handle; design README "drag in the tree" and "Tasks filter bar").
 *
 * After the long-press every event of that pointer is consumed in the Initial pass, before children and later
 * modifiers see it: the release doesn't also count as a tap, and a scrolling parent doesn't scroll.
 * [onStart] gets the press position and returns false to ignore the gesture (nothing draggable there).
 */
suspend fun PointerInputScope.detectLongPressDrag(
    onStart: (Offset) -> Boolean,
    onDrag: (position: Offset, delta: Offset) -> Unit,
    onEnd: () -> Unit,
    onCancel: () -> Unit = onEnd,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
        if (!onStart(press.position)) return@awaitEachGesture
        press.consume()
        var ended = false
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == press.id } ?: break
                if (!change.pressed) {
                    change.consume()
                    ended = true
                    onEnd()
                    break
                }
                val delta = change.positionChange()
                change.consume()
                if (delta != Offset.Zero) onDrag(change.position, delta)
            }
        } finally {
            if (!ended) onCancel()
        }
    }
}
