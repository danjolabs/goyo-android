package com.danjolabs.goyo.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** An action revealed under a row by a swipe (`.mrow .under`). */
data class SwipeAction(val label: String, val icon: ImageVector, val destructive: Boolean, val onTrigger: () -> Unit)

/**
 * A row that reveals [startAction] when swiped right and [endAction] when swiped
 * left (Delete, destructive fill). Releasing past 128 dp triggers the action;
 * otherwise the row springs back. The actions are also exposed as accessibility actions.
 */
@Composable
fun SwipeRow(
    modifier: Modifier = Modifier,
    startAction: SwipeAction? = null,
    endAction: SwipeAction? = null,
    content: @Composable () -> Unit,
) {
    val c = Goyo.colors
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    val threshold = with(LocalDensity.current) { 128.dp.toPx() }
    Box(
        modifier
            .fillMaxWidth()
            .semantics {
                customActions = listOfNotNull(startAction, endAction).map {
                    CustomAccessibilityAction(it.label) {
                        it.onTrigger()
                        true
                    }
                }
            },
    ) {
        val x = offset.value
        val shown = if (x > 0) {
            startAction
        } else if (x < 0) {
            endAction
        } else {
            null
        }
        if (shown != null) {
            Row(
                Modifier.matchParentSize().background(
                    if (shown.destructive) c.destructiveFill else c.primary,
                ).padding(horizontal = 24.dp),
                horizontalArrangement = if (x > 0) Arrangement.Start else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val fg = if (shown.destructive) c.onDestructive else c.primaryForeground
                GoyoIcon(shown.icon, null, size = 18.dp, tint = fg)
                HGap(GoyoDimens.spaceMd)
                Text(
                    shown.label,
                    style = Goyo.type.button.copy(fontWeight = FontWeight.SemiBold),
                    color = fg,
                )
            }
        }
        Box(
            Modifier
                .offset { IntOffset(x.roundToInt(), 0) }
                .then(if (x != 0f) Modifier.shadow(8.dp) else Modifier)
                .background(c.background)
                .pointerInput(startAction, endAction) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val v = offset.value
                            scope.launch {
                                val action = when {
                                    v >= threshold -> startAction
                                    v <= -threshold -> endAction
                                    else -> null
                                }
                                offset.animateTo(0f, spring())
                                action?.onTrigger?.invoke()
                            }
                        },
                        onDragCancel = { scope.launch { offset.animateTo(0f) } },
                    ) { change, dx ->
                        val next = offset.value + dx
                        val allowed = (next > 0 && startAction != null) || (next < 0 && endAction != null) || next == 0f
                        if (allowed) {
                            change.consume()
                            scope.launch { offset.snapTo(next.coerceIn(-threshold * 1.6f, threshold * 1.6f)) }
                        }
                    }
                },
        ) { content() }
    }
}

/**
 * The list rows' shared swipe: right edits, left deletes (the caller shows the Undo toast). [enabled] false (while
 * selecting or dragging) leaves the row still.
 */
@Composable
fun EditDeleteSwipe(
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    SwipeRow(
        modifier,
        startAction = if (enabled) SwipeAction("Edit", GoyoIcons.Edit, destructive = false, onEdit) else null,
        endAction = if (enabled) SwipeAction("Delete", GoyoIcons.Delete, destructive = true, onDelete) else null,
        content = content,
    )
}

/**
 * `.mrow`: the compact 2 × 2 row the inbox, the memo list and search results share. Line 1 is [title] · ⋮, line 2
 * is [body] · [time]; title and body truncate with "…". The ⋮ draws 20 px but keeps a 48 × 48 target; [menu] is
 * anchored to it and [menuOpen] draws it pressed (`.kebab.on`). No [onMenu]: no ⋮. A 1 px rule closes the row.
 *
 * Multi-select: [picked] non-null puts a checkbox on the left (square, or square-check when picked), hides the ⋮
 * and shades a picked row (`.mrow.picked`). [onLongClick] is how selecting starts.
 *
 * Reorder: [gesture] goes on the row after its click handler, so a long-press drag can swallow the tap (as in
 * `TaskRow`). [lifted] draws the row raised while it is dragged.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CompactRow(
    title: AnnotatedString,
    body: String,
    time: String,
    onClick: () -> Unit,
    onMenu: (() -> Unit)?,
    modifier: Modifier = Modifier,
    menuOpen: Boolean = false,
    selected: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    picked: Boolean? = null,
    onLongClick: (() -> Unit)? = null,
    gesture: Modifier = Modifier,
    lifted: Boolean = false,
    menu: @Composable () -> Unit = {},
) {
    val c = Goyo.colors
    val bg = when {
        picked == true -> c.accent
        selected -> c.rowSelectedBg
        else -> c.background
    }
    Column(modifier.fillMaxWidth().then(if (lifted) Modifier.shadow(12.dp) else Modifier).background(bg)) {
        Row(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = GoyoDimens.rowMinHeight)
                .combinedClickable(onLongClick = onLongClick, onClick = onClick)
                .then(gesture)
                .semantics { if (picked != null) this.selected = picked }
                .padding(start = GoyoDimens.gutter, top = 10.dp, bottom = 10.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (picked != null) {
                GoyoIcon(
                    if (picked) GoyoIcons.Checked else GoyoIcons.Unchecked,
                    null,
                    size = 22.dp,
                    tint = if (picked) c.foreground else c.mutedForeground,
                )
                HGap(GoyoDimens.spaceLg)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(GoyoDimens.spaceXxs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    leading?.invoke()
                    Text(
                        title,
                        style = Goyo.type.rowTitle,
                        color = c.foreground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    body,
                    style = Goyo.type.rowMeta,
                    color = c.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HGap(GoyoDimens.spaceLg)
            Column(horizontalAlignment = Alignment.End) {
                if (onMenu != null && picked == null) {
                    Box {
                        // Lays out 22 tall in the grid but takes touches over 48 × 48.
                        Box(
                            Modifier
                                .layout { m, cs ->
                                    val p = m.measure(
                                        cs.copy(minHeight = 0, maxHeight = GoyoDimens.targetMin.roundToPx()),
                                    )
                                    val h = 22.dp.roundToPx()
                                    layout(p.width, h) { p.place(0, (h - p.height) / 2) }
                                }
                                .size(GoyoDimens.targetMin)
                                .clickable(role = Role.Button, onClick = onMenu),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .size(GoyoDimens.targetMin, if (menuOpen) 36.dp else 22.dp)
                                    .clip(RoundedCornerShape(GoyoDimens.radius))
                                    .background(if (menuOpen) c.muted else Color.Transparent),
                                contentAlignment = Alignment.Center,
                            ) {
                                GoyoIcon(
                                    GoyoIcons.MoreVertical,
                                    "More",
                                    tint = if (menuOpen) c.foreground else c.mutedForeground,
                                )
                            }
                        }
                        menu()
                    }
                }
                Text(
                    time,
                    Modifier.padding(end = 14.dp, top = if (onMenu != null && picked == null) 2.dp else 20.dp),
                    style = Goyo.type.rowTime,
                    color = c.mutedForeground,
                    maxLines = 1,
                )
            }
        }
        Hairline()
    }
}

/** Plain-string overload. */
@Composable
fun CompactRow(
    title: String,
    body: String,
    time: String,
    onClick: () -> Unit,
    onMenu: (() -> Unit)?,
    modifier: Modifier = Modifier,
    menuOpen: Boolean = false,
    selected: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    picked: Boolean? = null,
    onLongClick: (() -> Unit)? = null,
    gesture: Modifier = Modifier,
    lifted: Boolean = false,
    menu: @Composable () -> Unit = {},
) = CompactRow(
    AnnotatedString(
        title,
    ),
    body, time, onClick, onMenu, modifier, menuOpen, selected, leading, picked, onLongClick, gesture, lifted, menu,
)

/**
 * `.tabs.full`: tabs padded 12 above and below as on the canvas (no 48 dp minimum), sharing the full width with a 2 px foreground underline on the selected one and a 1 px rule
 * under the row. Used for the Tasks state tabs.
 */
@Composable
fun GoyoTabs(items: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Goyo.colors
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            items.forEachIndexed { i, label ->
                val on = i == selected
                Box(
                    Modifier
                        .weight(1f)
                        .clickable(role = Role.Tab) { onSelect(i) }
                        .semantics { this.selected = on },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                        style = Goyo.type.button.copy(
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (on) c.foreground else c.mutedForeground,
                        maxLines = 1,
                    )
                    if (on) {
                        Box(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).background(c.foreground),
                        )
                    }
                }
            }
        }
        Hairline()
    }
}

/**
 * `.pager`: position dots. Up to 7 items every dot shows; past 7 a 7-dot window follows the current item and the
 * dots at its edges shrink to 0.7 and 0.45 when more items lie beyond them.
 */
@Composable
fun PagerDots(index: Int, total: Int, modifier: Modifier = Modifier) {
    if (total <= 1) return
    val c = Goyo.colors
    val max = 7
    val start = if (total <= max) 0 else (index - max / 2).coerceIn(0, total - max)
    val end = minOf(total, start + max)
    Row(
        modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceSm, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in start until end) {
            val fromEdge = minOf(
                if (start > 0) i - start else Int.MAX_VALUE,
                if (end < total) end - 1 - i else Int.MAX_VALUE,
            )
            val scale = when (fromEdge) {
                0 -> 0.45f
                1 -> 0.7f
                else -> 1f
            }
            Box(
                Modifier
                    .size(6.dp * scale)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(if (i == index) c.foreground else c.border),
            )
        }
    }
}
