package com.danjolabs.goyo.feature.memos

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import com.danjolabs.goyo.ui.components.LocalAppNavigator
import com.danjolabs.goyo.ui.components.OpenRequest
import com.danjolabs.goyo.ui.components.Selection
import com.danjolabs.goyo.ui.components.SelectionBar
import com.danjolabs.goyo.ui.components.SelectionHeader
import com.danjolabs.goyo.ui.components.count
import com.danjolabs.goyo.ui.components.rememberSelection
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import com.danjolabs.goyo.ui.components.ListDrag
import com.danjolabs.goyo.ui.components.StickyAddList
import com.danjolabs.goyo.ui.components.addRowItem
import com.danjolabs.goyo.ui.components.detectLongPressDrag
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.Memo
import com.danjolabs.goyo.ui.components.AddRow
import com.danjolabs.goyo.ui.components.CompactRow
import com.danjolabs.goyo.ui.components.Destination
import com.danjolabs.goyo.ui.components.DestinationScaffold
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuDivider
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.HGap
import com.danjolabs.goyo.ui.components.InlineAddKeyboardBar
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.PageHeader
import com.danjolabs.goyo.ui.components.Toaster
import com.danjolabs.goyo.ui.components.rememberInlineAddState
import com.danjolabs.goyo.ui.icons.Lucide
import com.danjolabs.goyo.ui.theme.Goyo

/**
 * Memos (canvas `04-mobile-*`): the list, a memo's page and its editor. The page and the editor are full screen
 * with no bottom nav; Back leaves the editor for where it was opened from, and the page for the list.
 */
@Composable
fun MemosScreen() {
    val store = LocalGoyoStore.current
    val nav = LocalAppNavigator.current
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editId by rememberSaveable { mutableStateOf<Long?>(null) }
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
        editing != null -> MemoEditorScreen(
            memo = editing,
            onCancel = { editId = null },
            onSave = { store.memos.update(it); editId = null },
        )
        open != null -> {
            BackHandler { openId = null }
            MemoPage(
                memo = open,
                onBack = { openId = null },
                onEdit = { editId = open.id },
                onDeleted = { openId = null },
            )
        }
        else -> MemoList(
            onOpen = { store.memos.touch(it); openId = it },
            onEdit = { editId = it },
        )
    }
}

/**
 * The list (`04-mobile-list-a`): pinned memos first (pin icon before the title), then the rest. Each part keeps a
 * fixed order, oldest first like the inbox, so a new memo lands right above "+ Add memo"; long-press and drag a row
 * to move it within its part. The add row follows the last memo and sticks above the nav when the list is longer
 * than the screen ([StickyAddList]). No headings and no search box: search is the top bar's icon.
 * Multi-select (`04-mobile-multi-select-*`) works as in Tasks: long-press a row and let go.
 */
@Composable
internal fun MemoList(
    onOpen: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    initialMenuFor: Long? = null,
    selection: Selection = rememberSelection(),
) {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    val copy = rememberCopier()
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
    LaunchedEffect(selecting) { if (selecting) { adding.cancel(); menuFor = null } }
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
    ) {
        StickyAddList(
            listState, addKey = if (selecting) null else ADD_KEY, addIndex = memos.size, state = adding,
            modifier = Modifier.fillMaxWidth().weight(1f),
            addRow = { AddRow("Add memo", adding, it) },
        ) { pinned ->
            LazyColumn(Modifier.fillMaxSize(), state = listState) {
                items(memos, key = { it.id }) { m ->
                    val dragging = drag.key == m.id
                    val key = dragKeys.getValue(m.id)
                    CompactRow(
                        title = m.title,
                        body = m.rowBody,
                        time = MemoFormats.lastUsed(m.lastUsed, now),
                        onClick = { if (selecting) selection.toggle(m.id) else onOpen(m.id) },
                        onMenu = { menuFor = m.id },
                        menuOpen = menuFor == m.id,
                        picked = selection.picked(m.id),
                        lifted = dragging,
                        modifier = if (dragging) {
                            Modifier.zIndex(1f).graphicsLayer { translationY = drag.displacement }
                        } else {
                            Modifier.animateItem()
                        },
                        gesture = Modifier.pointerInput(m.id, key) {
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
                        leading = if (m.pinned) ({
                            GoyoIcon(Lucide.Pin, "Pinned", size = 13.dp, tint = Goyo.colors.mutedForeground)
                            HGap(4.dp)
                        }) else null,
                        menu = {
                            MemoMenu(
                                memo = m,
                                expanded = menuFor == m.id,
                                onDismiss = { menuFor = null },
                                onCopyAll = { copy(m.title, m.copyAllText()); store.memos.touch(m.id); copiedToast(toaster, m.title) },
                                onEdit = { onEdit(m.id) },
                                onDelete = { deleteWithUndo(m, toaster, store.memos::delete) },
                                onPin = { store.memos.togglePin(m.id) },
                            )
                        },
                    )
                }
                if (!selecting) addRowItem(ADD_KEY, pinned) { AddRow("Add memo", adding, it) }
            }
        }
    }
}

private const val ADD_KEY = "add"

/** The ⋮ menu (`memoMenu`): Unpin or Pin, Copy all, then Edit and Delete. */
@Composable
internal fun MemoMenu(
    memo: Memo,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onCopyAll: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPin: () -> Unit,
) {
    GoyoMenu(expanded, onDismiss) {
        GoyoMenuItem(if (memo.pinned) "Unpin" else "Pin", { onDismiss(); onPin() }, icon = Lucide.Pin)
        GoyoMenuItem("Copy all", { onDismiss(); onCopyAll() }, icon = Lucide.Copy)
        GoyoMenuDivider()
        GoyoMenuItem("Edit", { onDismiss(); onEdit() }, icon = Lucide.Pencil)
        GoyoMenuItem("Delete", { onDismiss(); onDelete() }, icon = Lucide.Trash2, danger = true)
    }
}

/** Deletes with an Undo toast: there is no Trash (design README Q9). */
internal fun deleteWithUndo(memo: Memo, toaster: Toaster, delete: (Long) -> () -> Unit) {
    val undo = delete(memo.id)
    toaster.show("Deleted “${memo.title}”", onUndo = undo)
}

/** Android 13+ previews the clipboard itself, so Goyo adds nothing there (spec §6.3); older versions get a toast. */
internal fun copiedToast(toaster: Toaster, title: String) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) toaster.show("Copied “$title”", onUndo = null)
}
