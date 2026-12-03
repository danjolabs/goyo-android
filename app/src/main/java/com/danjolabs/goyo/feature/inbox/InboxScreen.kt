package com.danjolabs.goyo.feature.inbox

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.danjolabs.goyo.data.InboxItem
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.MoveTarget
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.components.AddRow
import com.danjolabs.goyo.ui.components.CompactRow
import com.danjolabs.goyo.ui.components.Destination
import com.danjolabs.goyo.ui.components.DestinationScaffold
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuDivider
import com.danjolabs.goyo.ui.components.GoyoMenuGroup
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.InlineAddKeyboardBar
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.PageHeader
import com.danjolabs.goyo.ui.components.SwipeAction
import com.danjolabs.goyo.ui.components.SwipeRow
import com.danjolabs.goyo.ui.components.rememberInlineAddState
import com.danjolabs.goyo.ui.icons.Lucide

/**
 * Inbox (canvas `02-mobile-list-*` and `02-mobile-item-page-*`). Shows the list, the full-screen item page for
 * [pageId], or the edit screen for [editId]. Back from the page or the edit screen returns to where it came from.
 * [initialPageId] and [initialEditId] open straight on the page or the edit screen (screenshot tests).
 */
@Composable
fun InboxScreen(initialPageId: Long? = null, initialEditId: Long? = null) {
    val store = LocalGoyoStore.current
    var pageId by rememberSaveable { mutableStateOf(initialPageId) }
    var editId by rememberSaveable { mutableStateOf(initialEditId) }
    val editing = editId?.let(store.inbox::get)
    when {
        editing != null -> InboxEditScreen(
            item = editing,
            onDone = { edited ->
                if (edited != null) store.inbox.update(edited)
                editId = null
            },
        )
        pageId != null -> InboxItemPage(
            startId = pageId!!,
            onCurrentChange = { pageId = it },
            onEdit = { editId = it },
            onClose = { pageId = null },
        )
        else -> InboxList(onOpen = { pageId = it }, onEdit = { editId = it })
    }
}

/**
 * `02-mobile-list-a…f`: compact rows, ⋮ menu, both swipes, Undo toast and the inline add row. Oldest first, so the
 * newest items sit right above "+ Add item", which stays pinned under the list. The list opens scrolled to the end
 * and follows each new item.
 */
@Composable
private fun InboxList(onOpen: (Long) -> Unit, onEdit: (Long) -> Unit) {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (store.inbox.count - 1).coerceAtLeast(0))
    val scope = rememberCoroutineScope()
    val adding = rememberInlineAddState {
        store.inbox.add(it)
        scope.launch { listState.animateScrollToItem(store.inbox.count - 1) }
    }
    var menuFor by rememberSaveable { mutableStateOf<Long?>(null) }
    DestinationScaffold(
        destination = Destination.Inbox,
        inboxCount = store.inbox.count,
        header = { PageHeader("Inbox") },
        keyboardBar = if (adding.editing) ({ InlineAddKeyboardBar(adding) }) else null,
    ) {
        LazyColumn(Modifier.weight(1f), state = listState) {
            items(store.inbox.items, key = { it.id }) { item ->
                InboxRow(
                    item = item,
                    menuOpen = menuFor == item.id,
                    onMenu = { menuFor = if (it) item.id else null },
                    onOpen = { onOpen(item.id) },
                    onEdit = { onEdit(item.id) },
                    onDelete = { toaster.show(InboxFormats.deleted(item), store.inbox.delete(item.id)) },
                    onMove = { target -> toaster.show(InboxFormats.moved(target), store.inbox.moveTo(item.id, target)) },
                )
            }
        }
        AddRow("Add item", adding)
    }
}

@Composable
private fun InboxRow(
    item: InboxItem,
    menuOpen: Boolean,
    onMenu: (Boolean) -> Unit,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMove: (MoveTarget) -> Unit,
) {
    val store = LocalGoyoStore.current
    SwipeRow(
        startAction = SwipeAction("Edit", Lucide.Pencil, destructive = false, onEdit),
        endAction = SwipeAction("Delete", Lucide.Trash2, destructive = true, onDelete),
    ) {
        CompactRow(
            title = item.title,
            body = InboxFormats.firstLine(item.body),
            time = Formats.listTime(item.capturedAt, store.now()),
            onClick = onOpen,
            onMenu = { onMenu(true) },
            menuOpen = menuOpen,
            menu = {
                GoyoMenu(expanded = menuOpen, onDismiss = { onMenu(false) }) {
                    MoveToItems { onMenu(false); onMove(it) }
                    GoyoMenuDivider()
                    GoyoMenuItem("Edit", { onMenu(false); onEdit() }, Lucide.Pencil)
                    GoyoMenuItem("Delete", { onMenu(false); onDelete() }, Lucide.Trash2, danger = true)
                }
            },
        )
    }
}

/** The "Move to" group of the row menu and the item bar's ▾ menu (`rowMenu` on the canvas). */
@Composable
internal fun MoveToItems(onMove: (MoveTarget) -> Unit) {
    GoyoMenuGroup("Move to")
    GoyoMenuItem("Task", { onMove(MoveTarget.Task) }, Lucide.ListChecks)
    GoyoMenuItem("Plan", { onMove(MoveTarget.Plan) }, Lucide.CalendarDays)
    GoyoMenuItem("Memo", { onMove(MoveTarget.Memo) }, Lucide.NotebookPen)
}
