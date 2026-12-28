package com.danjolabs.goyo.feature.today

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.appointments.AppointmentGroup
import com.danjolabs.goyo.feature.appointments.components.areaColor
import com.danjolabs.goyo.feature.today.components.DayColumn
import com.danjolabs.goyo.feature.today.components.TodayCarousel
import com.danjolabs.goyo.feature.today.components.WeekStrip
import com.danjolabs.goyo.feature.today.logic.TodayAppointments
import com.danjolabs.goyo.feature.today.logic.TodayState
import com.danjolabs.goyo.feature.today.logic.TodayTasks
import com.danjolabs.goyo.feature.today.logic.WeekDots
import com.danjolabs.goyo.feature.today.logic.rememberTodayState
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.LocalAppNavigator
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.components.DestinationScaffold
import com.danjolabs.goyo.ui.components.GoyoFab
import com.danjolabs.goyo.ui.components.GoyoIconButton
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.AreaColor
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import kotlinx.coroutines.launch

/**
 * Today, the home screen.
 *
 * Top bar: ☰ · the picked day as the title · ↶ back to today (only away from today) · search.
 * Under it the week strip, which pulls down into the month. Then the day, split in two: the day column (all-day
 * strip, hour grid, Due strip) and the Tasks · Inbox carousel. The carousel starts closed, so the day takes the full
 * width, its appointments and tasks side by side; open, the day column shows appointments only (the carousel has
 * the tasks); a floating button at the bottom right opens it and the ✕ in its bottom bar closes it. Picking a day switches the whole screen to it. No add row: Today is a dashboard.
 *
 * Tapping an appointment opens its group in Appointments. Tapping a task opens its tree in Tasks; in the carousel, tapping its circle completes it (or reopens a done one)
 * with an Undo toast, as in Tasks; tapping an inbox item opens its item page. Tapping the Today button in the
 * nav while on Today comes back to today and scrolls to the current time. Back closes an open month first.
 */
@Composable
fun TodayScreen(state: TodayState = rememberTodayState()) {
    val store = LocalGoyoStore.current
    val nav = LocalAppNavigator.current
    val toaster = LocalToaster.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    val now = store.now()
    val today = now.toLocalDate()
    val day = state.selected
    val tasks = store.tasks.items
    val appts = store.appointments
    val colorOf = { g: AppointmentGroup -> areaColor(store, appts.category(g.categoryId)) }

    BackHandler(enabled = state.monthOpen) { scope.launch { state.settle(open = false) } }
    val reselects = remember { nav.reselectCount }
    LaunchedEffect(nav.reselectCount) {
        if (nav.reselectCount != reselects) {
            state.pick(today)
            state.scrollTo(now.toLocalTime(), density)
        }
    }

    val openTask = { id: Id -> nav.open(Destination.Tasks, OpenRequest.Task(id)) }
    val openAppointment = { groupId: Id -> nav.open(Destination.Appointments, OpenRequest.AppointmentGroup(groupId)) }
    DestinationScaffold(
        destination = Destination.Today,
        inboxCount = store.inbox.count,
        header = {
            TodayHeader(
                title = Formats.dayTitle(day, today),
                awayFromToday = day != today,
                onBackToToday = { scope.launch { state.pick(today) } },
            )
        },
    ) {
        WeekStrip(
            state,
            today,
            marks = WeekDots.marks(
                appts.items,
                appts::group,
                colorOf,
                tasks,
                taskColor = { t -> store.areas.get(t.areaId)?.color ?: AreaColor.Gray },
            ),
        )
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // Open, the carousel and its hairline take half the width, as the old 1:1 split did.
            val fullWidth = maxWidth
            val carouselWidth = (fullWidth + GoyoDimens.hairline) / 2
            // How far open the carousel is. Its width, and in the day column the tasks' fade, the Due strip's height
            // and the blocks' move between the left half and the full width, all follow this one value, so they
            // move together.
            val carousel by animateFloatAsState(
                if (state.carouselOpen) 1f else 0f,
                spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.001f),
                label = "carousel",
            )
            Row(Modifier.fillMaxSize()) {
                DayColumn(
                    state, day, now,
                    appointments = TodayAppointments.on(appts.items, appts::group, colorOf, day, now),
                    timed = TodayTasks.timed(tasks, day),
                    untimed = TodayTasks.untimed(tasks, day),
                    // Open, the carousel lists the day's tasks, so the day column leaves them out.
                    showTasks = !state.carouselOpen,
                    tasksShown = 1f - carousel,
                    restWidth = if (state.carouselOpen) fullWidth - carouselWidth else fullWidth,
                    onOpenAppointment = openAppointment,
                    onOpenTask = openTask,
                    onShowAllTasks = { scope.launch { state.openTasks() } },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                if (carousel > 0f) {
                    Row(
                        Modifier
                            .width(carouselWidth * carousel)
                            .fillMaxHeight()
                            .clipToBounds()
                            .alpha(carousel)
                            // Revealed from its right edge, as it slides in from the side.
                            .wrapContentWidth(Alignment.End, unbounded = true)
                            .requiredWidth(carouselWidth),
                    ) {
                        Box(Modifier.width(GoyoDimens.hairline).fillMaxHeight().background(Goyo.colors.border))
                        TodayCarousel(
                            state,
                            tasks = TodayTasks.page(tasks, day, today),
                            inbox = store.inbox.items,
                            area = store.areas::get,
                            now = now,
                            onOpenTask = openTask,
                            onToggleTask = { t ->
                                val done = t.completedAt != null
                                toaster.show(
                                    if (done) "Reopened “${t.title}”" else "Completed “${t.title}”",
                                    store.tasks.setCompleted(t.id, !done),
                                )
                            },
                            onOpenInboxItem = { nav.open(Destination.Inbox, OpenRequest.InboxItem(it)) },
                            onClose = { state.carouselOpen = false },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
            GoyoFab(GoyoIcons.Carousel, OPEN_CAROUSEL, visible = !state.carouselOpen, onClick = {
                state.carouselOpen = true
            })
        }
    }
}

private const val OPEN_CAROUSEL = "Open Tasks · Inbox"

/**
 * `.mhead` on Today: ☰ · the date (22 bold) · ↶ (`.hback`, muted; only away from today) · search. The canvas's
 * carousel toggle (`.htog`) is left out: the floating button and ✕ open and close the carousel.
 */
@Composable
private fun TodayHeader(title: String, awayFromToday: Boolean, onBackToToday: () -> Unit) {
    val nav = LocalAppNavigator.current
    val c = Goyo.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = GoyoDimens.headerHeight).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceXs),
    ) {
        GoyoIconButton(GoyoIcons.Menu, "Open menu", { nav.drawerOpen = true })
        Text(
            title,
            Modifier.weight(1f),
            style = Goyo.type.pageTitle,
            color = c.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (awayFromToday) GoyoIconButton(GoyoIcons.BackToToday, "Back to today", onBackToToday, emphasis = false)
        GoyoIconButton(GoyoIcons.Search, "Search", nav::openSearch)
    }
}
