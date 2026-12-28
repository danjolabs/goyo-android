package com.danjolabs.goyo.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** One toast: a message and an optional action (Undo). */
data class ToastMessage(
    val text: String,
    val actionLabel: String? = "Undo",
    val onAction: (() -> Unit)? = null,
    val durationMillis: Long = 5_000,
    /** How many things it says were deleted; 0 when it is about something else. */
    val deleted: Int = 0,
    private val key: Long = System.nanoTime(),
)

/**
 * Shows toasts app-wide. An Undo toast is the quickest way back after a delete,
 * so every destructive action shows one. A new toast replaces the current one, but deletes add up ([deleted]).
 */
@Stable
class Toaster {
    var current by mutableStateOf<ToastMessage?>(null)
        private set

    fun show(text: String, onUndo: (() -> Unit)? = null, actionLabel: String = "Undo") {
        current = ToastMessage(text, if (onUndo != null) actionLabel else null, onUndo)
    }

    /**
     * Says that [count] things were deleted: [text], or "3 deleted" together with those the current toast can still
     * bring back, whose Undo then brings back all of them.
     */
    fun deleted(text: String, count: Int = 1, onUndo: () -> Unit) {
        val before = current?.takeIf { it.deleted > 0 }
        val total = count + (before?.deleted ?: 0)
        current = ToastMessage(
            if (before == null) text else "$total deleted",
            onAction = {
                // The last one first, so each finds things as it left them.
                onUndo()
                before?.onAction?.invoke()
            },
            deleted = total,
        )
    }

    fun dismiss() {
        current = null
    }
}

val LocalToaster = staticCompositionLocalOf { Toaster() }

/**
 * `.mtoast`: full width with 16 px margins, primary fill, 10 px radius, `--shadow-toast`, 48 dp tall; Undo on the right.
 * Place it at the bottom of a Box; [bottomOffset] is the space it keeps clear above the system navigation bar. It also stays clear of the keyboard.
 * Swiping it up or down dismisses it (without undoing); it doesn't time out while a finger is on it.
 */
@Composable
fun BoxScope.ToastHost(toaster: Toaster, bottomOffset: Dp, modifier: Modifier = Modifier) {
    val msg = toaster.current
    // How far the toast is dragged up (−) or down (+), in px; a new toast starts in place.
    var drag by remember(msg) { mutableFloatStateOf(0f) }
    var held by remember(msg) { mutableStateOf(false) }
    // The system's recommended timeout: longer when the user asked for more time (Accessibility → Time to take
    // action), which TalkBack users often do. Undo is a control, so it counts as one.
    val a11y = LocalAccessibilityManager.current
    LaunchedEffect(msg) {
        if (msg != null) {
            val timeout = a11y?.calculateRecommendedTimeoutMillis(
                msg.durationMillis,
                containsIcons = false,
                containsText = true,
                containsControls = msg.onAction != null,
            ) ?: msg.durationMillis
            delay(timeout)
            snapshotFlow { held }.first { !it } // not while a finger is on it
            if (toaster.current == msg) toaster.dismiss()
        }
    }
    val density = LocalDensity.current
    // [bottomOffset] is measured from the top of the system navigation bar (gesture or 3-button), and the toast
    // stays above the keyboard when one is up.
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val bottom = maxOf(bottomOffset + navBottom, imeBottom + 16.dp)
    val dismissAt = with(density) { SWIPE_DISMISS.toPx() }
    val flyTo = with(density) { SWIPE_FLY.toPx() }
    val flingAt = with(density) { SWIPE_FLING.toPx() }
    AnimatedVisibility(
        visible = msg != null,
        modifier = modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = bottom),
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
    ) {
        val shown = msg ?: return@AnimatedVisibility
        val dismiss = { if (toaster.current == shown) toaster.dismiss() }
        Toast(
            shown,
            onAction = {
                shown.onAction?.invoke()
                toaster.dismiss()
            },
            onDismiss = dismiss,
            modifier = Modifier
                .graphicsLayer {
                    translationY = drag
                    alpha = 1f - (abs(drag) / flyTo).coerceIn(0f, 1f)
                }
                // Swiped up or down far enough (or flicked), it flies off that way and goes; else it springs back.
                .draggable(
                    rememberDraggableState { drag += it },
                    Orientation.Vertical,
                    onDragStarted = { held = true },
                    onDragStopped = { velocity ->
                        held = false
                        val away = abs(drag) > dismissAt || abs(velocity) > flingAt
                        val direction = sign(if (drag != 0f) drag else velocity)
                        animate(drag, if (away) direction * flyTo else 0f, velocity) { v, _ -> drag = v }
                        if (away) dismiss()
                    },
                ),
        )
    }
}

/** How far a toast is swiped before letting go dismisses it. */
private val SWIPE_DISMISS = 24.dp

/** How far a dismissed toast flies off (it is gone by then). */
private val SWIPE_FLY = 96.dp

/** A flick faster than this (per second) dismisses a toast however short. */
private val SWIPE_FLING = 400.dp

@Composable
fun Toast(msg: ToastMessage, onAction: () -> Unit, modifier: Modifier = Modifier, onDismiss: (() -> Unit)? = null) {
    val c = Goyo.colors
    val shape = RoundedCornerShape(GoyoDimens.radius)
    Row(
        modifier
            .fillMaxWidth()
            .shadow(12.dp, shape, ambientColor = c.overlay, spotColor = c.overlay)
            .clip(shape)
            .background(c.toastBg)
            .defaultMinSize(minHeight = GoyoDimens.targetMin)
            .padding(start = 16.dp, end = 8.dp)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                // The swipe, for a screen reader.
                if (onDismiss != null) {
                    customActions = listOf(
                        CustomAccessibilityAction("Dismiss") {
                            onDismiss()
                            true
                        },
                    )
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            msg.text,
            Modifier.weight(1f).padding(vertical = 12.dp),
            style = Goyo.type.label,
            color = c.toastFg,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (msg.actionLabel != null) {
            Box(
                Modifier.defaultMinSize(
                    minHeight = GoyoDimens.targetMin,
                ).clickable(
                    interactionSource = null,
                    indication = ripple(color = c.toastFg),
                    role = Role.Button,
                    onClick = onAction,
                )
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    msg.actionLabel,
                    style = Goyo.type.button.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                    color = c.toastFg,
                )
            }
        }
    }
}
