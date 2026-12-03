package com.danjolabs.goyo.feature.memos

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.components.AddRow
import com.danjolabs.goyo.ui.components.CompactRow
import com.danjolabs.goyo.ui.components.Destination
import com.danjolabs.goyo.ui.components.DestinationScaffold
import com.danjolabs.goyo.ui.components.InlineAddKeyboardBar
import com.danjolabs.goyo.ui.components.PageHeader
import com.danjolabs.goyo.ui.components.SectionLabel
import com.danjolabs.goyo.ui.components.rememberInlineAddState

/** Memos (canvas `04-mobile-*`). Starter from prototype/main; the memos branch builds the real screen. */
@Composable
fun MemosScreen() {
    val store = LocalGoyoStore.current
    val adding = rememberInlineAddState { store.memos.addFromText(it, "") }
    DestinationScaffold(
        destination = Destination.Memos,
        inboxCount = store.inbox.count,
        header = { PageHeader("Memos") },
        keyboardBar = if (adding.editing) ({ InlineAddKeyboardBar(adding) }) else null,
    ) {
        val (pinned, rest) = store.memos.items.partition { it.pinned }
        LazyColumn {
            item { SectionLabel("Pinned") }
            items(pinned, key = { it.id }) { m ->
                CompactRow(m.title, "", Formats.listTime(m.lastUsed, store.now()), onClick = {}, onMenu = {})
            }
            item { SectionLabel("All") }
            items(rest, key = { it.id }) { m ->
                CompactRow(m.title, "", Formats.listTime(m.lastUsed, store.now()), onClick = {}, onMenu = {})
            }
            item(key = "add") { AddRow("Add memo", adding) }
        }
    }
}
