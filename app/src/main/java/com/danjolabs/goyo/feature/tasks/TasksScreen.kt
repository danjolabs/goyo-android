package com.danjolabs.goyo.feature.tasks

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.danjolabs.goyo.R
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.tasks.Task
import com.danjolabs.goyo.feature.tasks.components.MetaPart
import com.danjolabs.goyo.feature.tasks.components.PillButton
import com.danjolabs.goyo.feature.tasks.components.RowEndTime
import com.danjolabs.goyo.feature.tasks.components.TaskFilterBar
import com.danjolabs.goyo.feature.tasks.components.TaskFilterBarHeight
import com.danjolabs.goyo.feature.tasks.components.TaskRow
import com.danjolabs.goyo.feature.tasks.components.TaskRowKind
import com.danjolabs.goyo.feature.tasks.components.TaskTabRow
import com.danjolabs.goyo.feature.tasks.components.TaskTabRowHeight
import com.danjolabs.goyo.feature.tasks.logic.SortMode
import com.danjolabs.goyo.feature.tasks.logic.TaskGroup
import com.danjolabs.goyo.feature.tasks.logic.TaskLists
import com.danjolabs.goyo.feature.tasks.logic.TaskTab
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.LocalAppNavigator
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.ui.components.AddRowList
import com.danjolabs.goyo.ui.components.DestinationScaffold
import com.danjolabs.goyo.ui.components.EmptyListMessage
import com.danjolabs.goyo.ui.components.FabClearance
import com.danjolabs.goyo.ui.components.InlineAddKeyboardBar
import com.danjolabs.goyo.ui.components.InlineAddState
import com.danjolabs.goyo.ui.components.ListDrag
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.NewItemFab
import com.danjolabs.goyo.ui.components.PageHeader
import com.danjolabs.goyo.ui.components.SectionLabel
import com.danjolabs.goyo.ui.components.Selection
import com.danjolabs.goyo.ui.components.SelectionBar
import com.danjolabs.goyo.ui.components.SelectionHeader
import com.danjolabs.goyo.ui.components.Toaster
import com.danjolabs.goyo.ui.components.count
import com.danjolabs.goyo.ui.components.detectLongPressDrag
import com.danjolabs.goyo.ui.components.moveActions
import com.danjolabs.goyo.ui.components.neighbours
import com.danjolabs.goyo.ui.components.rememberInlineAddState
import com.danjolabs.goyo.ui.components.rememberSelection
import com.danjolabs.goyo.ui.icons.GoyoIcons
import kotlinx.coroutines.launch

/**
 * Tasks.
 * The state tabs list task trees; tapping one opens its tree editor full screen, without the bottom nav.
 * Android opens on Open. [initialTab], [initialTaskId] and [chipScroll] are for
 * screenshot tests.
 */
@Composable
fun TasksScreen(
    initialTab: TaskTab = TaskTab.Open,
    initialTaskId: Id? = null,
    chipScroll: ScrollState = rememberScrollState(),
) {
    val store = LocalGoyoStore.current
    val nav = LocalAppNavigator.current
    var openId by rememberSaveable { mutableStateOf(initialTaskId) }
    LaunchedEffect(nav.request) {
        when (val r = nav.request) {
            is OpenRequest.Task -> {
                openId = r.id
                nav.request = null
            }

            OpenRequest.ArchivedTasks -> openId = null

            // the list below switches tabs and clears the request
            else -> Unit
        }
    }
    val open = openId?.let { store.tasks.get(it) }
    if (open != null) {
        BackHandler { openId = null }
        TaskScreen(open.id, onBack = { openId = null })
    } else {
        TaskListScreen(initialTab, chipScroll, onOpen = { openId = it })
    }
}

/**
 * The area chips (the app-wide area filter, as on Appointments) over the state tabs, whose lists sit side by
 * side in a pager: tap a tab or swipe the list sideways. Archived is the pager's last page, behind an icon.
 * Multi-select: long-press a row and let go; on Open in Custom order, long-press and
 * move drags a not-done row instead;
 * checkboxes replace the complete circles; Delete takes the tasks with their subtasks. Swiping between tabs is off
 * while selecting or adding.
 */
@Composable
private fun TaskListScreen(
    initialTab: TaskTab,
    chipScroll: ScrollState,
    onOpen: (Id) -> Unit,
    selection: Selection = rememberSelection(),
) {
    val store = LocalGoyoStore.current
    val nav = LocalAppNavigator.current
    val toaster = LocalToaster.current
    val pager = rememberPagerState(initialPage = initialTab.ordinal) { TaskTab.entries.size }
    val tab = TaskTab.entries[pager.currentPage]
    var sort by rememberSaveable { mutableStateOf(SortMode.Custom) }
    val areaId = store.areaFilter
    var sortMenu by remember { mutableStateOf(false) }
    val today = store.today()
    val scope = rememberCoroutineScope()
    LaunchedEffect(nav.request) {
        if (nav.request == OpenRequest.ArchivedTasks) {
            pager.scrollToPage(TaskTab.Archived.ordinal)
            nav.request = null
        }
    }

    val listStates = TaskTab.entries.map { rememberLazyListState() }
    val add = rememberInlineAddState { title ->
        // Into the area the list is filtered to, so the new task stays in view; All adds to the default.
        store.tasks.add(title, deadline = if (tab == TaskTab.Due) today else null, areaId = areaId)
        listStates[tab.ordinal].stayInPlace()
    }
    LaunchedEffect(tab) {
        add.cancel()
        selection.clear()
    }
    val selecting = selection.active
    BackHandler(selecting) { selection.clear() }
    LaunchedEffect(selecting) { if (selecting) add.cancel() }

    fun deleteSelected() {
        val chosen = selection.ids.mapNotNull(store.tasks::get)
        val subtasks = chosen.sumOf { it.subtasks.size }
        val undo = store.tasks.deleteAll(chosen.map { it.id })
        selection.clear()
        val what = chosen.singleOrNull()?.let { "“${it.title}”" } ?: count(chosen.size, "task")
        toaster.deleted(
            "Deleted $what" + if (subtasks > 0) " and ${count(subtasks, "subtask")}" else "",
            chosen.size,
            undo,
        )
    }

    DestinationScaffold(
        destination = Destination.Tasks,
        inboxCount = store.inbox.count,
        header = {
            if (selecting) {
                val groups = TaskLists.groups(store.tasks.items, tab, sort, areaId, today)
                SelectionHeader(selection.count, selection::clear, {
                    selection.selectAll(groups.flatMap { g -> g.tasks.map { it.id } })
                })
            } else {
                PageHeader("Tasks")
            }
        },
        keyboardBar = if (add.editing) ({ InlineAddKeyboardBar(add) }) else null,
        bottomBar = if (selecting) ({ SelectionBar(::deleteSelected) }) else null,
        fab = {
            NewItemFab(
                visible = tab.adds && !selecting && !add.editing,
                onClick = {
                    listStates[tab.ordinal].stayInPlace()
                    add.start()
                },
                label = newTaskLabel(tab),
            )
        },
    ) {
        TaskFilterBar(
            areas = store.areas.items,
            areaId = areaId,
            onArea = { store.areaFilter = it },
            chipScroll = chipScroll,
        )
        TaskTabRow(
            tab = tab,
            onTab = { scope.launch { pager.animateScrollToPage(it.ordinal) } },
            sort = sort,
            onSort = { sort = it },
            sortMenuOpen = sortMenu,
            onSortMenu = { sortMenu = it },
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
                areaId = areaId,
                listState = listStates[page],
                selection = selection,
                add = add,
                onOpen = onOpen,
            )
        }
    }
}

/**
 * Stays at the same index in the next layout. By default a list follows its first visible row, so it would jump to
 * the Done section after a task completed there, or hide a task added right above it.
 */
private fun LazyListState.stayInPlace() = requestScrollToItem(firstVisibleItemIndex, firstVisibleItemScrollOffset)

/**
 * One state tab's list: the not-done rows by group, the row for a new task while one is typed (Open and Due), then
 * the Done section.
 */
@Composable
private fun TaskTabPage(
    tab: TaskTab,
    sort: SortMode,
    areaId: Id?,
    listState: LazyListState,
    selection: Selection,
    add: InlineAddState,
    onOpen: (Id) -> Unit,
) {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    val today = store.today()
    val selecting = selection.active
    val groups = TaskLists.groups(store.tasks.items, tab, sort, areaId, today)
    val (doneGroups, notDoneGroups) = groups.partition { it.done }
    val drag = remember(listState) { ListDrag(listState) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val dragKeys by rememberUpdatedState(
        groups.flatMap { g ->
            g.tasks.map { it.id to TaskLists.dragKey(it, tab, sort) }
        }.toMap(),
    )

    fun LazyListScope.rows(shown: List<TaskGroup>) {
        shown.forEach { group ->
            if (group.label != null) {
                item(key = "sec:${group.key}", contentType = "sec") {
                    SectionLabel(group.label, Modifier.animateItem())
                }
            }
            items(group.tasks, key = { it.id }, contentType = { "task" }) { task ->
                val dragging = drag.key == task.id
                val key = dragKeys[task.id]
                TaskListRow(
                    task = task,
                    tab = tab,
                    listState = listState,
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
                    gesture = if (key == null) {
                        Modifier
                    } else {
                        Modifier.moveActions(
                            up = neighbours(
                                group.tasks.map { it.id },
                                task.id,
                            ) { dragKeys[it] }.first?.let { prev -> { store.tasks.reorder(task.id, prev) } },
                            down = neighbours(
                                group.tasks.map { it.id },
                                task.id,
                            ) { dragKeys[it] }.second?.let { next -> { store.tasks.reorder(task.id, next) } },
                        ).pointerInput(task.id, key) {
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
                        }
                    },
                )
            }
        }
    }

    AddRowList(
        newTaskLabel(tab),
        add,
        listState,
        Modifier.fillMaxSize(),
        showAddRow = tab.adds && !selecting,
        animateAddRow = true,
        restingRow = false,
        bottomPadding = FabClearance,
        itemsAfterAddRow = doneGroups.sumOf { it.tasks.size + 1 },
        afterAddRow = { rows(doneGroups) },
        empty = if (groups.isEmpty() && !add.editing) {
            {
                EmptyListMessage(
                    "No tasks in ${tab.label}",
                    R.drawable.empty_tasks,
                    barsAbove = TaskFilterBarHeight + TaskTabRowHeight,
                )
            }
        } else {
            null
        },
    ) {
        rows(notDoneGroups)
    }
}

private fun newTaskLabel(tab: TaskTab) = if (tab == TaskTab.Due) "New task due today" else "New task"

/** One row of a state tab, with its tab's meta, end and check action. */
@Composable
private fun TaskListRow(
    task: Task,
    tab: TaskTab,
    listState: LazyListState,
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
        if (tab == TaskTab.Backlog && deadline != null) {
            add(
                MetaPart(TaskLists.lateText(deadline, today), late = true),
            )
        }
        if (tab == TaskTab.Archived) {
            task.archivedAt?.let {
                add(MetaPart(TaskLists.archivedText(it.toLocalDateTime(), today)))
            }
        }
    }
    val kind = when {
        tab == TaskTab.Archived -> TaskRowKind.Archived
        task.completedAt != null -> TaskRowKind.Done
        else -> TaskRowKind.Open
    }
    TaskRow(
        title = task.title,
        area = store.areas.get(task.areaId),
        meta = meta,
        kind = kind,
        onClick = onOpen,
        onCheck = when {
            picked != null -> onOpen

            else -> when (kind) {
                TaskRowKind.Archived -> null

                TaskRowKind.Done -> {
                    {
                        listState.stayInPlace()
                        toaster.show("Reopened “${task.title}”", store.tasks.setCompleted(task.id, false))
                    }
                }

                TaskRowKind.Open -> {
                    {
                        listState.stayInPlace()
                        toaster.show("Completed “${task.title}”", store.tasks.setCompleted(task.id, true))
                    }
                }
            }
        },
        picked = picked,
        onLongClick = onLongClick,
        modifier = modifier,
        gesture = gesture,
        lifted = lifted,
        end = when (kind) {
            TaskRowKind.Done -> task.completedAt?.let { at ->
                { RowEndTime(TaskLists.doneText(at.toLocalDateTime(), today)) }
            }

            TaskRowKind.Archived -> {
                {
                    PillButton("Restore", GoyoIcons.Restore) {
                        toaster.show("Restored “${task.title}”", store.tasks.restore(task.id))
                    }
                }
            }

            TaskRowKind.Open -> null
        },
    )
}
