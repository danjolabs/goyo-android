package com.danjolabs.goyo.feature.today

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.ui.components.Destination
import com.danjolabs.goyo.ui.components.DestinationScaffold
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoIconButton
import com.danjolabs.goyo.ui.components.LocalAppNavigator
import com.danjolabs.goyo.ui.components.OpenRequest
import com.danjolabs.goyo.ui.icons.Lucide
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import kotlinx.coroutines.launch

/**
 * Today, the home screen (canvas row 01: `01-mobile-home-a…d`, `01-mobile-week-month-a…c`; design README
 * "Today as the home screen (mobile)").
 *
 * Top bar: ☰ · the picked day as the title · ↶ back to today (only away from today) · the carousel toggle · search.
 * Under it the week strip, which pulls down into the month. Then the day, split in two: the day column (all-day
 * strip, hour grid, Due strip) and the Tasks · Inbox carousel, which the toggle hides so the day takes the full
 * width. Picking a day switches the whole screen to it. No add row: Today is a dashboard.
 *
 * Tapping a task opens its tree in Tasks; tapping an inbox item opens its item page. Tapping the Today button in the
 * nav while on Today comes back to today. Back closes an open month first.
 */
@Composable
fun TodayScreen(state: TodayState = rememberTodayState()) {
    val store = LocalGoyoStore.current
    val nav = LocalAppNavigator.current
    val scope = rememberCoroutineScope()
    val now = store.now()
    val today = now.toLocalDate()
    val day = state.selected
    val tasks = store.tasks.items

    BackHandler(enabled = state.monthOpen) { scope.launch { state.settle(open = false) } }
    val reselects = remember { nav.reselectCount }
    LaunchedEffect(nav.reselectCount) {
        if (nav.reselectCount != reselects) state.pick(today)
    }

    val openTask = { id: Long -> nav.open(Destination.Tasks, OpenRequest.Task(id)) }
    DestinationScaffold(
        destination = Destination.Today,
        inboxCount = store.inbox.count,
        header = {
            TodayHeader(
                title = TodayFormats.title(day, today),
                awayFromToday = day != today,
                carouselOpen = state.carouselOpen,
                onBackToToday = { scope.launch { state.pick(today) } },
                onToggleCarousel = { state.carouselOpen = !state.carouselOpen },
            )
        },
    ) {
        WeekStrip(state, today, TodayTasks.deadlineDays(tasks))
        Row(Modifier.weight(1f).fillMaxWidth()) {
            DayColumn(
                state, day, now,
                timed = TodayTasks.timed(tasks, day),
                untimed = TodayTasks.untimed(tasks, day),
                onOpenTask = openTask,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            if (state.carouselOpen) {
                Box(Modifier.width(GoyoDimens.hairline).fillMaxHeight().background(Goyo.colors.border))
                TodayCarousel(
                    state,
                    tasks = TodayTasks.page(tasks, day, today),
                    inbox = store.inbox.items,
                    persona = store.tasks::persona,
                    now = now,
                    onOpenTask = openTask,
                    onOpenInboxItem = { nav.open(Destination.Inbox, OpenRequest.InboxItem(it)) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
    }
}

/**
 * `.mhead` on Today: ☰ · the date (22 bold) · ↶ (`.hback`, muted; only away from today) · the carousel toggle
 * (`.htog`, a 36 px shade while the carousel shows) · search.
 */
@Composable
private fun TodayHeader(
    title: String,
    awayFromToday: Boolean,
    carouselOpen: Boolean,
    onBackToToday: () -> Unit,
    onToggleCarousel: () -> Unit,
) {
    val nav = LocalAppNavigator.current
    val c = Goyo.colors
    Row(
        Modifier.fillMaxWidth().height(GoyoDimens.headerHeight).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        GoyoIconButton(Lucide.Menu, "Open menu", { nav.drawerOpen = true })
        Text(
            title, Modifier.weight(1f), style = Goyo.type.pageTitle, color = c.foreground,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (awayFromToday) GoyoIconButton(Lucide.Undo2, "Back to today", onBackToToday, emphasis = false)
        val label = if (carouselOpen) "Hide Tasks · Inbox" else "Show Tasks · Inbox"
        Box(
            Modifier
                .size(GoyoDimens.targetMin)
                .clickable(role = Role.Switch, onClickLabel = label, onClick = onToggleCarousel)
                .semantics { selected = carouselOpen },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(36.dp).background(if (carouselOpen) c.muted else Color.Transparent, RoundedCornerShape(GoyoDimens.radius)),
                contentAlignment = Alignment.Center,
            ) { GoyoIcon(Lucide.PanelRight, label, tint = c.foreground) }
        }
        GoyoIconButton(Lucide.Search, "Search", nav::openSearch)
    }
}
