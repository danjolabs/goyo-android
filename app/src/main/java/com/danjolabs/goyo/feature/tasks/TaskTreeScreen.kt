package com.danjolabs.goyo.feature.tasks

import com.danjolabs.goyo.data.model.Persona
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import com.danjolabs.goyo.data.model.Id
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.model.Subtask
import com.danjolabs.goyo.data.model.Task
import com.danjolabs.goyo.data.model.TaskState
import com.danjolabs.goyo.ui.components.AddRow
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.GoyoChip
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoIconButton
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuDivider
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.finishAddOnTapOutside
import com.danjolabs.goyo.ui.components.InlineAddKeyboardBar
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.components.PersonaDot
import com.danjolabs.goyo.ui.components.detectLongPressDrag
import com.danjolabs.goyo.ui.components.rememberInlineAddState
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import java.time.LocalDate
import kotlin.math.roundToInt

private val TREE_TABS = listOf("Tree", "Gantt (P2)")

/**
 * The tree editor (`03-mobile-tree-editor-a`, `03-mobile-drag-*`): full screen with no bottom nav. Header chips for
 * the tree's persona, deadline and progress; a Tree tab with plain subtask rows, ↓ arrows between the members
 * of a sequence, "+ Add subtask", and long-press drag to reorder or sequence (see [Sequences]).
 */
@Composable
fun TaskTreeScreen(taskId: Id, onBack: () -> Unit) {
    val store = LocalGoyoStore.current
    val task = store.tasks.get(taskId) ?: return
    val toaster = LocalToaster.current
    val today = store.today()
    var tab by rememberSaveable { mutableStateOf(0) }
    var selected by rememberSaveable { mutableStateOf<Id?>(null) }
    var menu by remember { mutableStateOf<String?>(null) }
    val add = rememberInlineAddState { store.tasks.addSubtask(taskId, it) }

    PageScaffold(
        header = {
            BackHeader(onBack = onBack, title = task.title) {
                Box {
                    GoyoIconButton(GoyoIcons.More, "More", { menu = "more" })
                    GoyoMenu(menu == "more", { menu = null }) {
                        val done = task.state(today) == TaskState.Done
                        GoyoMenuItem(if (done) "Reopen" else "Complete", {
                            menu = null
                            toaster.show(if (done) "Reopened “${task.title}”" else "Completed “${task.title}”", store.tasks.setCompleted(taskId, !done))
                        }, icon = if (done) GoyoIcons.Reopen else GoyoIcons.Done)
                        if (task.archived) {
                            GoyoMenuItem("Restore", {
                                menu = null
                                toaster.show("Restored “${task.title}”", store.tasks.restore(taskId))
                            }, icon = GoyoIcons.Restore)
                        } else {
                            GoyoMenuItem("Archive", {
                                menu = null
                                toaster.show("Archived “${task.title}”", store.tasks.archive(taskId))
                            }, icon = GoyoIcons.Archive)
                        }
                        GoyoMenuDivider()
                        GoyoMenuItem("Delete", {
                            menu = null
                            val undo = store.tasks.delete(taskId)
                            toaster.show("Deleted “${task.title}”", undo)
                            onBack()
                        }, icon = GoyoIcons.Delete, danger = true)
                    }
                }
            }
        },
        bottomBar = { if (add.editing) InlineAddKeyboardBar(add) },
        toastOffset = 24.dp,
    ) {
        // A tap anywhere below the header, outside the subtask add row, finishes adding.
        Column(Modifier.weight(1f).fillMaxWidth().finishAddOnTapOutside(add)) {
            TreeToolbar(task, menu, { menu = it })
            TreeTabs(tab) { tab = it }
            if (tab == 0) {
                TreeBody(task, selected, { selected = it }) { AddRow("Add subtask", add) }
            } else {
                Text(
                    "The Gantt view comes in a later pass.", Modifier.fillMaxWidth().padding(24.dp),
                    style = Goyo.type.label, color = Goyo.colors.mutedForeground, textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * `.list-toolbar`: persona, deadline and progress chips. Persona and deadline open a menu; the deadline menu also
 * picks any day and, with a deadline, the due time (date and time pickers in [DeadlineDialog] and [DueTimeDialog]).
 */
@Composable
private fun TreeToolbar(task: Task, menu: String?, onMenu: (String?) -> Unit) {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    val today = store.today()
    val persona = store.tasks.persona(task.personaId)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            GoyoChip(persona?.name ?: "Persona", false, { onMenu("persona") }, leading = persona?.let { { PersonaDot(it.color) } })
            GoyoMenu(menu == "persona", { onMenu(null) }) {
                store.tasks.personas.forEach { p ->
                    GoyoMenuItem(p.name, {
                        onMenu(null)
                        store.tasks.setPersona(task.id, p.id)
                    }, selected = p.id == task.personaId)
                }
            }
        }
        fun pick(day: LocalDate?) {
            val undo = store.tasks.setDeadline(task.id, day)
            toaster.show(if (day == null) "Deadline cleared" else "Due ${TaskLists.dueDayLabel(day, today).substringBefore(" · ")}", undo)
        }
        Box {
            GoyoChip(TaskLists.deadlineChip(task.deadline, today, task.dueTime), false, { onMenu("deadline") })
            GoyoMenu(menu == "deadline", { onMenu(null) }) {
                val options = listOf("Today" to today, "Tomorrow" to today.plusDays(1), "In a week" to today.plusDays(7))
                options.forEach { (label, day) ->
                    GoyoMenuItem(label, { onMenu(null); pick(day) }, selected = task.deadline == day)
                }
                GoyoMenuItem(
                    "Pick a date…", { onMenu("deadline-date") },
                    selected = task.deadline != null && options.none { it.second == task.deadline },
                )
                // The due time is only meaningful on a deadline day, so it is offered only with one.
                if (task.deadline != null) {
                    GoyoMenuDivider()
                    GoyoMenuItem(
                        "Due time…", { onMenu("deadline-time") }, icon = GoyoIcons.Time,
                        trailing = task.dueTime?.let(TaskLists::time) ?: "Any time",
                    )
                }
                GoyoMenuDivider()
                GoyoMenuItem("No deadline", { onMenu(null); pick(null) }, selected = task.deadline == null)
            }
            when (menu) {
                "deadline-date" -> DeadlineDialog(task.deadline ?: today, onPick = { onMenu(null); pick(it) }, onDismiss = { onMenu(null) })
                "deadline-time" -> DueTimeDialog(
                    task.dueTime,
                    onPick = { time ->
                        onMenu(null)
                        val undo = store.tasks.setDueTime(task.id, time)
                        toaster.show(if (time == null) "Due time cleared" else "Due by ${TaskLists.time(time)}", undo)
                    },
                    onDismiss = { onMenu(null) },
                )
            }
        }
        task.progress?.let { GoyoChip("$it done", false, {}) }
    }
    Hairline()
}

/** `.tabs` (mobile): left-aligned tabs with a 2 px underline under the selected one. */
@Composable
private fun TreeTabs(selected: Int, onSelect: (Int) -> Unit) {
    val c = Goyo.colors
    Row(Modifier.fillMaxWidth()) {
        TREE_TABS.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .drawBehind {
                        val h = 2.dp.toPx()
                        if (on) drawRect(c.foreground, topLeft = Offset(0f, size.height - h), size = Size(size.width, h))
                    }
                    .clickable(role = Role.Tab) { onSelect(i) }
                    .padding(10.dp), // `.frame.mobile .tab`: 10 px all round, 40 tall
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, style = Goyo.type.button.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
                    color = if (on) c.foreground else c.mutedForeground,
                )
            }
        }
    }
    Hairline()
}

/** State of a drag in the tree: which subtask is lifted, where the finger is, and where it would land. */
@Stable
private class TreeDrag {
    var id by mutableStateOf<Id?>(null)
    var y by mutableFloatStateOf(0f)
    var grab = 0f
    var target by mutableStateOf<Pair<Id, Drop>?>(null)
}

@Composable
private fun TreeBody(task: Task, selected: Id?, onSelect: (Id?) -> Unit, addRow: @Composable () -> Unit) {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    val haptics = LocalHapticFeedback.current
    val drag = remember { TreeDrag() }
    val rows = remember { HashMap<Id, LayoutCoordinates>() }
    var slot by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var slotTop by remember { mutableFloatStateOf(0f) }
    var body by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val current by rememberUpdatedState(task)

    val before = task.layout
    val byId = task.subtasks.associateBy { it.id }
    val dragId = drag.id
    val target = drag.target
    val preview = if (dragId != null && target != null) Sequences.move(before, dragId, target.first, target.second) else before
    val beforeLinks = Sequences.links(before)

    fun rectOf(c: LayoutCoordinates) = body?.takeIf { it.isAttached && c.isAttached }?.localBoundingBoxOf(c)

    /** Drops subtask [id] on [onto] in [zone] (a drag, or a TalkBack action), with an Undo toast when sequences change. */
    fun move(id: Id, onto: Id, zone: Drop) {
        val task0 = current
        val old = task0.layout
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

    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(
            Modifier
                .fillMaxWidth()
                .onGloballyPositioned { body = it }
                .pointerInput(Unit) {
                    detectLongPressDrag(
                        onStart = { pos ->
                            val hit = rows.entries.firstOrNull { (_, c) -> rectOf(c)?.let { pos.y in it.top..it.bottom } == true }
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
                            val hit = rows.entries.firstOrNull { (k, c) -> k != id && rectOf(c)?.let { pos.y in it.top..it.bottom } == true }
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
                                target = target?.first == sid && (target.second == Drop.Then || target.second == Drop.Before),
                                onToggle = { store.tasks.toggleSubtask(task.id, sid) },
                                onSelect = { onSelect(if (selected == sid) null else sid) },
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
            val top by animateFloatAsState(slotTop, label = "lift")
            if (sub != null) LiftedCard(sub.title, tag, Modifier.offset { IntOffset(0, top.roundToInt() + 4.dp.roundToPx()) })
        }
    }
}

/** `.tree .node` (mobile): a plain row; the selected one gets the accent shade and a 3 px foreground bar. */
@Composable
private fun NodeRow(
    sub: Subtask,
    selected: Boolean,
    target: Boolean,
    onToggle: () -> Unit,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Goyo.colors
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp) // `.frame.mobile .tree .node`: 10 + 24 + 10
            .background(if (selected || target) c.rowSelectedBg else Color.Transparent)
            .drawBehind { if (selected) drawRect(c.rowSelectedRule, size = Size(3.dp.toPx(), size.height)) }
            .clickable(onClick = onSelect),
    ) {
        Row(
            Modifier.align(Alignment.CenterStart).fillMaxWidth().padding(start = 42.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                sub.title, Modifier.weight(1f), style = Goyo.type.control.copy(
                    textDecoration = if (sub.done) TextDecoration.LineThrough else TextDecoration.None,
                ),
                color = if (sub.done) c.mutedForeground else c.foreground, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            val minutes = sub.durationMinutes
            if (selected && minutes != null) Text(TaskLists.duration(minutes), style = Goyo.type.caption, color = c.mutedForeground)
        }
        // A 48 dp wide check target, as tall as the row, whose 16 dp icon lines up with the 16 dp gutter.
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .size(GoyoDimens.targetMin, 44.dp)
                .clickable(role = Role.Checkbox, onClickLabel = if (sub.done) "Mark as not done" else "Complete", onClick = onToggle)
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
                    ring, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w),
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
        Text(title, Modifier.weight(1f), style = Goyo.type.control, color = c.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (tag.isNotEmpty()) Text(tag, style = Goyo.type.caption.copy(fontSize = Goyo.type.section.fontSize), color = c.mutedForeground)
    }
}

/**
 * The drag's moves as TalkBack actions on a subtask row: Move up and Move down (out of a sequence, as dropping
 * above or below does), and "Follow the step above" to join it into a sequence after the row above.
 */
private fun Modifier.treeActions(prev: Id?, next: Id?, follows: Boolean, move: (Id, Drop) -> Unit): Modifier = semantics {
    customActions = listOfNotNull(
        prev?.let { p -> CustomAccessibilityAction("Move up") { move(p, Drop.Above); true } },
        next?.let { n -> CustomAccessibilityAction("Move down") { move(n, Drop.Below); true } },
        prev?.takeIf { !follows }?.let { p -> CustomAccessibilityAction("Follow the step above") { move(p, Drop.Then); true } },
    )
}
