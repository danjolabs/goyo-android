package com.danjolabs.goyo.feature.tasks.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.areas.Area
import com.danjolabs.goyo.ui.components.AreaDot
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.HGap
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/** One part of a task row's second line. [late] is `.mtask .late` (destructive, medium). */
data class MetaPart(val text: String, val late: Boolean = false)

/** `.mtask` variants: open (○, muted), done (✓ in foreground, muted title), archived (archive icon, muted title). */
enum class TaskRowKind { Open, Done, Archived }

/**
 * `.mtask`: check · title over area dot + area · meta, with an optional [end] (done time, Restore).
 * Min height 64; the check keeps a 48 dp target. [gesture] goes on the row after its click handler, so a
 * long-press drag can swallow the tap. [lifted] draws the row raised while it is dragged.
 *
 * Multi-select: [picked] non-null swaps the check for a checkbox (square, or square-check when picked) and
 * shades a picked row; [onLongClick] starts selecting on rows without a long-press drag.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TaskRow(
    title: String,
    area: Area?,
    meta: List<MetaPart>,
    kind: TaskRowKind,
    onClick: () -> Unit,
    onCheck: (() -> Unit)?,
    modifier: Modifier = Modifier,
    gesture: Modifier = Modifier,
    lifted: Boolean = false,
    picked: Boolean? = null,
    onLongClick: (() -> Unit)? = null,
    end: (@Composable () -> Unit)? = null,
) {
    val c = Goyo.colors
    Column(
        modifier
            .fillMaxWidth()
            .then(if (lifted) Modifier.shadow(12.dp) else Modifier)
            .background(if (picked == true) c.accent else c.background),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = GoyoDimens.rowMinHeight)
                .combinedClickable(onLongClick = onLongClick, onClick = onClick)
                .then(gesture)
                // The 48 dp check box starts 2 dp in, so its 22 dp icon sits near the canvas's 16 dp gutter.
                .padding(start = 2.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val icon = when {
                picked == true -> GoyoIcons.Checked

                picked == false -> GoyoIcons.Unchecked

                else -> when (kind) {
                    TaskRowKind.Open -> GoyoIcons.NotDone
                    TaskRowKind.Done -> GoyoIcons.Done
                    TaskRowKind.Archived -> GoyoIcons.Archive
                }
            }
            val label = if (picked != null) {
                (if (picked) "Unselect" else "Select")
            } else {
                when (kind) {
                    TaskRowKind.Open -> "Complete"
                    TaskRowKind.Done -> "Mark as not done"
                    TaskRowKind.Archived -> null
                }
            }
            Box(
                Modifier
                    .size(GoyoDimens.targetMin)
                    .then(
                        if (onCheck != null) {
                            Modifier.clickable(role = Role.Checkbox, onClickLabel = label, onClick = onCheck)
                                // TalkBack says checked or not checked (picked, in multi-select).
                                .semantics { toggleableState = ToggleableState(picked ?: (kind == TaskRowKind.Done)) }
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                val strong = if (picked != null) picked else kind == TaskRowKind.Done
                GoyoIcon(icon, label, size = 22.dp, tint = if (strong) c.foreground else c.mutedForeground)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = Goyo.type.rowTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (kind == TaskRowKind.Open) c.foreground else c.mutedForeground,
                )
                MetaLine(area, meta)
            }
            if (end != null && picked == null) {
                HGap(12.dp)
                end()
            }
        }
        Hairline()
    }
}

/** `.mtask .m`: area dot + name, then each part after a "·". */
@Composable
private fun MetaLine(area: Area?, meta: List<MetaPart>) {
    val c = Goyo.colors
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (area != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                AreaDot(area.color)
                Text(area.name, style = Goyo.type.rowMeta, color = c.mutedForeground, maxLines = 1)
            }
        }
        meta.forEachIndexed { i, part ->
            if (i > 0 || area != null) Text("·", style = Goyo.type.rowMeta, color = c.mutedForeground)
            Text(
                part.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = if (part.late) Goyo.type.rowMeta.copy(fontWeight = FontWeight.Medium) else Goyo.type.rowMeta,
                color = if (part.late) c.destructive else c.mutedForeground,
            )
        }
    }
}

/** The done time at a Done row's end (`.mtask .end`). */
@Composable
fun RowEndTime(text: String) {
    Text(text, style = Goyo.type.rowTime, color = Goyo.colors.mutedForeground)
}

/** `.mpill`: a 32 tall outlined pill (Restore) inside a 48 dp target. */
@Composable
fun PillButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val c = Goyo.colors
    Box(
        Modifier.height(GoyoDimens.targetMin).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .height(32.dp)
                .clip(CircleShape)
                .border(1.dp, c.border, CircleShape)
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GoyoIcon(icon, null, size = 16.dp, tint = c.foreground)
            Text(text, style = Goyo.type.chip, color = c.foreground)
        }
    }
}
