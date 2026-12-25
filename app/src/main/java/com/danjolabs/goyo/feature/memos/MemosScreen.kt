package com.danjolabs.goyo.feature.memos

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.danjolabs.goyo.R
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.memos.Memo
import com.danjolabs.goyo.feature.memos.components.rowBody
import com.danjolabs.goyo.feature.memos.logic.MemoFormats
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.LocalAppNavigator
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.ui.components.AddButton
import com.danjolabs.goyo.ui.components.AddRowList
import com.danjolabs.goyo.ui.components.CompactRow
import com.danjolabs.goyo.ui.components.DestinationScaffold
import com.danjolabs.goyo.ui.components.EditDeleteSwipe
import com.danjolabs.goyo.ui.components.EmptyListMessage
import com.danjolabs.goyo.ui.components.FabClearance
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuDivider
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.HGap
import com.danjolabs.goyo.ui.components.InlineAddKeyboardBar
import com.danjolabs.goyo.ui.components.ListDrag
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.NewItemFab
import com.danjolabs.goyo.ui.components.PageHeader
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
import com.danjolabs.goyo.ui.theme.Goyo
import kotlinx.coroutines.launch

/**
 * Memos: the list, a memo's page and its editor. The page and the editor are full screen
 * with no bottom nav; Back leaves the editor for where it was opened from, and the page for the list.
 */
@Composable
fun MemosScreen() {
    val store = LocalGoyoStore.current
    val nav = LocalAppNavigator.current
    var openId by rememberSaveable { mutableStateOf<Id?>(null) }
    var editId by rememberSaveable { mutableStateOf<Id?>(null) }
    LaunchedEffect(nav.request) {
        (nav.request as? OpenRequest.Memo)?.let {
            store.memos.touch(it.id)
            editId = null
            openId = it.id
            nav.request = null
        }
    }

    val editing = editId?.let { store.memos.get(it) }
    val open = openId?.let { store.memos.get(it) }
    when {
        editing != null -> MemoEditScreen(
            memo = editing,
            onCancel = { editId = null },
            onSave = {
                store.memos.update(it)
                editId = null
            },
        )

        open != null -> {
            BackHandler { openId = null }
            MemoScreen(
                memo = open,
                onBack = { openId = null },
                onEdit = { editId = open.id },
                onDeleted = { openId = null },
            )
        }

        else -> MemoList(
            onOpen = {
                store.memos.touch(it)
                openId = it
            },
            onEdit = { editId = it },
        )
    }
}

/**
 * The list: pinned memos first (pin icon before the title), then the rest. Each part keeps a
 * fixed order, oldest first like the inbox, so a new memo lands right above "+ Add memo"; long-press and drag a row
 * to move it within its part. The add row follows the last memo and sticks above the nav when the list is longer
 * than the screen ([AddRowList]). No headings and no search box: search is the top bar's icon.
 * Multi-select works as in Tasks: long-press a row and let go.
 * Swipe right to edit, left to delete, as in the inbox; not while selecting or dragging.
 */
@Composable
internal fun MemoList(
    onOpen: (Id) -> Unit,
    onEdit: (Id) -> Unit,
    initialMenuFor: Id? = null,
    selection: Selection = rememberSelection(),
) {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    var menuFor by remember { mutableStateOf(initialMenuFor) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val adding = rememberInlineAddState {
        store.memos.addFromText(it, "")
        scope.launch { listState.animateScrollToItem(store.memos.items.size) }
    }
    val now = store.now()
    val selecting = selection.active
    BackHandler(selecting) { selection.clear() }
    LaunchedEffect(selecting) {
        if (selecting) {
            adding.cancel()
            menuFor = null
        }
    }
    val memos = store.memos.pinned + store.memos.others
    val drag = remember(listState) { ListDrag(listState) }
    val haptics = LocalHapticFeedback.current
    val dragKeys by rememberUpdatedState(memos.associate { it.id to if (it.pinned) "pinned" else "others" })

    fun deleteSelected() {
        val ids = selection.ids.toList()
        val only = ids.singleOrNull()?.let(store.memos::get)
        val undo = store.memos.deleteAll(ids)
        selection.clear()
        toaster.show(if (only != null) "Deleted “${only.title}”" else "Deleted ${count(ids.size, "memo")}", undo)
    }

    DestinationScaffold(
        destination = Destination.Memos,
        inboxCount = store.inbox.count,
        header = {
            if (selecting) {
                SelectionHeader(selection.count, selection::clear, { selection.selectAll(memos.map { it.id }) })
            } else {
                PageHeader("Memos")
            }
        },
        keyboardBar = if (adding.editing) ({ InlineAddKeyboardBar(adding) }) else null,
        bottomBar = if (selecting) ({ SelectionBar(::deleteSelected) }) else null,
        fab = { NewItemFab(visible = !selecting && !adding.editing) },
    ) {
        AddRowList(
            "Add memo",
            adding,
            listState,
            Modifier.fillMaxWidth().weight(1f),
            showAddRow = !selecting,
            bottomPadding = FabClearance,
            empty = if (memos.isEmpty() && !adding.editing) {
                (
                    {
                        EmptyListMessage("No memos yet", R.drawable.empty_memos) { AddButton("Add memo", adding) }
                    }
                    )
            } else {
                null
            },
        ) {
            items(memos, key = { it.id }) { m ->
                val dragging = drag.key == m.id
                val key = dragKeys.getValue(m.id)
                EditDeleteSwipe(
                    onEdit = { onEdit(m.id) },
                    onDelete = { deleteWithUndo(m, toaster, store.memos::delete) },
                    modifier = if (dragging) {
                        Modifier.zIndex(1f).graphicsLayer { translationY = drag.displacement }
                    } else {
                        Modifier.animateItem()
                    },
                    enabled = !selecting && drag.key == null,
                ) {
                    CompactRow(
                        title = m.title,
                        body = m.rowBody,
                        time = MemoFormats.lastUsed(m.lastUsedAt.toLocalDateTime(), now),
                        onClick = { if (selecting) selection.toggle(m.id) else onOpen(m.id) },
                        onMenu = { menuFor = m.id },
                        menuOpen = menuFor == m.id,
                        picked = selection.picked(m.id),
                        lifted = dragging,
                        gesture = Modifier.moveActions(
                            up = neighbours(
                                memos.map { it.id },
                                m.id,
                            ) { dragKeys[it] }.first?.let { prev -> { store.memos.reorder(m.id, prev) } },
                            down = neighbours(
                                memos.map { it.id },
                                m.id,
                            ) { dragKeys[it] }.second?.let { next -> { store.memos.reorder(m.id, next) } },
                        ).pointerInput(m.id, key) {
                            detectLongPressDrag(
                                onStart = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    menuFor = null
                                    drag.start(m.id, key)
                                },
                                onDrag = { _, d ->
                                    drag.drag(d.y, { dragKeys[it] }) { from, to ->
                                        val first = listState.firstVisibleItemIndex
                                        val firstOffset = listState.firstVisibleItemScrollOffset
                                        store.memos.reorder(from, to)
                                        // Keep the list still when the first visible row is the one that moved.
                                        scope.launch { listState.scrollToItem(first, firstOffset) }
                                    }
                                },
                                onEnd = { drag.end() },
                                onRelease = { selection.toggle(m.id) },
                            )
                        },
                        leading = if (m.pinned) {
                            (
                                {
                                    GoyoIcon(GoyoIcons.Pin, "Pinned", size = 13.dp, tint = Goyo.colors.mutedForeground)
                                    HGap(4.dp)
                                }
                                )
                        } else {
                            null
                        },
                        menu = {
                            MemoMenu(
                                memo = m,
                                expanded = menuFor == m.id,
                                onDismiss = { menuFor = null },
                                onEdit = { onEdit(m.id) },
                                onDelete = { deleteWithUndo(m, toaster, store.memos::delete) },
                                onPin = { store.memos.togglePin(m.id) },
                            )
                        },
                    )
                }
            }
        }
    }
}

/** The ⋮ menu (`memoMenu`): Unpin or Pin, then Edit and Delete. */
@Composable
internal fun MemoMenu(
    memo: Memo,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPin: () -> Unit,
) {
    GoyoMenu(expanded, onDismiss) {
        GoyoMenuItem(if (memo.pinned) "Unpin" else "Pin", {
            onDismiss()
            onPin()
        }, icon = GoyoIcons.Pin)
        GoyoMenuDivider()
        GoyoMenuItem("Edit", {
            onDismiss()
            onEdit()
        }, icon = GoyoIcons.Edit)
        GoyoMenuItem("Delete", {
            onDismiss()
            onDelete()
        }, icon = GoyoIcons.Delete, danger = true)
    }
}

/** Deletes with an Undo toast. */
internal fun deleteWithUndo(memo: Memo, toaster: Toaster, delete: (Id) -> () -> Unit) {
    val undo = delete(memo.id)
    toaster.show("Deleted “${memo.title}”", onUndo = undo)
}
