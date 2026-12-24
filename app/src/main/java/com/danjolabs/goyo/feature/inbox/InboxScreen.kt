package com.danjolabs.goyo.feature.inbox

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.danjolabs.goyo.R
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.inbox.InboxItem
import com.danjolabs.goyo.data.inbox.MoveTarget
import com.danjolabs.goyo.data.inbox.indexAfterRemoval
import com.danjolabs.goyo.data.memos.Memo
import com.danjolabs.goyo.feature.inbox.components.MoveToAppointmentDialog
import com.danjolabs.goyo.feature.inbox.components.MoveToTaskDialog
import com.danjolabs.goyo.feature.inbox.logic.InboxFormats
import com.danjolabs.goyo.feature.memos.MemoEditScreen
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.LocalAppNavigator
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.components.AddButton
import com.danjolabs.goyo.ui.components.AddRowList
import com.danjolabs.goyo.ui.components.CompactRow
import com.danjolabs.goyo.ui.components.DestinationScaffold
import com.danjolabs.goyo.ui.components.EditDeleteSwipe
import com.danjolabs.goyo.ui.components.EmptyListMessage
import com.danjolabs.goyo.ui.components.FabClearance
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuDivider
import com.danjolabs.goyo.ui.components.GoyoMenuGroup
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.InlineAddKeyboardBar
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.NewItemFab
import com.danjolabs.goyo.ui.components.PageHeader
import com.danjolabs.goyo.ui.components.Selection
import com.danjolabs.goyo.ui.components.SelectionBar
import com.danjolabs.goyo.ui.components.SelectionHeader
import com.danjolabs.goyo.ui.components.count
import com.danjolabs.goyo.ui.components.jsonSaver
import com.danjolabs.goyo.ui.components.rememberInlineAddState
import com.danjolabs.goyo.ui.components.rememberSelection
import com.danjolabs.goyo.ui.icons.GoyoIcons
import kotlinx.coroutines.launch

/**
 * Inbox. Shows the list, the
 * full-screen item page for [pageId], or the edit screen for [editId]. Back from the page or the edit screen returns
 * to where it came from. [initialPageId] and [initialEditId] open straight on the page or the edit screen
 * (screenshot tests).
 */
@Composable
fun InboxScreen(initialPageId: Id? = null, initialEditId: Id? = null) {
    val store = LocalGoyoStore.current
    val nav = LocalAppNavigator.current
    var pageId by rememberSaveable { mutableStateOf(initialPageId) }
    var editId by rememberSaveable { mutableStateOf(initialEditId) }
    LaunchedEffect(nav.request) {
        when (val r = nav.request) {
            is OpenRequest.InboxItem -> {
                editId = null
                pageId = r.id
                nav.request = null
            }

            // Back to the list, which starts the add row and clears the request.
            OpenRequest.NewInboxItem -> {
                editId = null
                pageId = null
            }

            else -> Unit
        }
    }
    // Move to: the item, the target, and where the item was (so the item page can show the next one after).
    var movingId by rememberSaveable { mutableStateOf<Id?>(null) }
    var movingTarget by rememberSaveable { mutableStateOf<MoveTarget?>(null) }
    var movingIndex by rememberSaveable { mutableIntStateOf(-1) }
    val toaster = LocalToaster.current
    val moving = movingId?.let(store.inbox::get)
    fun startMove(id: Id, target: MoveTarget) {
        movingId = id
        movingTarget = target
        movingIndex = store.inbox.indexOf(id)
    }
    fun endMove() {
        movingId = null
        movingTarget = null
    }
    fun moved(target: MoveTarget, undo: () -> Unit) {
        if (pageId == movingId) {
            pageId = indexAfterRemoval(movingIndex, store.inbox.count)?.let { store.inbox.items[it].id }
        }
        endMove()
        toaster.show(InboxFormats.moved(target), undo)
    }

    val editing = editId?.let(store.inbox::get)
    when {
        moving != null && movingTarget == MoveTarget.Memo -> {
            val draft = rememberSaveable(moving.id, saver = jsonSaver(Memo.serializer())) {
                store.memos.draft(moving.title, moving.body)
            }
            MemoEditScreen(
                memo = draft,
                onCancel = ::endMove,
                onSave = { memo -> moved(MoveTarget.Memo, store.inbox.moveToMemo(moving.id, memo)) },
                isNew = true,
            )
        }

        editing != null -> InboxEditScreen(
            item = editing,
            onDone = { edited ->
                if (edited != null) store.inbox.update(edited)
                editId = null
            },
        )

        pageId != null -> InboxItemScreen(
            startId = pageId!!,
            onCurrentChange = { pageId = it },
            onEdit = { editId = it },
            onMove = ::startMove,
            onClose = { pageId = null },
        )

        else -> InboxList(onOpen = { pageId = it }, onEdit = { editId = it }, onMove = ::startMove)
    }
    if (moving != null) {
        when (movingTarget) {
            MoveTarget.Task -> MoveToTaskDialog(moving, { moved(MoveTarget.Task, it) }, ::endMove)
            MoveTarget.Appointment -> MoveToAppointmentDialog(moving, { moved(MoveTarget.Appointment, it) }, ::endMove)
            MoveTarget.Memo, null -> Unit
        }
    }
}

/**
 * Compact rows, ⋮ menu, both swipes, Undo toast and the inline add row. Oldest first, so the
 * newest items sit right above "+ Add item". The add row follows the last item, and sticks above the nav when the
 * list is longer than the screen ([AddRowList]). The list opens scrolled to the end and follows each new item.
 *
 * Multi-select: long-press a row to pick it; the header becomes "N selected", rows show
 * checkboxes instead of ⋮, swipes and "+ Add item" go away, and the nav gives way to the Delete bar.
 */
@Composable
internal fun InboxList(
    onOpen: (Id) -> Unit,
    onEdit: (Id) -> Unit,
    onMove: (Id, MoveTarget) -> Unit,
    selection: Selection = rememberSelection(),
) {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    // Opens at the end: the add row's index is the item count.
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = store.inbox.count)
    val scope = rememberCoroutineScope()
    val adding = rememberInlineAddState {
        store.inbox.add(it)
        scope.launch { listState.animateScrollToItem(store.inbox.count) }
    }
    var menuFor by rememberSaveable { mutableStateOf<Id?>(null) }
    val selecting = selection.active
    BackHandler(selecting) { selection.clear() }
    LaunchedEffect(selecting) {
        if (selecting) {
            adding.cancel()
            menuFor = null
        }
    }
    val nav = LocalAppNavigator.current
    LaunchedEffect(nav.request) {
        if (nav.request == OpenRequest.NewInboxItem) {
            selection.clear()
            listState.scrollToItem(store.inbox.count)
            adding.start()
            nav.request = null
        }
    }

    fun deleteSelected() {
        val ids = selection.ids.toList()
        val only = ids.singleOrNull()?.let(store.inbox::get)
        val undo = store.inbox.deleteAll(ids)
        selection.clear()
        toaster.show(if (only != null) InboxFormats.deleted(only) else "Deleted ${count(ids.size, "item")}", undo)
    }

    DestinationScaffold(
        destination = Destination.Inbox,
        inboxCount = store.inbox.count,
        header = {
            if (selecting) {
                SelectionHeader(selection.count, selection::clear, {
                    selection.selectAll(store.inbox.items.map { it.id })
                })
            } else {
                PageHeader("Inbox")
            }
        },
        keyboardBar = if (adding.editing) ({ InlineAddKeyboardBar(adding) }) else null,
        bottomBar = if (selecting) ({ SelectionBar(::deleteSelected) }) else null,
        fab = { NewItemFab(visible = !selecting && !adding.editing) },
    ) {
        val rows = store.inbox.items
        AddRowList(
            "Add item",
            adding,
            listState,
            Modifier.weight(1f),
            showAddRow = !selecting,
            bottomPadding = FabClearance,
            empty = if (rows.isEmpty() && !adding.editing) {
                (
                    {
                        EmptyListMessage("Nothing to triage", R.drawable.empty_inbox) { AddButton("Add item", adding) }
                    }
                    )
            } else {
                null
            },
        ) {
            items(rows, key = { it.id }) { item ->
                InboxRow(
                    item = item,
                    picked = selection.picked(item.id),
                    menuOpen = menuFor == item.id,
                    onMenu = { menuFor = if (it) item.id else null },
                    onOpen = { if (selecting) selection.toggle(item.id) else onOpen(item.id) },
                    onLongClick = { selection.toggle(item.id) },
                    onEdit = { onEdit(item.id) },
                    onDelete = { toaster.show(InboxFormats.deleted(item), store.inbox.delete(item.id)) },
                    onMove = { target -> onMove(item.id, target) },
                )
            }
        }
    }
}

@Composable
private fun InboxRow(
    item: InboxItem,
    picked: Boolean?,
    menuOpen: Boolean,
    onMenu: (Boolean) -> Unit,
    onOpen: () -> Unit,
    onLongClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMove: (MoveTarget) -> Unit,
) {
    val store = LocalGoyoStore.current
    EditDeleteSwipe(onEdit, onDelete, enabled = picked == null) {
        CompactRow(
            title = item.title,
            body = InboxFormats.firstLine(item.body),
            time = Formats.listTime(item.createdAt.toLocalDateTime(), store.now()),
            onClick = onOpen,
            onMenu = { onMenu(true) },
            menuOpen = menuOpen,
            picked = picked,
            onLongClick = onLongClick,
            menu = {
                GoyoMenu(expanded = menuOpen, onDismiss = { onMenu(false) }) {
                    MoveToItems {
                        onMenu(false)
                        onMove(it)
                    }
                    GoyoMenuDivider()
                    GoyoMenuItem("Edit", {
                        onMenu(false)
                        onEdit()
                    }, GoyoIcons.Edit)
                    GoyoMenuItem("Delete", {
                        onMenu(false)
                        onDelete()
                    }, GoyoIcons.Delete, danger = true)
                }
            },
        )
    }
}

/** The "Move to" group of the row menu and the item bar's ▾ menu. */
@Composable
internal fun MoveToItems(onMove: (MoveTarget) -> Unit) {
    GoyoMenuGroup("Move to")
    GoyoMenuItem("Task", { onMove(MoveTarget.Task) }, GoyoIcons.Tasks)
    GoyoMenuItem("Appointment", { onMove(MoveTarget.Appointment) }, GoyoIcons.Appointments)
    GoyoMenuItem("Memo", { onMove(MoveTarget.Memo) }, GoyoIcons.Memos)
}
