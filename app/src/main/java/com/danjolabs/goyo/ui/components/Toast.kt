package com.danjolabs.goyo.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import kotlinx.coroutines.delay

/** One toast: a message and an optional action (Undo). */
data class ToastMessage(
    val text: String,
    val actionLabel: String? = "Undo",
    val onAction: (() -> Unit)? = null,
    val durationMillis: Long = 5_000,
    private val key: Long = System.nanoTime(),
)

/**
 * Shows toasts app-wide. Deletion has no Trash: an Undo toast is the only way back (design README Q9),
 * so every destructive action shows one. A new toast replaces the current one.
 */
@Stable
class Toaster {
    var current by mutableStateOf<ToastMessage?>(null)
        private set

    fun show(text: String, onUndo: (() -> Unit)? = null, actionLabel: String = "Undo") {
        current = ToastMessage(text, if (onUndo != null) actionLabel else null, onUndo)
    }

    fun dismiss() {
        current = null
    }
}

val LocalToaster = staticCompositionLocalOf { Toaster() }

/**
 * `.mtoast`: full width with 16 px margins, primary fill, 10 px radius, `--shadow-toast`, 48 dp tall; Undo on the right.
 * Place it at the bottom of a Box; [bottomOffset] is the space it keeps clear (the canvas puts it 16 above the nav).
 */
@Composable
fun BoxScope.ToastHost(toaster: Toaster, bottomOffset: Dp, modifier: Modifier = Modifier) {
    val msg = toaster.current
    LaunchedEffect(msg) {
        if (msg != null) {
            delay(msg.durationMillis)
            if (toaster.current == msg) toaster.dismiss()
        }
    }
    AnimatedVisibility(
        visible = msg != null,
        modifier = modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = bottomOffset),
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
    ) {
        val shown = msg ?: return@AnimatedVisibility
        Toast(shown, onAction = { shown.onAction?.invoke(); toaster.dismiss() })
    }
}

@Composable
fun Toast(msg: ToastMessage, onAction: () -> Unit, modifier: Modifier = Modifier) {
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
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            msg.text, Modifier.weight(1f).padding(vertical = 12.dp), style = Goyo.type.label, color = c.toastFg,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        if (msg.actionLabel != null) {
            Box(
                Modifier.defaultMinSize(minHeight = GoyoDimens.targetMin).clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(msg.actionLabel, style = Goyo.type.button.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = c.toastFg)
            }
        }
    }
}
