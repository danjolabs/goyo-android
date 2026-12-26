package com.danjolabs.goyo.feature.tasks.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.tasks.Subtask
import com.danjolabs.goyo.data.tasks.Task
import com.danjolabs.goyo.feature.tasks.logic.Drop
import com.danjolabs.goyo.feature.tasks.logic.Sequences
import com.danjolabs.goyo.feature.tasks.logic.TaskLists
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoIconButton
import com.danjolabs.goyo.ui.components.InlineAddState
import com.danjolabs.goyo.ui.components.InlineEditField
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.detectLongPressDrag
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import kotlin.math.roundToInt

/** State of a drag in the tree: which subtask is lifted, where the finger is, and where it would land. */
@Stable
private class TreeDrag {
    var id by mutableStateOf<Id?>(null)
    var y by mutableFloatStateOf(0f)
    var grab = 0f
    var target by mutableStateOf<Pair<Id, Drop>?>(null)
}

@Composable
internal fun TreeBody(
    task: Task,
    selected: Id?,
    onSelect: (Id?) -> Unit,
    /** Edits the [selected] subtask's title in its row. */
    rename: InlineAddState,
    top: @Composable () -> Unit,
    addRow: @Composable () -> Unit,
) {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    val haptics = LocalHapticFeedback.current
    val drag = remember { TreeDrag() }
    val rows = remember { HashMap<Id, LayoutCoordinates>() }
    var slot by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var slotTop by remember { mutableFloatStateOf(0f) }
    var body by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val current by rememberUpdatedState(task)

    // The tree's ids rather than the layout, which can still name deleted subtasks.
    val before = task.tree.ids()
    val byId = task.subtasks.associateBy { it.id }
    val dragId = drag.id
    val target = drag.target
    val preview = if (dragId != null && target != null) {
        Sequences.move(
            before,
            dragId,
            target.first,
            target.second,
        )
    } else {
        before
    }
    val beforeLinks = Sequences.links(before)

    fun rectOf(c: LayoutCoordinates) = body?.takeIf { it.isAttached && c.isAttached }?.localBoundingBoxOf(c)

    /** Drops subtask [id] on [onto] in [zone] (a drag, or a TalkBack action), with an Undo toast when sequences change. */
    fun move(id: Id, onto: Id, zone: Drop) {
        val task0 = current
        val old = task0.tree.ids()
        val new = Sequences.move(old, id, onto, zone)
        if (new == old) return
        val undo = store.tasks.setLayout(task0.id, new)
        if (Sequences.sequencesChanged(old, new)) {
            val title = task0.subtasks.firstOrNull { it.id == id }?.title.orEmpty()
            val other = task0.subtasks.firstOrNull { it.id == onto }?.title.orEmpty()
            val msg = when {
                zone == Drop.Then -> "$title now follows $other"
                zone == Drop.Before -> "$title now comes before $other"
                Sequences.leaves(old, new, id) -> "$title left the sequence"
                else -> "Sequence changed"
            }
            toaster.show(msg, undo)
        }
    }

    // The tree in order, for the TalkBack actions on each row.
    val order = before.flatten()

    // The lifted card is placed in the subtasks' own coordinates, so they get a box of their own under [top].
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = GoyoDimens.pageEnd)) {
        top()
        Box(Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { body = it }
                    .pointerInput(Unit) {
                        detectLongPressDrag(
                            onStart = { pos ->
                                if (rename.editing) return@detectLongPressDrag false
                                val hit = rows.entries.firstOrNull { (_, c) ->
                                    rectOf(c)?.let { pos.y in it.top..it.bottom } == true
                                }
                                    ?: return@detectLongPressDrag false
                                val r = rectOf(hit.value)!!
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                drag.id = hit.key
                                drag.grab = pos.y - r.top
                                slotTop = r.top
                                drag.y = pos.y
                                drag.target = null
                                true
                            },
                            onDrag = { pos, _ ->
                                drag.y = pos.y
                                val s = slot?.let { rectOf(it) }
                                if (s != null && pos.y in s.top..s.bottom) return@detectLongPressDrag
                                val id = drag.id ?: return@detectLongPressDrag
                                val hit = rows.entries.firstOrNull { (k, c) ->
                                    k != id && rectOf(c)?.let { pos.y in it.top..it.bottom } == true
                                }
                                    ?: return@detectLongPressDrag
                                val r = rectOf(hit.value)!!
                                val middle = pos.x in (r.left + r.width / 3)..(r.left + r.width * 2 / 3)
                                val zone = when {
                                    pos.y < r.center.y -> if (middle) Drop.Before else Drop.Above
                                    else -> if (middle) Drop.Then else Drop.Below
                                }
                                drag.target = hit.key to zone
                            },
                            onEnd = {
                                val id = drag.id
                                val t = drag.target
                                drag.id = null
                                drag.target = null
                                if (id != null && t != null) move(id, t.first, t.second)
                            },
                            onCancel = {
                                drag.id = null
                                drag.target = null
                            },
                        )
                    },
            ) {
                preview.forEach { group ->
                    group.forEachIndexed { i, sid ->
                        if (i > 0) {
                            val prev = group[i - 1]
                            if (sid == dragId && target?.second == Drop.Then && target.first == prev) {
                                JoinPill(GoyoIcons.Then, "Then")
                            } else if (prev == dragId && target?.second == Drop.Before && target.first == sid) {
                                JoinPill(GoyoIcons.Before, "Before")
                            } else {
                                SequenceArrow(faded = (prev to sid) !in beforeLinks)
                            }
                        }
                        val sub = byId[sid] ?: return@forEachIndexed
                        key(sid) {
                            if (sid == dragId) {
                                DropSlot(
                                    Modifier.onGloballyPositioned { c ->
                                        slot = c
                                        rectOf(c)?.let { slotTop = it.top }
                                    },
                                )
                            } else {
                                DisposableEffect(sid) { onDispose { rows.remove(sid) } }
                                NodeRow(
                                    sub,
                                    selected = dragId == null && sid == selected,
                                    target = target?.first == sid &&
                                        (target.second == Drop.Then || target.second == Drop.Before),
                                    onToggle = { store.tasks.toggleSubtask(task.id, sid) },
                                    onSelect = { onSelect(if (selected == sid) null else sid) },
                                    rename = rename,
                                    onDelete = {
                                        onSelect(null)
                                        toaster.show("Deleted “${sub.title}”", store.tasks.deleteSubtask(task.id, sid))
                                    },
                                    modifier = Modifier.onGloballyPositioned { rows[sid] = it }.treeActions(
                                        prev = order.getOrNull(order.indexOf(sid) - 1),
                                        next = order.getOrNull(order.indexOf(sid) + 1),
                                        follows = Sequences.predecessor(before, sid) != null,
                                        move = { onto, zone -> move(sid, onto, zone) },
                                    ),
                                )
                            }
                        }
                    }
                }
                addRow()
            }
            if (dragId != null) {
                val sub = byId[dragId]
                val wasIn = Sequences.inSequence(before, dragId)
                val carried = target?.let { Sequences.carried(before, dragId, it.second).size - 1 } ?: 0
                val tag = when {
                    target == null -> ""
                    wasIn && !Sequences.inSequence(preview, dragId) -> "Leaves the sequence"
                    target.second == Drop.Above -> "Move above"
                    carried > 0 && target.first !in Sequences.carried(before, dragId, target.second) -> "+$carried more"
                    else -> ""
                }
                // The card floats over the slot (where the subtask would land), as on the canvas.
                val lift by animateFloatAsState(slotTop, label = "lift")
                if (sub != null) {
                    LiftedCard(
                        sub.title,
                        tag,
                        Modifier.offset {
                            IntOffset(0, lift.roundToInt() + 4.dp.roundToPx())
                        },
                    )
                }
            }
        }
    }
}

private fun List<List<Subtask>>.ids(): List<List<Id>> = map { g -> g.map { it.id } }

/**
 * `.tree .node` (mobile): a plain row; the selected one gets the accent shade, a 3 px foreground bar, and Rename and
 * Delete at its end. While [rename] edits, the selected row's title is a text field.
 */
@Composable
private fun NodeRow(
    sub: Subtask,
    selected: Boolean,
    target: Boolean,
    onToggle: () -> Unit,
    onSelect: () -> Unit,
    rename: InlineAddState,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Goyo.colors
    val renaming = selected && rename.editing
    Box(
        modifier
            .fillMaxWidth()
            .then(if (renaming) Modifier.onGloballyPositioned { rename.bounds = it.boundsInRoot() } else Modifier)
            .heightIn(min = 44.dp) // `.frame.mobile .tree .node`: 10 + 24 + 10
            .background(if (selected || target) c.rowSelectedBg else Color.Transparent)
            .drawBehind { if (selected) drawRect(c.rowSelectedRule, size = Size(3.dp.toPx(), size.height)) }
            .clickable(enabled = !renaming, onClick = onSelect),
    ) {
        Row(
            Modifier.align(Alignment.CenterStart).fillMaxWidth().padding(start = 42.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val text = Modifier.weight(
                1f,
            ).padding(end = if (selected && !renaming) 8.dp else 16.dp).padding(vertical = 10.dp)
            if (renaming) {
                InlineEditField(rename, "Subtask title", text)
                return@Row
            }
            Text(
                sub.title,
                text,
                style = Goyo.type.control.copy(
                    textDecoration = if (sub.done) TextDecoration.LineThrough else TextDecoration.None,
                ),
                color = if (sub.done) c.mutedForeground else c.foreground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val minutes = sub.durationMinutes
            if (selected && minutes != null) {
                Text(
                    TaskLists.duration(minutes),
                    style = Goyo.type.caption,
                    color = c.mutedForeground,
                )
            }
            if (selected) {
                GoyoIconButton(GoyoIcons.Edit, "Rename subtask", {
                    rename.text = sub.title
                    rename.start()
                }, height = 44.dp)
                GoyoIconButton(GoyoIcons.Delete, "Delete subtask", onDelete, height = 44.dp)
            }
        }
        // A 48 dp wide check target, as tall as the row, whose 16 dp icon lines up with the 16 dp gutter.
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .size(GoyoDimens.targetMin, 44.dp)
                .clickable(
                    role = Role.Checkbox,
                    onClickLabel = if (sub.done) "Mark as not done" else "Complete",
                    onClick = onToggle,
                )
                .semantics { toggleableState = ToggleableState(sub.done) },
            contentAlignment = Alignment.Center,
        ) { GoyoIcon(if (sub.done) GoyoIcons.Done else GoyoIcons.NotDone, null, size = 16.dp, tint = c.foreground) }
    }
}

/** `.tree .arr`: the ↓ between two members of a sequence. [faded] marks a link a drop would create (`.arr.dashed`). */
@Composable
private fun SequenceArrow(faded: Boolean) {
    Box(Modifier.fillMaxWidth().height(14.dp), contentAlignment = Alignment.Center) {
        val tint = Goyo.colors.mutedForeground
        GoyoIcon(GoyoIcons.Then, null, size = 14.dp, tint = if (faded) tint.copy(alpha = 0.45f) else tint)
    }
}

/**
 * `.dtree .zone`: the "↓ Then" pill over the target's bottom edge, or "↑ Before" over its top edge. Takes 2 dp of
 * height, draws 22 + its ring.
 */
@Composable
private fun JoinPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    val c = Goyo.colors
    Box(
        Modifier
            .fillMaxWidth()
            .zIndex(2f)
            .layout { m, cs ->
                val p = m.measure(cs.copy(minHeight = 0))
                val h = 2.dp.roundToPx()
                layout(p.width, h) { p.place(0, (h - p.height) / 2) }
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .clip(CircleShape)
                .background(c.background)
                .padding(3.dp)
                .clip(CircleShape)
                .background(c.primary)
                .height(22.dp)
                .padding(start = 8.dp, end = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GoyoIcon(icon, null, size = 14.dp, tint = c.primaryForeground)
            Text(label, style = Goyo.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.primaryForeground)
        }
    }
}

/** `.dtree .slot`: the dashed gap where the lifted subtask would land. */
@Composable
private fun DropSlot(modifier: Modifier = Modifier) {
    val ring = Goyo.colors.ring
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .height(44.dp)
            .drawBehind {
                val w = 1.5.dp.toPx()
                drawRoundRect(
                    ring,
                    topLeft = Offset(w / 2, w / 2),
                    size = Size(size.width - w, size.height - w),
                    cornerRadius = CornerRadius(GoyoDimens.radius.toPx()),
                    style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                )
            },
    )
}

/** `.dtree .lift`: the lifted card, tilted, floating over the slot; [tag] says what the drop does. */
@Composable
private fun LiftedCard(title: String, tag: String, modifier: Modifier = Modifier) {
    val c = Goyo.colors
    val shape = RoundedCornerShape(GoyoDimens.radius)
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 6.dp)
            .graphicsLayer { rotationZ = -1.5f }
            .shadow(14.dp, shape, ambientColor = c.overlay, spotColor = c.overlay)
            .background(c.card, shape)
            .border(1.dp, c.border, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GoyoIcon(GoyoIcons.NotDone, null, size = 16.dp, tint = c.foreground)
        Text(
            title,
            Modifier.weight(1f),
            style = Goyo.type.control,
            color = c.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (tag.isNotEmpty()) {
            Text(
                tag,
                style = Goyo.type.caption.copy(fontSize = Goyo.type.section.fontSize),
                color = c.mutedForeground,
            )
        }
    }
}

/**
 * The drag's moves as TalkBack actions on a subtask row: Move up and Move down (out of a sequence, as dropping
 * above or below does), and "Follow the step above" to join it into a sequence after the row above.
 */
private fun Modifier.treeActions(prev: Id?, next: Id?, follows: Boolean, move: (Id, Drop) -> Unit): Modifier =
    semantics {
        customActions = listOfNotNull(
            prev?.let { p ->
                CustomAccessibilityAction("Move up") {
                    move(p, Drop.Above)
                    true
                }
            },
            next?.let { n ->
                CustomAccessibilityAction("Move down") {
                    move(n, Drop.Below)
                    true
                }
            },
            prev?.takeIf { !follows }?.let { p ->
                CustomAccessibilityAction("Follow the step above") {
                    move(p, Drop.Then)
                    true
                }
            },
        )
    }
