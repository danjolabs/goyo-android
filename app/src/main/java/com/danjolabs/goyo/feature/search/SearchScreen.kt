package com.danjolabs.goyo.feature.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.feature.search.logic.Search
import com.danjolabs.goyo.feature.search.logic.SearchHit
import com.danjolabs.goyo.feature.search.logic.SearchStore
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.LocalAppNavigator
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.ui.components.ActionRow
import com.danjolabs.goyo.ui.components.CompactRow
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.SectionLabel
import com.danjolabs.goyo.ui.components.count
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/**
 * The search screen, opened by the top bar's search icon on [from]. A focused
 * pill search bar with ← and ✕ and the keyboard up; results from [from]'s store as you type, then a
 * "Search everywhere for “…”" row that switches to every store (Memos, Appointments, Tasks, Inbox). Tapping a result
 * opens it in its destination.
 */
@Composable
fun SearchScreen(from: Destination, onClose: () -> Unit, initialQuery: String = "") {
    val store = LocalGoyoStore.current
    val nav = LocalAppNavigator.current
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    val scope = Search.scopeOf(from)
    var everywhere by rememberSaveable { mutableStateOf(scope == null) }
    BackHandler(onBack = onClose)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    fun open(hit: SearchHit) {
        when (hit.store) {
            SearchStore.Memos -> nav.open(Destination.Memos, OpenRequest.Memo(hit.id))
            SearchStore.Tasks -> nav.open(Destination.Tasks, OpenRequest.Task(hit.id))
            SearchStore.Inbox -> nav.open(Destination.Inbox, OpenRequest.InboxItem(hit.id))
            SearchStore.Appointments -> nav.open(Destination.Appointments, OpenRequest.AppointmentGroup(hit.id))
        }
        onClose()
    }

    val c = Goyo.colors
    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding().imePadding()) {
        Box(
            Modifier.fillMaxWidth().heightIn(min = GoyoDimens.headerHeight).padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            SearchBar(query, { query = it }, onBack = onClose, modifier = Modifier.focusRequester(focus))
        }
        val groups = when {
            query.isBlank() -> emptyList()
            everywhere || scope == null -> Search.everywhere(store, query)
            else -> listOf(scope to Search.find(store, query, scope))
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(Modifier.fillMaxSize()) {
                groups.forEach { (where, hits) ->
                    item(key = "sec:$where") { SectionLabel(where.label) }
                    if (hits.isEmpty()) {
                        item(key = "none:$where") {
                            Text(
                                "No ${where.label.lowercase()} match",
                                Modifier.padding(horizontal = GoyoDimens.gutter, vertical = 8.dp),
                                style = Goyo.type.label,
                                color = c.mutedForeground,
                            )
                        }
                    }
                    items(hits, key = { "${it.store}:${it.id}" }) { hit ->
                        CompactRow(hit.title, hit.body, hit.end, onClick = { open(hit) }, onMenu = null)
                    }
                }
                if (query.isNotBlank() && !everywhere && scope != null) {
                    item(key = "everywhere") {
                        ActionRow(
                            GoyoIcons.Search,
                            "Search everywhere for “${query.trim()}”",
                            { everywhere = true },
                            maxLines = 1,
                        )
                    }
                }
                if (query.isNotBlank() && groups.isEmpty()) {
                    item(key = "nothing") {
                        Text(
                            "Nothing matches “${query.trim()}”",
                            Modifier.padding(16.dp),
                            style = Goyo.type.label,
                            color = c.mutedForeground,
                        )
                    }
                }
            }
            // After the list, as a screen reader isn't told of what a later sibling covers.
            ResultCount(if (query.isBlank()) null else groups.sumOf { (_, hits) -> hits.size })
        }
    }
}

/** Says how many results there are each time that changes, for screen readers; draws nothing. */
@Composable
private fun ResultCount(results: Int?) {
    Box(
        // Without a size it would count as hidden.
        Modifier.size(1.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            if (results != null) contentDescription = if (results == 0) "No results" else count(results, "result")
        },
    )
}

/** `.msearchbar.focus`: a 44 tall pill with a 1.5 px foreground ring: ← back · the input · ✕ clears (or closes when empty). */
@Composable
private fun SearchBar(query: String, onChange: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = Goyo.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(c.background)
            .border(1.5.dp, c.foreground, CircleShape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTarget(GoyoIcons.Back, "Back", onBack)
        BasicTextField(
            query,
            onChange,
            modifier.weight(1f),
            singleLine = true,
            textStyle = Goyo.type.control.copy(color = c.foreground),
            cursorBrush = SolidColor(c.foreground),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            decorationBox = { inner ->
                Box {
                    if (query.isEmpty()) {
                        Text(
                            "Search",
                            style = Goyo.type.control,
                            color = c.mutedForeground,
                            maxLines = 1,
                        )
                    }
                    inner()
                }
            },
        )
        IconTarget(GoyoIcons.Close, if (query.isEmpty()) "Close search" else "Clear", {
            if (query.isEmpty()) onBack() else onChange("")
        })
    }
}

/** A 48 wide, 44 tall icon target inside the search pill. */
@Composable
private fun IconTarget(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(
            GoyoDimens.targetMin,
            44.dp,
        ).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { GoyoIcon(icon, label, tint = Goyo.colors.foreground) }
}
