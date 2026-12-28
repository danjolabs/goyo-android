package com.danjolabs.goyo.feature.inbox

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.inbox.InboxItem
import com.danjolabs.goyo.data.inbox.MoveTarget
import com.danjolabs.goyo.data.inbox.indexAfterRemoval
import com.danjolabs.goyo.feature.inbox.logic.InboxFormats
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.BottomBar
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoIconButton
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.HGap
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.components.PagerDots
import com.danjolabs.goyo.ui.components.SplitButton
import com.danjolabs.goyo.ui.components.shareText
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import kotlinx.coroutines.launch

/**
 * The full-screen item page. The header (← · "n of N" · Share), the dots and the bar stay
 * put; only the content slides between items (swipe, or ‹ ›). After Move to or Delete the next item shows (the
 * previous one if it was the last) and the page closes once the inbox is empty.
 */
@Composable
internal fun InboxItemScreen(
    startId: Id,
    onCurrentChange: (Id) -> Unit,
    onEdit: (Id) -> Unit,
    onMove: (Id, MoveTarget) -> Unit,
    onClose: () -> Unit,
) {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val items = store.inbox.items
    val pager = rememberPagerState(initialPage = store.inbox.indexOf(startId).coerceAtLeast(0)) { items.size }
    var moveMenu by rememberSaveable { mutableStateOf(false) }

    BackHandler(onBack = onClose)
    LaunchedEffect(items.isEmpty()) { if (items.isEmpty()) onClose() }
    // An item moved away from under the page (Move to): the next one now sits at the same index, or, if it was the
    // last, the previous one shows.
    LaunchedEffect(items.size) {
        if (items.isNotEmpty() && pager.currentPage > items.lastIndex) pager.scrollToPage(items.lastIndex)
    }
    LaunchedEffect(pager) {
        snapshotFlow { items.getOrNull(pager.currentPage)?.id }.collect { if (it != null) onCurrentChange(it) }
    }
    if (items.isEmpty()) return

    val index = pager.currentPage.coerceIn(0, items.lastIndex)
    val current = items[index]

    fun showAfterRemoval(removedIndex: Int) {
        val next = indexAfterRemoval(removedIndex, items.size) ?: return onClose()
        scope.launch { pager.scrollToPage(next) }
    }

    /** Opens the Move to form; InboxScreen moves the item and shows the next one. */
    fun move(target: MoveTarget) = onMove(current.id, target)
    fun delete() {
        toaster.deleted(InboxFormats.deleted(current), onUndo = store.inbox.delete(current.id))
        showAfterRemoval(index)
    }

    PageScaffold(
        header = {
            BackHeader(
                onBack = onClose,
                center = "${index + 1} of ${items.size}",
                actions = { GoyoIconButton(GoyoIcons.Share, "Share", { share(context, current) }) },
            )
        },
        // The toast clears the dots as well as the bar.
        toastOffset = GoyoDimens.itemBarHeight + 18.dp + 16.dp,
        bottomBar = {
            Column {
                PagerDots(index, items.size)
                BottomBar {
                    GoyoIconButton(
                        GoyoIcons.Previous,
                        "Previous",
                        { scope.launch { pager.animateScrollToPage(index - 1) } },
                        enabled = index > 0,
                    )
                    Spacer(Modifier.weight(1f))
                    Box {
                        SplitButton(
                            label = "Move to Task",
                            icon = GoyoIcons.Tasks,
                            onClick = { move(MoveTarget.Task) },
                            onMenu = { moveMenu = true },
                            menuContentDescription = "Move to…",
                            iconOnly = true,
                        )
                        GoyoMenu(expanded = moveMenu, onDismiss = { moveMenu = false }) {
                            MoveToItems {
                                moveMenu = false
                                move(it)
                            }
                        }
                    }
                    HGap(GoyoDimens.spaceXs)
                    GoyoIconButton(GoyoIcons.Delete, "Delete", ::delete)
                    HGap(GoyoDimens.spaceXs)
                    GoyoIconButton(GoyoIcons.Edit, "Edit", { onEdit(current.id) })
                    Spacer(Modifier.weight(1f))
                    GoyoIconButton(
                        GoyoIcons.Next,
                        "Next",
                        { scope.launch { pager.animateScrollToPage(index + 1) } },
                        enabled = index < items.lastIndex,
                    )
                }
            }
        },
    ) {
        // The 1 dp gap between pages shows the border colour while they slide (`.ppage + .ppage`).
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth().background(Goyo.colors.border),
            pageSpacing = GoyoDimens.hairline,
            key = { items[it].id },
        ) { page ->
            items.getOrNull(page)?.let { ItemContent(it) }
        }
    }
}

/** `.ppage`: the read-only title and body, selectable for copying, with the capture time at the bottom. */
@Composable
private fun ItemContent(item: InboxItem) {
    val c = Goyo.colors
    val store = LocalGoyoStore.current
    Column(Modifier.fillMaxSize().background(c.background)) {
        SelectionContainer(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = GoyoDimens.pageGutter, end = GoyoDimens.pageGutter, top = 8.dp, bottom = 8.dp),
            ) {
                Text(item.title, style = Goyo.type.detailTitle, color = c.foreground)
                if (item.body.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(item.body, style = Goyo.type.body, color = c.foreground)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = GoyoDimens.pageGutter, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceSm),
        ) {
            GoyoIcon(GoyoIcons.Time, null, size = 13.dp, tint = c.mutedForeground)
            Text(
                InboxFormats.caption(item.createdAt.toLocalDateTime(), store.now()),
                style = Goyo.type.caption,
                color = c.mutedForeground,
            )
        }
    }
}

/** The Android share sheet with the item's text. */
private fun share(context: Context, item: InboxItem) = shareText(context, item.title, InboxFormats.shareText(item))
