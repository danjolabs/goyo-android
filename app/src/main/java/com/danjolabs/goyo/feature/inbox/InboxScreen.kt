package com.danjolabs.goyo.feature.inbox

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.MoveTarget
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.components.AddRow
import com.danjolabs.goyo.ui.components.Destination
import com.danjolabs.goyo.ui.components.DestinationScaffold
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuDivider
import com.danjolabs.goyo.ui.components.GoyoMenuGroup
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.CompactRow
import com.danjolabs.goyo.ui.components.InlineAddKeyboardBar
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.PageHeader
import com.danjolabs.goyo.ui.components.SwipeAction
import com.danjolabs.goyo.ui.components.SwipeRow
import com.danjolabs.goyo.ui.components.rememberInlineAddState
import com.danjolabs.goyo.ui.icons.Lucide

/**
 * Inbox list (canvas `02-mobile-list-*`). Starter from prototype/main: rows, ⋮ menu, both swipes, Undo toast and
 * the inline add row. The inbox branch adds the item page and the edit screen.
 */
@Composable
fun InboxScreen() {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    val adding = rememberInlineAddState { store.inbox.add(it) }
    var menuFor by rememberSaveable { mutableStateOf<Long?>(null) }
    DestinationScaffold(
        destination = Destination.Inbox,
        inboxCount = store.inbox.count,
        header = { PageHeader("Inbox") },
        keyboardBar = if (adding.editing) ({ InlineAddKeyboardBar(adding) }) else null,
    ) {
        LazyColumn {
            items(store.inbox.items, key = { it.id }) { item ->
                fun delete() {
                    val undo = store.inbox.delete(item.id)
                    toaster.show("Deleted “${item.title}”", undo)
                }
                fun move(target: MoveTarget) {
                    val undo = store.inbox.moveTo(item.id, target)
                    toaster.show("Moved to ${target.name}s", undo)
                }
                SwipeRow(
                    startAction = SwipeAction("Edit", Lucide.Pencil, destructive = false) { /* the inbox branch opens the edit screen */ },
                    endAction = SwipeAction("Delete", Lucide.Trash2, destructive = true, ::delete),
                ) {
                    CompactRow(
                        title = item.title,
                        body = item.body.lineSequence().firstOrNull().orEmpty(),
                        time = Formats.listTime(item.capturedAt, store.now()),
                        onClick = { /* the inbox branch opens the item page */ },
                        onMenu = { menuFor = item.id },
                        menuOpen = menuFor == item.id,
                        menu = {
                            GoyoMenu(expanded = menuFor == item.id, onDismiss = { menuFor = null }) {
                                GoyoMenuGroup("Move to")
                                GoyoMenuItem("Task", { menuFor = null; move(MoveTarget.Task) }, Lucide.ListChecks)
                                GoyoMenuItem("Plan", { menuFor = null; move(MoveTarget.Plan) }, Lucide.CalendarDays)
                                GoyoMenuItem("Memo", { menuFor = null; move(MoveTarget.Memo) }, Lucide.NotebookPen)
                                GoyoMenuDivider()
                                GoyoMenuItem("Edit", { menuFor = null }, Lucide.Pencil)
                                GoyoMenuItem("Delete", { menuFor = null; delete() }, Lucide.Trash2, danger = true)
                            }
                        },
                    )
                }
            }
            item(key = "add") { AddRow("Add item", adding) }
        }
    }
}
