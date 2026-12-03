package com.danjolabs.goyo.feature.tasks

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.Task
import com.danjolabs.goyo.ui.components.AddRow
import com.danjolabs.goyo.ui.components.Destination
import com.danjolabs.goyo.ui.components.DestinationScaffold
import com.danjolabs.goyo.ui.components.GoyoTabs
import com.danjolabs.goyo.ui.components.InlineAddKeyboardBar
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.OneTimeHint
import com.danjolabs.goyo.ui.components.PageHeader
import com.danjolabs.goyo.ui.components.SectionLabel
import com.danjolabs.goyo.ui.components.Toaster
import com.danjolabs.goyo.ui.components.rememberInlineAddState
import com.danjolabs.goyo.ui.icons.Lucide
import com.danjolabs.goyo.ui.theme.Goyo
import kotlinx.coroutines.launch

/**
 * Tasks (canvas `03-mobile-state-tabs-*`, `03-mobile-tree-editor-a`, `03-mobile-drag-*`).
 * The state tabs list task trees; tapping one opens its tree editor full screen, without the bottom nav.
 * Android opens on No deadline (design README Q13). [initialTab], [initialTaskId] and [chipScroll] are for
 * screenshot tests.
 */
@Composable
fun TasksScreen(
    initialTab: TaskTab = TaskTab.NoDeadline,
    initialTaskId: Long? = null,
    chipScroll: ScrollState = rememberScrollState(),
) {
    val store = LocalGoyoStore.current
    var openId by rememberSaveable { mutableStateOf(initialTaskId) }
    val open = openId?.let { store.tasks.get(it) }
    if (open != null) {
        BackHandler { openId = null }
        TaskTreeScreen(open.id, onBack = { openId = null })
    } else {
        TaskListScreen(initialTab, chipScroll, onOpen = { openId = it })
    }
}

@Composable
private fun TaskListScreen(initialTab: TaskTab, chipScroll: ScrollState, onOpen: (Long) -> Unit) {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var sort by rememberSaveable { mutableStateOf(SortMode.Custom) }
    var personaId by rememberSaveable { mutableStateOf<Long?>(null) }
    var sortMenu by remember { mutableStateOf(false) }
    val today = store.today()

    val add = rememberInlineAddState { title ->
        store.tasks.add(title, deadline = if (tab == TaskTab.Due) today else null)
    }
    LaunchedEffect(tab) { add.cancel() }

    val groups = TaskLists.groups(store.tasks.items, tab, sort, personaId, today)
    val listState = rememberLazyListState()
    val drag = remember(listState) { ListDrag(listState) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val dragKeys by rememberUpdatedState(groups.flatMap { g -> g.tasks.map { it.id to TaskLists.dragKey(it, tab, sort) } }.toMap())

    DestinationScaffold(
        destination = Destination.Tasks,
        inboxCount = store.inbox.count,
        header = { PageHeader("Tasks") },
        keyboardBar = if (add.editing) ({ InlineAddKeyboardBar(add) }) else null,
    ) {
        GoyoTabs(TaskTab.entries.map { it.label }, tab.ordinal, { tab = TaskTab.entries[it] })
        TaskFilterBar(
            personas = store.tasks.personas,
            personaId = personaId,
            onPersona = { personaId = it },
            sort = sort,
            onSort = { sort = it },
            sortMenuOpen = sortMenu,
            onSortMenu = { sortMenu = it },
            chipScroll = chipScroll,
        )
        tab.hint?.let { OneTimeHint(it, tab.hintKey, store.dismissedHints) }
        LazyColumn(Modifier.weight(1f), state = listState) {
            groups.forEach { group ->
                if (group.label != null) {
                    item(key = "sec:${group.key}", contentType = "sec") {
                        SectionLabel(group.label, Modifier.animateItem(), destructive = group.late)
                    }
                }
                items(group.tasks, key = { it.id }, contentType = { "task" }) { task ->
                    val dragging = drag.key == task.id
                    val key = dragKeys[task.id]
                    TaskListRow(
                        task = task,
                        tab = tab,
                        store = store,
                        toaster = toaster,
                        onOpen = { onOpen(task.id) },
                        lifted = dragging,
                        modifier = if (dragging) {
                            Modifier.zIndex(1f).graphicsLayer { translationY = drag.displacement }
                        } else {
                            Modifier.animateItem()
                        },
                        gesture = if (key == null) Modifier else Modifier.pointerInput(task.id, key) {
                            detectLongPressDrag(
                                onStart = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    drag.start(task.id, key)
                                },
                                onDrag = { _, d ->
                                    drag.drag(d.y, { dragKeys[it] }) { from, to ->
                                        val first = listState.firstVisibleItemIndex
                                        val firstOffset = listState.firstVisibleItemScrollOffset
                                        store.tasks.reorder(from, to)
                                        // Keep the list still when the first visible row is the one that moved.
                                        scope.launch { listState.scrollToItem(first, firstOffset) }
                                    }
                                },
                                onEnd = { drag.end() },
                            )
                        },
                    )
                }
                if (group.addRow) {
                    item(key = "add:${group.key}", contentType = "add") {
                        AddRow(if (tab == TaskTab.Due) "Add task due today" else "Add task", add, Modifier.animateItem())
                    }
                }
            }
            if (tab != TaskTab.Due && groups.all { it.tasks.isEmpty() }) {
                item(key = "empty") {
                    Text(
                        "No tasks in ${tab.label}", Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
                        style = Goyo.type.label, color = Goyo.colors.mutedForeground, textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** One row of a state tab, with its tab's meta, end and check action. */
@Composable
private fun TaskListRow(
    task: Task,
    tab: TaskTab,
    store: GoyoStore,
    toaster: Toaster,
    onOpen: () -> Unit,
    lifted: Boolean,
    modifier: Modifier,
    gesture: Modifier,
) {
    val today = store.today()
    val meta = buildList {
        task.progress?.let { add(MetaPart(it)) }
        val deadline = task.deadline
        if (tab == TaskTab.Due && deadline != null && deadline < today) add(MetaPart(TaskLists.lateText(deadline, today), late = true))
        if (tab == TaskTab.Shelved) task.archivedAt?.let { add(MetaPart(TaskLists.shelvedText(it, today))) }
    }
    val kind = when (tab) {
        TaskTab.Done -> TaskRowKind.Done
        TaskTab.Shelved -> TaskRowKind.Shelved
        else -> TaskRowKind.Open
    }
    TaskRow(
        title = task.title,
        persona = store.tasks.persona(task.personaId),
        meta = meta,
        kind = kind,
        onClick = onOpen,
        onCheck = when (tab) {
            TaskTab.Shelved -> null
            TaskTab.Done -> {
                { toaster.show("Reopened “${task.title}”", store.tasks.setCompleted(task.id, false)) }
            }
            else -> {
                { toaster.show("Completed “${task.title}”", store.tasks.setCompleted(task.id, true)) }
            }
        },
        modifier = modifier,
        gesture = gesture,
        lifted = lifted,
        end = when (tab) {
            TaskTab.Done -> task.completedAt?.let { at -> { RowEndTime(TaskLists.time(at)) } }
            TaskTab.Shelved -> {
                { PillButton("Restore", Lucide.ArchiveRestore) { toaster.show("Restored “${task.title}”", store.tasks.restore(task.id)) } }
            }
            else -> null
        },
    )
}

/**
 * Long-press reorder in a LazyColumn. The dragged row follows the finger; when its centre passes over a row with
 * the same drag key, the two swap in the custom order and the list re-lays out around it.
 */
@Stable
private class ListDrag(private val list: LazyListState) {
    var key by mutableStateOf<Long?>(null)
        private set
    private var group: String? = null
    private var initialOffset = 0
    private var delta by mutableFloatStateOf(0f)

    private fun info(k: Any?) = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == k }

    /** How far the dragged row is drawn from where the list lays it out. */
    val displacement: Float
        get() = info(key)?.let { initialOffset + delta - it.offset } ?: 0f

    fun start(id: Long, dragGroup: String): Boolean {
        val item = info(id) ?: return false
        key = id
        group = dragGroup
        initialOffset = item.offset
        delta = 0f
        return true
    }

    fun drag(dy: Float, groupOf: (Long) -> String?, onMove: (from: Long, to: Long) -> Unit) {
        delta += dy
        val current = info(key) ?: return
        val middle = current.offset + displacement + current.size / 2f
        val target = list.layoutInfo.visibleItemsInfo.firstOrNull {
            it.key != current.key && it.key is Long && middle.toInt() in it.offset..(it.offset + it.size) &&
                groupOf(it.key as Long) == group
        } ?: return
        onMove(current.key as Long, target.key as Long)
    }

    fun end() {
        key = null
        group = null
        delta = 0f
    }
}
