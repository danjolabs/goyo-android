package com.danjolabs.goyo.feature.memos

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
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
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.InlineAddKeyboardBar
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.PageHeader
import com.danjolabs.goyo.ui.components.SectionLabel
import com.danjolabs.goyo.ui.components.Toaster
import com.danjolabs.goyo.ui.components.focusRing
import com.danjolabs.goyo.ui.components.rememberInlineAddState
import com.danjolabs.goyo.ui.icons.Lucide
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/**
 * Memos (canvas `04-mobile-*`): the list, a memo's page and its editor. The page and the editor are full screen
 * with no bottom nav; Back leaves the editor for where it was opened from, and the page for the list.
 */
@Composable
fun MemosScreen() {
    val store = LocalGoyoStore.current
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editId by rememberSaveable { mutableStateOf<Long?>(null) }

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

/** The list: search on top, then Pinned and All by last used, then "+ Add memo" (`04-mobile-list-a`). */
@Composable
internal fun MemoList(onOpen: (Long) -> Unit, onEdit: (Long) -> Unit, initialMenuFor: Long? = null) {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    val copy = rememberCopier()
    var query by rememberSaveable { mutableStateOf("") }
    var menuFor by remember { mutableStateOf(initialMenuFor) }
    val adding = rememberInlineAddState { store.memos.addFromText(it, "") }
    val now = store.now()

    DestinationScaffold(
        destination = Destination.Memos,
        inboxCount = store.inbox.count,
        header = { PageHeader("Memos") },
        keyboardBar = if (adding.editing) ({ InlineAddKeyboardBar(adding) }) else null,
    ) {
        MemoSearchField(query, { query = it })
        val pinned = store.memos.pinned.filter { it.matches(query) }
        val others = store.memos.others.filter { it.matches(query) }

        @Composable
        fun MemoRow(m: Memo) {
            CompactRow(
                title = m.title,
                body = m.rowBody,
                time = MemoFormats.lastUsed(m.lastUsed, now),
                onClick = { onOpen(m.id) },
                onMenu = { menuFor = m.id },
                menuOpen = menuFor == m.id,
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

        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            if (pinned.isNotEmpty()) {
                item(key = "pinned") { SectionLabel("Pinned") }
                items(pinned, key = { it.id }) { MemoRow(it) }
            }
            if (others.isNotEmpty()) {
                item(key = "all") { SectionLabel("All") }
                items(others, key = { it.id }) { MemoRow(it) }
            }
            if (query.isNotBlank() && pinned.isEmpty() && others.isEmpty()) {
                item(key = "none") {
                    Text(
                        "No memos match “${query.trim()}”", Modifier.padding(16.dp),
                        style = Goyo.type.label, color = Goyo.colors.mutedForeground,
                    )
                }
            }
            item(key = "add") { AddRow("Add memo", adding) }
        }
    }
}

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

/** `.list-toolbar` with the "Search memos" input. The input draws 36 tall in a 48 dp touch row. */
@Composable
private fun MemoSearchField(query: String, onChange: (String) -> Unit) {
    val c = Goyo.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(GoyoDimens.radius)
    Column(Modifier.fillMaxWidth()) {
        BasicTextField(
            value = query,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp).height(GoyoDimens.targetMin),
            singleLine = true,
            textStyle = Goyo.type.label.copy(color = c.foreground),
            cursorBrush = SolidColor(c.foreground),
            interactionSource = interaction,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            decorationBox = { inner ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .focusRing(focused, shape, c.ringSoft)
                            .clip(shape)
                            .background(c.background)
                            .border(1.dp, if (focused) c.foreground else c.border, shape)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GoyoIcon(Lucide.Search, null, size = 16.dp, tint = c.mutedForeground)
                        Box(Modifier.weight(1f)) {
                            if (query.isEmpty()) Text("Search memos", style = Goyo.type.label, color = c.mutedForeground, maxLines = 1)
                            inner()
                        }
                    }
                }
            },
        )
        Hairline()
    }
}
