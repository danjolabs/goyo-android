package com.danjolabs.goyo.feature.memos.components

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danjolabs.goyo.data.memos.Memo
import com.danjolabs.goyo.data.memos.MemoField
import com.danjolabs.goyo.data.memos.MemoLine
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Lays the content out as [width] × [height] while it keeps measuring and taking touches
 * at its own size, at least 48 × 48 when the content asks for it. The overflow is centred on the drawn box.
 */
internal fun Modifier.drawnSize(width: Dp? = null, height: Dp? = null) = layout { m, cs ->
    val p = m.measure(
        cs.copy(
            minWidth = if (width != null) 0 else cs.minWidth,
            maxWidth = if (width != null) androidx.compose.ui.unit.Constraints.Infinity else cs.maxWidth,
            minHeight = 0,
            maxHeight = androidx.compose.ui.unit.Constraints.Infinity,
        ),
    )
    val extra = GoyoDimens.targetMin.roundToPx()
    // Content taller than the touch minimum (wrapped text) keeps its extra height.
    val w = width?.roundToPx()?.let { maxOf(it, p.width - (extra - it)) } ?: p.width
    val h = height?.roundToPx()?.let { maxOf(it, p.height - (extra - it)) } ?: p.height
    layout(w, h) { p.place((w - p.width) / 2, (h - p.height) / 2) }
}

/** Copies plain text to the clipboard. */
@Composable
internal fun rememberCopier(): (label: String, text: String) -> Unit {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    return remember(clipboard) {
        { label, text -> scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text))) } }
    }
}

/** Something that shows "Copied" for a moment after it copies. */
@Composable
internal fun rememberFlash(initial: String? = null): FlashState {
    val state = remember { FlashState(initial) }
    LaunchedEffect(state.key) {
        if (state.key != null) {
            delay(2_000)
            state.key = null
        }
    }
    return state
}

internal class FlashState(initial: String?) {
    var key by mutableStateOf(initial)
}

/** Text styles of the memo view, from the canvas CSS. */
internal object MemoType {
    /** `.mdesc p`: 14 with 1.55 leading. */
    val desc @Composable get() = Goyo.type.label.copy(lineHeight = 21.7.sp)

    /** `.mgrp`, `.fcard .fg`: 12 semibold. */
    val group @Composable get() = Goyo.type.caption.copy(fontWeight = FontWeight.SemiBold)

    /** `.fcard .fr .k`: 13. */
    val fieldKey @Composable get() = Goyo.type.rowMeta
}

/**
 * `.btn.ghost.sm` with the copy icon, or `.btn.secondary.sm` "Copied" while [copied]. It draws 26 tall but takes
 * touches over at least 48 × 48, its right edge on the row's padding.
 */
@Composable
internal fun CopyButton(
    copied: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Goyo.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .drawnSize(height = 26.dp)
            .defaultMinSize(GoyoDimens.targetMin, GoyoDimens.targetMin)
            .clickable(
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
                interactionSource = interaction,
                indication = null,
            ),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Row(
            Modifier
                .clip(RoundedCornerShape(GoyoDimens.radius))
                .background(if (copied) c.muted else Color.Transparent)
                .indication(interaction, ripple())
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            GoyoIcon(GoyoIcons.Copy, if (copied) null else contentDescription, size = 16.dp, tint = c.foreground)
            if (copied) Text("Copied", style = Goyo.type.chip, color = c.foreground)
        }
    }
}

/** `.memo-line`: label over value, then its copy button; a 1 px rule closes it. */
@Composable
internal fun FieldLine(pair: MemoField.Pair, copied: Boolean, onCopy: () -> Unit) {
    val c = Goyo.colors
    Row(
        Modifier.fillMaxWidth().padding(
            start = GoyoDimens.gutter,
            end = GoyoDimens.gutter,
            top = 10.dp,
            bottom = 10.dp,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(pair.label, style = Goyo.type.caption, color = c.mutedForeground)
            Text(pair.value, style = Goyo.type.label, color = c.foreground)
        }
        CopyButton(copied, "Copy ${pair.label}", onCopy)
    }
    Hairline()
}

/** `.mgrp`: a group's name as a small label over its fields. */
@Composable
internal fun GroupLabel(name: String) {
    Text(
        name,
        Modifier.fillMaxWidth().padding(start = GoyoDimens.gutter, end = GoyoDimens.gutter, top = 12.dp),
        style = MemoType.group,
        color = Goyo.colors.mutedForeground,
    )
}

/** The fields of a memo, each with its own copy (value only). [copied] is the value showing "Copied". */
@Composable
internal fun MemoFields(fields: List<MemoField>, copied: String?, onCopy: (MemoField.Pair) -> Unit) {
    fields.forEach { f ->
        when (f) {
            is MemoField.Pair -> FieldLine(f, f.value == copied) { onCopy(f) }

            is MemoField.Group -> {
                GroupLabel(f.name)
                f.pairs.forEach { p -> FieldLine(p, p.value == copied) { onCopy(p) } }
            }
        }
    }
}

/** `.mdesc`: text, real checkboxes you can tick (a depth-1 one indented under the one above), and gaps. */
@Composable
internal fun MemoDescription(lines: List<MemoLine>, onToggle: (Int) -> Unit) {
    val c = Goyo.colors
    Column(
        Modifier.fillMaxWidth().padding(start = GoyoDimens.gutter, end = GoyoDimens.gutter, top = 4.dp, bottom = 8.dp),
    ) {
        lines.forEachIndexed { i, l ->
            when (l) {
                is MemoLine.Text -> Text(
                    l.text,
                    Modifier.padding(vertical = 6.dp),
                    style = MemoType.desc,
                    color = c.foreground,
                )

                MemoLine.Gap -> Spacer(Modifier.height(10.dp))

                is MemoLine.Check -> Row(
                    Modifier
                        .padding(start = CHECK_INDENT * l.depth)
                        .fillMaxWidth()
                        .drawnSize(height = 40.dp)
                        .defaultMinSize(minHeight = GoyoDimens.targetMin)
                        .clickable(role = Role.Checkbox, onClickLabel = if (l.done) "Untick" else "Tick") {
                            onToggle(i)
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GoyoIcon(
                        if (l.done) GoyoIcons.Done else GoyoIcons.NotDone,
                        if (l.done) "Done" else "Not done",
                        size = 20.dp,
                        tint = c.foreground,
                    )
                    Text(
                        l.text,
                        Modifier.weight(1f),
                        style = Goyo.type.label,
                        color = if (l.done) c.mutedForeground else c.foreground,
                        textDecoration = if (l.done) TextDecoration.LineThrough else null,
                    )
                }
            }
        }
    }
}

/** A depth-1 checkbox starts under the text of the one above: the box (20) and the gap after it (12). */
private val CHECK_INDENT = 32.dp

/** The first line shown under a memo's title in the list. */
internal val Memo.rowBody: String get() = firstLine
