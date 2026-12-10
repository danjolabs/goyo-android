package com.danjolabs.goyo.feature.memos

import androidx.compose.runtime.saveable.rememberSaveable
import com.danjolabs.goyo.ui.components.DiscardChangesDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.danjolabs.goyo.data.model.Memo
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoTextField
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.KeyboardBar
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import kotlin.math.roundToInt

/**
 * The memo editor (`04-mobile-memo-page-c` … `-f`, `memoEditor`): ← Edit, the title, the fields card, and the
 * description edited as rendered text. Cancel and Save sit above the keyboard with the ☑ tool on the left. Save
 * waits for a change; ← and Back with changes ask "Discard changes?"; the draft survives rotation.
 */
@Composable
internal fun MemoEditorScreen(
    memo: Memo,
    onCancel: () -> Unit,
    onSave: (Memo) -> Unit,
    /** A memo that isn't saved yet (Move to → Memo): Save works without a change. */
    isNew: Boolean = false,
    state: MemoEditorState = rememberSaveable(memo.id, saver = MemoEditorState.Saver) { MemoEditorState(memo) },
) {
    // ← and Back ask before throwing changes away; Cancel is the explicit way to.
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val leave = { if (state.changed) confirmDiscard = true else onCancel() }
    BackHandler(onBack = leave)
    if (confirmDiscard) DiscardChangesDialog(onDiscard = { confirmDiscard = false; onCancel() }, onKeepEditing = { confirmDiscard = false })
    PageScaffold(
        header = { BackHeader(leave, title = "Edit") },
        bottomBar = {
            KeyboardBar(
                onCancel = onCancel,
                onConfirm = { onSave(state.toMemo()) },
                confirmLabel = "Save",
                confirmEnabled = isNew || state.changed,
                leading = { ChecklistTool(state.checkOn, state::toggleCheckLine) },
            )
        },
        toastOffset = 88.dp,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val viewport = maxHeight
            var descTop by remember { mutableFloatStateOf(0f) }
            val density = LocalDensity.current
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GoyoTextField(
                    state.title, { state.title = it },
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp)
                        .onFocusChanged { if (it.isFocused) state.focusedLine = null },
                    placeholder = "Title",
                    maxLength = com.danjolabs.goyo.data.model.TITLE_MAX_LENGTH,
                    textStyle = Goyo.type.detailTitle.copy(fontSize = 19.sp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                FieldsCard(state)
                val min = with(density) { (viewport - descTop.toDp() - 12.dp) }.coerceAtLeast(96.dp)
                DescriptionEditor(
                    state,
                    Modifier.heightIn(min = min).onGloballyPositioned { descTop = it.positionInParent().y },
                )
            }
        }
    }
}

/** `.kbar .tool`: the ☑ that turns the current line into a checkbox line and back; shaded while it is one. */
@Composable
private fun ChecklistTool(on: Boolean, onClick: () -> Unit) {
    val c = Goyo.colors
    Box(
        Modifier
            .size(GoyoDimens.targetMin)
            .clip(RoundedCornerShape(GoyoDimens.radius))
            .background(if (on) c.muted else c.background)
            .clickable(role = Role.Switch, onClickLabel = "Checklist", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { GoyoIcon(GoyoIcons.Tasks, "Checklist", tint = c.foreground) }
}

/** Requests focus when the editor asks for [key], and reports focus changes. */
@Composable
private fun Modifier.focusFor(state: MemoEditorState, key: Long, onFocus: (Boolean) -> Unit = {}): Modifier {
    val requester = remember { FocusRequester() }
    val target = state.focusTarget
    LaunchedEffect(target) {
        if (target?.key == key) {
            requester.requestFocus()
            state.focusTarget = null
        }
    }
    return focusRequester(requester).onFocusChanged { onFocus(it.isFocused) }
}

/** A borderless one-line input with a muted placeholder. */
@Composable
private fun PlainField(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier,
    style: TextStyle,
    placeholder: String,
) {
    val c = Goyo.colors
    BasicTextField(
        value, onChange, modifier,
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(c.foreground),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = style.copy(color = c.mutedForeground), maxLines = 1)
                inner()
            }
        },
    )
}

/**
 * Long-press, then drag. Detected on the initial pass so it wins over the text fields inside the row; a tap or a
 * scroll before the long-press timeout is left alone.
 */
private fun Modifier.longPressDrag(
    key: Any,
    onStart: (Offset) -> Unit,
    onDrag: (Float) -> Unit,
    onEnd: () -> Unit,
): Modifier = pointerInput(key) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var released = false
        val early = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) { released = true; break }
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
            }
            true
        }
        if (early != null || released) return@awaitEachGesture
        onStart(down.position)
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            onDrag(change.positionChange().y)
            change.consume()
        }
        onEnd()
    }
}

/**
 * `.fcard`: label · value · ✕ rows; a group is a shaded name row (✕ ungroups) with its fields indented and
 * "+ Add field to …" inside; + Add field and + Add group close the card.
 *
 * Long-press a field to drag it anywhere: between top-level fields, into a group at any position, out of a group,
 * or onto "+ Add group" to make a new group with it. Long-press a group's name row to move the whole group.
 * A line shows where it lands.
 */
@Composable
private fun FieldsCard(state: MemoEditorState) {
    val c = Goyo.colors
    val shape = RoundedCornerShape(GoyoDimens.radiusLg)
    var card by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val rows = remember { mutableMapOf<String, LayoutCoordinates>() }
    var addGroupRow by remember { mutableStateOf<LayoutCoordinates?>(null) }

    fun span(lc: LayoutCoordinates?): ClosedFloatingPointRange<Float>? {
        val cc = card ?: return null
        if (lc == null || !lc.isAttached || !cc.isAttached) return null
        val top = cc.localPositionOf(lc, Offset.Zero).y
        return top..(top + lc.size.height)
    }

    fun targetAt(item: Any, y: Float): DropAt =
        state.dropAt(y, forGroup = item is EditEntry.Group, span = { span(rows[it]) }, addGroup = span(addGroupRow))

    fun dragModifier(id: String, item: Any): Modifier = Modifier
        .onGloballyPositioned { rows[id] = it }
        .longPressDrag(
            id,
            onStart = { at ->
                val cc = card ?: return@longPressDrag
                val rc = rows[id] ?: return@longPressDrag
                val y = cc.localPositionOf(rc, at).y
                state.drag = EditDrag(item, y, targetAt(item, y))
            },
            onDrag = { dy -> state.drag?.let { d -> state.drag = EditDrag(d.item, d.y + dy, targetAt(d.item, d.y + dy)) } },
            onEnd = {
                val d = state.drag
                state.drag = null
                val t = d?.target
                when {
                    t == null -> Unit
                    d.field != null -> state.move(d.field!!, t)
                    d.group != null && t is DropAt.Top -> state.move(d.group!!, t)
                }
            },
        )

    val drag = state.drag
    val target = drag?.target

    Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .border(1.dp, c.border, shape)
                .onGloballyPositioned { card = it },
        ) {
            state.entries.forEachIndexed { i, e ->
                key(e.key) {
                    if (target == DropAt.Top(i)) DropLine()
                    when (e) {
                        is EditEntry.Single -> FieldRow(state, e.field, sub = false, dragModifier("f${e.key}", e.field))
                        is EditEntry.Group -> Column(Modifier.alpha(if (drag?.item === e) 0.35f else 1f)) {
                            GroupRow(state, e, dragModifier("g${e.key}", e))
                            e.fields.forEachIndexed { j, f ->
                                key(f.key) {
                                    if (target == DropAt.InGroup(e, j)) DropLine(sub = true)
                                    FieldRow(state, f, sub = true, dragModifier("f${f.key}", f))
                                }
                            }
                            if (target == DropAt.InGroup(e, e.fields.size)) DropLine(sub = true)
                            AddRow(
                                GoyoIcons.Add, "Add field to ${e.name.ifBlank { "group" }}",
                                Modifier.onGloballyPositioned { rows["a${e.key}"] = it }, sub = true,
                            ) { state.addField(e) }
                            Hairline()
                        }
                    }
                }
            }
            if (target == DropAt.Top(state.entries.size)) DropLine()
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                AddRow(GoyoIcons.Add, "Add field", Modifier.weight(1f)) { state.addField() }
                AddRowDivider()
                AddRow(
                    GoyoIcons.AddGroup, "Add group",
                    Modifier
                        .weight(1f)
                        .onGloballyPositioned { addGroupRow = it }
                        .then(if (target == DropAt.NewGroup) Modifier.background(c.rowSelectedBg) else Modifier),
                    highlighted = target == DropAt.NewGroup,
                ) { state.addGroup() }
            }
        }
        if (drag != null) {
            // Under the finger; over "+ Add group" it rides above the finger so the highlighted row stays visible.
            val above = if (target == DropAt.NewGroup) 76.dp else 20.dp
            val lift = with(LocalDensity.current) { (drag.y - above.toPx()).roundToInt() }
            val label = drag.field?.label ?: drag.group?.name?.ifBlank { "Group" }.orEmpty()
            val value = drag.field?.value ?: drag.group?.let { "${it.fields.size} fields" }.orEmpty()
            Lift(label, value, Modifier.offset { IntOffset(0, lift) }.padding(horizontal = 8.dp))
        }
    }
}

/** Where the dragged field or group lands: a 2 dp line in `--foreground` that takes no height. */
@Composable
private fun DropLine(sub: Boolean = false) {
    val color = Goyo.colors.foreground
    Box(
        Modifier
            .fillMaxWidth()
            .height(0.dp)
            .zIndex(1f)
            .drawBehind {
                val h = 2.dp.toPx()
                val start = (if (sub) 28.dp else 8.dp).toPx()
                drawRoundRect(color, topLeft = Offset(start, -h / 2), size = Size(size.width - start - 8.dp.toPx(), h), cornerRadius = CornerRadius(h / 2))
            },
    )
}

@Composable
private fun AddRowDivider() {
    Box(Modifier.width(1.dp).fillMaxHeight().background(Goyo.colors.border))
}

/** `.fr`: label (96, or 82 in a group) · value · ✕. */
@Composable
private fun FieldRow(state: MemoEditorState, f: EditField, sub: Boolean, modifier: Modifier) {
    val c = Goyo.colors
    val dragging = state.drag?.item === f
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = GoyoDimens.targetMin)
            .alpha(if (dragging) 0.35f else 1f)
            .padding(start = if (sub) 28.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlainField(
            f.label, { f.label = it },
            Modifier.width(if (sub) 82.dp else 96.dp).padding(end = 8.dp).focusFor(state, f.key) { if (it) state.focusedLine = null },
            MemoType.fieldKey.copy(color = c.mutedForeground), "Label",
        )
        PlainField(
            f.value, { f.value = it },
            Modifier.weight(1f).onFocusChanged { if (it.isFocused) state.focusedLine = null },
            Goyo.type.label.copy(color = c.foreground), "Value",
        )
        Box(
            Modifier
                .drawnSize(width = 40.dp)
                .size(GoyoDimens.targetMin)
                .clickable(role = Role.Button, onClickLabel = "Remove ${f.label}") { state.remove(f) },
            contentAlignment = Alignment.Center,
        ) { GoyoIcon(GoyoIcons.Close, "Remove ${f.label.ifBlank { "field" }}", size = 16.dp, tint = c.mutedForeground) }
    }
    Hairline()
}

/** `.fg`: a group's shaded name row. The name is editable (`.fg.new` look while focused); ✕ ungroups; long-press moves the group. */
@Composable
private fun GroupRow(state: MemoEditorState, g: EditEntry.Group, modifier: Modifier = Modifier) {
    val c = Goyo.colors
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier.fillMaxWidth().height(40.dp).background(c.muted).padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlainField(
            g.name, { g.name = it },
            Modifier.weight(1f).focusFor(state, g.key) { focused = it; if (it) state.focusedLine = null },
            if (focused) Goyo.type.label.copy(color = c.foreground) else MemoType.group.copy(color = c.mutedForeground),
            "Group name",
        )
        Box(
            Modifier
                .drawnSize(width = 40.dp, height = 40.dp)
                .size(GoyoDimens.targetMin)
                .clickable(role = Role.Button, onClickLabel = "Ungroup") { state.ungroup(g) },
            contentAlignment = Alignment.Center,
        ) { GoyoIcon(GoyoIcons.Close, "Ungroup ${g.name}", size = 16.dp, tint = c.mutedForeground) }
    }
    Hairline()
}

/** `.add`: "+ Add field" / "+ Add group" at the bottom, or the smaller "+ Add field to …" in a group ([sub]). */
@Composable
private fun AddRow(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    sub: Boolean = false,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    val c = Goyo.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = if (sub) 44.dp else GoyoDimens.targetMin) // `.fcard .add.sub` is 44
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = if (sub) 28.dp else 14.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val tint = if (highlighted) c.foreground else c.mutedForeground
        GoyoIcon(icon, null, size = if (sub) 14.dp else 16.dp, tint = tint)
        Text(label, style = if (sub) Goyo.type.rowMeta else Goyo.type.label, color = tint, maxLines = 1)
    }
}

/** `.lift`: the field (or group) being dragged, raised and tilted, under the finger. */
@Composable
private fun Lift(label: String, value: String, modifier: Modifier = Modifier) {
    val c = Goyo.colors
    val shape = RoundedCornerShape(GoyoDimens.radius)
    Row(
        modifier
            .fillMaxWidth()
            .rotate(-1.5f)
            .shadow(14.dp, shape)
            .background(c.card, shape)
            .border(1.dp, c.border, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.width(82.dp), style = MemoType.fieldKey, color = c.mutedForeground, maxLines = 1)
        Text(value, style = Goyo.type.label, color = c.foreground, maxLines = 1)
    }
}

/**
 * `.dedit`: the description as rendered text in a box with a 1.5 px foreground border. Text lines, checkbox lines
 * (tap the circle to tick) and gaps (an empty line). Enter starts a new line; Backspace at a line's start turns a
 * checkbox back into text, or joins the line to the one above.
 */
@Composable
private fun DescriptionEditor(state: MemoEditorState, modifier: Modifier) {
    val c = Goyo.colors
    val shape = RoundedCornerShape(GoyoDimens.radiusLg)
    Column(
        modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .border(1.5.dp, c.foreground, shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                state.lines.lastOrNull()?.let { state.focusTarget = FocusTarget(it.key, it.value.text.length) }
            }
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        val only = state.lines.singleOrNull()
        state.lines.forEach { line ->
            key(line.key) { LineEditor(state, line, placeholder = line === only && !line.check) }
        }
    }
}

@Composable
private fun LineEditor(state: MemoEditorState, line: EditLine, placeholder: Boolean) {
    val c = Goyo.colors
    val focused = state.focusedLine == line.key
    val gap = !line.check && line.value.text.isEmpty() && !focused && !placeholder
    val latest by rememberUpdatedState(line)
    val requester = remember { FocusRequester() }
    val target = state.focusTarget
    LaunchedEffect(target) {
        if (target?.key == line.key) {
            line.value = line.value.copy(selection = TextRange(target.caret.coerceIn(0, line.value.text.length)))
            requester.requestFocus()
            state.focusTarget = null
        }
    }
    val style = MemoType.desc.copy(
        color = if (line.check && line.done) c.mutedForeground else c.foreground,
        textDecoration = if (line.check && line.done) TextDecoration.LineThrough else null,
    )
    Row(
        Modifier.fillMaxWidth().then(if (line.check) Modifier.heightIn(min = 36.dp) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (line.check) {
            Box(
                Modifier
                    .drawnSize(width = 20.dp, height = 20.dp)
                    .size(GoyoDimens.targetMin)
                    .clickable(role = Role.Checkbox, onClickLabel = if (line.done) "Untick" else "Tick") { line.done = !line.done },
                contentAlignment = Alignment.Center,
            ) { GoyoIcon(if (line.done) GoyoIcons.Done else GoyoIcons.NotDone, if (line.done) "Done" else "Not done", size = 20.dp, tint = c.foreground) }
        }
        BasicTextField(
            value = line.value,
            onValueChange = { state.onLineChange(latest, it) },
            modifier = Modifier
                .weight(1f)
                .then(
                    when {
                        gap -> Modifier.height(10.dp)
                        line.check -> Modifier
                        else -> Modifier.padding(vertical = 6.dp)
                    },
                )
                .focusRequester(requester)
                .onFocusChanged {
                    if (it.isFocused) state.focusedLine = line.key
                    else if (state.focusedLine == line.key) state.focusedLine = null
                }
                .onPreviewKeyEvent { e ->
                    e.type == KeyEventType.KeyDown && e.key == Key.Backspace &&
                        line.value.selection.collapsed && line.value.selection.start == 0 &&
                        state.onBackspaceAtStart(latest)
                },
            textStyle = style,
            cursorBrush = SolidColor(c.foreground),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            decorationBox = { inner ->
                Box {
                    if (placeholder && line.value.text.isEmpty()) Text("Description", style = style.copy(color = c.mutedForeground))
                    inner()
                }
            },
        )
    }
}
