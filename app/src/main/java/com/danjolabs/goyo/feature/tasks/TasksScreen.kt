package com.danjolabs.goyo.feature.tasks

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.Alignment
import com.danjolabs.goyo.ui.components.InlineAddState
import com.danjolabs.goyo.ui.components.ListDrag
import com.danjolabs.goyo.ui.components.detectLongPressDrag
import com.danjolabs.goyo.ui.components.StickyAddList
import com.danjolabs.goyo.ui.components.addRowItem
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.danjolabs.goyo.ui.components.LocalAppNavigator
import com.danjolabs.goyo.ui.components.OpenRequest
import com.danjolabs.goyo.ui.components.Selection
import com.danjolabs.goyo.ui.components.SelectionBar
import com.danjolabs.goyo.ui.components.SelectionHeader
import com.danjolabs.goyo.ui.components.count
import com.danjolabs.goyo.ui.components.rememberSelection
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
 * Android opens on Open (design README Q13). [initialTab], [initialTaskId] and [chipScroll] are for
 * screenshot tests.
 */
@Composable
fun TasksScreen(
    initialTab: TaskTab = TaskTab.Open,
    initialTaskId: Long? = null,
    chipScroll: ScrollState = rememberScrollState(),
) {
    val store = LocalGoyoStore.current
    val nav = LocalAppNavigator.current
    var openId by rememberSaveable { mutableStateOf(initialTaskId) }
    LaunchedEffect(nav.request) {
        when (val r = nav.request) {
            is OpenRequest.Task -> { openId = r.id; nav.request = null }
            OpenRequest.ArchivedTasks -> openId = null // the list below switches tabs and clears the request
            else -> Unit
        }
    }
    val open = openId?.let { store.tasks.get(it) }
    if (open != null) {
        BackHandler { openId = null }
        TaskTreeScreen(open.id, onBack = { openId = null })
    } else {
        TaskListScreen(initialTab, chipScroll, onOpen = { openId = it })
    }
}

/**
 * The state tabs, side by side in a pager: tap a tab or swipe the list sideways. The persona chips show the
 * app-wide persona filter (the drawer's Personas).
 * Multi-select (`03-mobile-multi-select-*`): long-press a row and let go (long-press and move still drags);
 * checkboxes replace the complete circles; Delete takes the tasks with their subtasks. Swiping between tabs is off
 * while selecting or adding.
 */
@Composable
private fun TaskListScreen(
    initialTab: TaskTab,
    chipScroll: ScrollState,
    onOpen: (Long) -> Unit,
    selection: Selection = rememberSelection(),
) {
    val store = LocalGoyoStore.current
    val nav = LocalAppNavigator.current
    val toaster = LocalToaster.current
    val pager = rememberPagerState(initialPage = initialTab.ordinal) { TaskTab.entries.size }
    val tab = TaskTab.entries[pager.currentPage]
    var sort by rememberSaveable { mutableStateOf(SortMode.Custom) }
    val personaId = store.personaFilter
    var sortMenu by remember { mutableStateOf(false) }
    val today = store.today()
    val scope = rememberCoroutineScope()
    LaunchedEffect(nav.request) {
        if (nav.request == OpenRequest.ArchivedTasks) {
            pager.scrollToPage(TaskTab.Archived.ordinal)
            nav.request = null
        }
    }

    val add = rememberInlineAddState { title ->
        store.tasks.add(title, deadline = if (tab == TaskTab.Due) today else null)
    }
    LaunchedEffect(tab) { add.cancel(); selection.clear() }
    val selecting = selection.active
    BackHandler(selecting) { selection.clear() }
    LaunchedEffect(selecting) { if (selecting) add.cancel() }

    fun deleteSelected() {
        val chosen = selection.ids.mapNotNull(store.tasks::get)
        val subtasks = chosen.sumOf { it.subtasks.size }
        val undo = store.tasks.deleteAll(chosen.map { it.id })
        selection.clear()
        val what = chosen.singleOrNull()?.let { "“${it.title}”" } ?: count(chosen.size, "task")
        toaster.show("Deleted $what" + if (subtasks > 0) " and ${count(subtasks, "subtask")}" else "", undo)
    }

    DestinationScaffold(
        destination = Destination.Tasks,
        inboxCount = store.inbox.count,
        header = {
            if (selecting) {
                val groups = TaskLists.groups(store.tasks.items, tab, sort, personaId, today)
                SelectionHeader(selection.count, selection::clear, { selection.selectAll(groups.flatMap { g -> g.tasks.map { it.id } }) })
            } else {
                PageHeader("Tasks")
            }
        },
        keyboardBar = if (add.editing) ({ InlineAddKeyboardBar(add) }) else null,
        bottomBar = if (selecting) ({ SelectionBar(::deleteSelected) }) else null,
    ) {
        GoyoTabs(TaskTab.entries.map { it.label }, pager.currentPage, { scope.launch { pager.animateScrollToPage(it) } })
        TaskFilterBar(
            personas = store.tasks.personas,
            personaId = personaId,
            onPersona = { store.personaFilter = it },
            sort = sort,
            onSort = { sort = it },
            sortMenuOpen = sortMenu,
            onSortMenu = { sortMenu = it },
            chipScroll = chipScroll,
        )
        HorizontalPager(
            pager,
            Modifier.fillMaxWidth().weight(1f),
            userScrollEnabled = !selecting && !add.editing,
            key = { TaskTab.entries[it].name },
            verticalAlignment = Alignment.Top,
        ) { page ->
            TaskTabPage(
                tab = TaskTab.entries[page],
                sort = sort,
                personaId = personaId,
                selection = selection,
                add = add,
                onOpen = onOpen,
            )
        }
    }
}

/** One state tab's list: its one-time hint, the rows by group, and the add row (Open and Due). */
@Composable
private fun TaskTabPage(
    tab: TaskTab,
    sort: SortMode,
    personaId: Long?,
    selection: Selection,
    add: InlineAddState,
    onOpen: (Long) -> Unit,
) {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    val today = store.today()
    val selecting = selection.active
    val groups = TaskLists.groups(store.tasks.items, tab, sort, personaId, today)
    val listState = rememberLazyListState()
    val drag = remember(listState) { ListDrag(listState) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val dragKeys by rememberUpdatedState(groups.flatMap { g -> g.tasks.map { it.id to TaskLists.dragKey(it, tab, sort) } }.toMap())

    // The add row's key and index in the list, counting section labels.
    var addKey: String? = null
    var addIndex = 0
    if (!selecting) {
        var i = 0
        for (g in groups) {
            if (g.label != null) i++
            i += g.tasks.size
            if (g.addRow) { addKey = "add:${g.key}"; addIndex = i; break }
        }
    }
    val addLabel = if (tab == TaskTab.Due) "Add task due today" else "Add task"

    Column(Modifier.fillMaxSize()) {
        tab.hint?.let { OneTimeHint(it, tab.hintKey, store.dismissedHints) }
        StickyAddList(
            listState, addKey, addIndex, add,
            modifier = Modifier.fillMaxWidth().weight(1f),
            addRow = { AddRow(addLabel, add, it) },
        ) { pinned ->
            LazyColumn(Modifier.fillMaxSize(), state = listState) {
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
                            onOpen = { if (selecting) selection.toggle(task.id) else onOpen(task.id) },
                            picked = selection.picked(task.id),
                            onLongClick = if (key == null) ({ selection.toggle(task.id) }) else null,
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
                                    onRelease = { selection.toggle(task.id) },
                                )
                            },
                        )
                    }
                    if (group.addRow && !selecting) {
                        addRowItem("add:${group.key}", pinned, { Modifier.animateItem() }) { AddRow(addLabel, add, it) }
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
}

/** One row of a state tab, with its tab's meta, end and check action. */
@Composable
private fun TaskListRow(
    task: Task,
    tab: TaskTab,
    store: GoyoStore,
    toaster: Toaster,
    onOpen: () -> Unit,
    picked: Boolean?,
    onLongClick: (() -> Unit)?,
    lifted: Boolean,
    modifier: Modifier,
    gesture: Modifier,
) {
    val today = store.today()
    val meta = buildList {
        task.progress?.let { add(MetaPart(it)) }
        val deadline = task.deadline
        if (tab == TaskTab.Due && deadline != null && deadline < today) add(MetaPart(TaskLists.lateText(deadline, today), late = true))
        if (tab == TaskTab.Archived) task.archivedAt?.let { add(MetaPart(TaskLists.archivedText(it, today))) }
    }
    val kind = when (tab) {
        TaskTab.Done -> TaskRowKind.Done
        TaskTab.Archived -> TaskRowKind.Archived
        else -> TaskRowKind.Open
    }
    TaskRow(
        title = task.title,
        persona = store.tasks.persona(task.personaId),
        meta = meta,
        kind = kind,
        onClick = onOpen,
        onCheck = when {
            picked != null -> onOpen
            else -> when (tab) {
            TaskTab.Archived -> null
            TaskTab.Done -> {
                { toaster.show("Reopened “${task.title}”", store.tasks.setCompleted(task.id, false)) }
            }
            else -> {
                { toaster.show("Completed “${task.title}”", store.tasks.setCompleted(task.id, true)) }
            }
            }
        },
        picked = picked,
        onLongClick = onLongClick,
        modifier = modifier,
        gesture = gesture,
        lifted = lifted,
        end = when (tab) {
            TaskTab.Done -> task.completedAt?.let { at -> { RowEndTime(TaskLists.time(at)) } }
            TaskTab.Archived -> {
                { PillButton("Restore", Lucide.ArchiveRestore) { toaster.show("Restored “${task.title}”", store.tasks.restore(task.id)) } }
            }
            else -> null
        },
    )
}
