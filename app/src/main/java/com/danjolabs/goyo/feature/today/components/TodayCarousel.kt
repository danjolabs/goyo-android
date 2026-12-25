package com.danjolabs.goyo.feature.today.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danjolabs.goyo.data.areas.Area
import com.danjolabs.goyo.data.inbox.InboxItem
import com.danjolabs.goyo.data.tasks.Task
import com.danjolabs.goyo.feature.tasks.logic.TaskLists
import com.danjolabs.goyo.feature.today.logic.CarouselPage
import com.danjolabs.goyo.feature.today.logic.TodayFormats
import com.danjolabs.goyo.feature.today.logic.TodayState
import com.danjolabs.goyo.feature.today.logic.TodayTaskPage
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.components.AreaDot
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoIconButton
import com.danjolabs.goyo.ui.components.PagerDots
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.launch

/**
 * `.hday .side`: the Tasks · Inbox carousel. Titles centred on top with counts ("Tasks 3": open tasks shown;
 * "Inbox 4": every inbox item); at the bottom a bar with the page dots centred and ✕ on the right to close the
 * carousel. Swipe or tap a title to switch. No separators.
 * Tasks shows **Overdue** and **Due** for the picked day; Inbox lists every item, oldest first, whatever the day.
 * A task's circle completes it (or reopens a done one) through [onToggleTask]; the rest of the row opens it.
 */
@Composable
fun TodayCarousel(
    state: TodayState,
    tasks: TodayTaskPage,
    inbox: List<InboxItem>,
    area: (Id) -> Area?,
    now: LocalDateTime,
    onOpenTask: (Id) -> Unit,
    onToggleTask: (Task) -> Unit,
    onOpenInboxItem: (Id) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val pager = state.pager
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        ) {
            CarouselPage.entries.forEach { p ->
                val count = when (p) {
                    CarouselPage.Tasks -> tasks.openCount
                    CarouselPage.Inbox -> inbox.size
                }
                CarouselTitle(p.title, count, on = pager.currentPage == p.ordinal) {
                    scope.launch { pager.animateScrollToPage(p.ordinal) }
                }
            }
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.Top) { i ->
            when (CarouselPage.entries[i]) {
                CarouselPage.Tasks -> TasksPage(
                    tasks,
                    area,
                    now.toLocalDate(),
                    onOpenTask,
                    onToggleTask,
                    if (pager.currentPageOffsetFraction != 0f) Modifier.pageEdge() else Modifier,
                )

                CarouselPage.Inbox -> InboxPage(inbox, now, onOpenInboxItem)
            }
        }
        // The bottom bar: nothing on the left (an empty slot as wide as ✕, so the dots stay centred), the page dots,
        // and ✕ to close the carousel.
        Row(Modifier.fillMaxWidth().height(GoyoDimens.targetMin), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(GoyoDimens.targetMin))
            // PagerDots brings 4 above and 8 below; 4 more on top centres the dots in the bar.
            PagerDots(pager.currentPage, CarouselPage.entries.size, Modifier.weight(1f).padding(top = 4.dp))
            GoyoIconButton(GoyoIcons.Close, "Close", onClose, emphasis = false)
        }
    }
}

/** `.ctab b` / `.ctab span`: a page title and its count; the current one in the foreground, semibold. */
@Composable
private fun CarouselTitle(title: String, count: Int, on: Boolean, onClick: () -> Unit) {
    val c = Goyo.colors
    Text(
        buildAnnotatedString {
            append(title)
            append(" ")
            withStyle(
                SpanStyle(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = c.mutedForeground,
                    fontFeatureSettings = "tnum",
                ),
            ) { append("$count") }
        },
        Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics {
                selected = on
                contentDescription = "$title, $count"
            }
            .padding(horizontal = 6.dp)
            .padding(top = 6.dp, bottom = 6.dp),
        style = Goyo.type.label.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal),
        color = if (on) c.foreground else c.mutedForeground,
    )
}

/** While swiping, the Tasks page's right edge shows as a hairline between the two pages. */
@Composable
private fun Modifier.pageEdge(): Modifier {
    val line = Goyo.colors.border
    return drawBehind {
        drawLine(line, Offset(size.width - 0.5f, 0f), Offset(size.width - 0.5f, size.height), strokeWidth = 1.dp.toPx())
    }
}

@Composable
private fun TasksPage(
    page: TodayTaskPage,
    area: (Id) -> Area?,
    today: LocalDate,
    onOpen: (Id) -> Unit,
    onToggle: (Task) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.fillMaxSize()) {
        if (page.overdue.isNotEmpty()) {
            item(key = "h:overdue") { SideSection("Overdue", late = true) }
            items(page.overdue, key = { "o:${it.id}" }) { t ->
                SideTaskRow(
                    t,
                    area(t.areaId),
                    late = TaskLists.lateText(t.deadline!!, today),
                    onClick = { onOpen(t.id) },
                    onCheck = { onToggle(t) },
                )
            }
        }
        if (page.due.isNotEmpty()) {
            item(key = "h:due") { SideSection("Due") }
            items(page.due, key = { "d:${it.id}" }) { t ->
                SideTaskRow(t, area(t.areaId), onClick = { onOpen(t.id) }, onCheck = { onToggle(t) })
            }
        }
        if (page.overdue.isEmpty() && page.due.isEmpty()) {
            item(key = "empty") {
                Text(
                    "Nothing due",
                    Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    style = Goyo.type.caption,
                    color = Goyo.colors.mutedForeground,
                )
            }
        }
    }
}

@Composable
private fun InboxPage(items: List<InboxItem>, now: LocalDateTime, onOpen: (Id) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        items(items, key = { it.id }) { item ->
            SideRow(item.title, done = false, check = null, onCheck = null, onClick = { onOpen(item.id) }) {
                Text(
                    Formats.listTime(item.createdAt.toLocalDateTime(), now),
                    style = Goyo.type.rowTime,
                    color = Goyo.colors.mutedForeground,
                    maxLines = 1,
                )
            }
        }
        if (items.isEmpty()) {
            item(key = "empty") {
                Text(
                    "Inbox is empty",
                    Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    style = Goyo.type.caption,
                    color = Goyo.colors.mutedForeground,
                )
            }
        }
    }
}

/** `.hs`: a small section label; red for Overdue (`.hs.late`). */
@Composable
private fun SideSection(text: String, late: Boolean = false) {
    Text(
        text,
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 2.dp),
        style = Goyo.type.section,
        color = if (late) Goyo.colors.today else Goyo.colors.mutedForeground,
    )
}

/**
 * `.hmr`: a task row. Circle, the title on one line cut with "…", then area dot · area · meta (how late,
 * the due time, subtask progress). Tapping the circle completes the task ([onCheck]; ticked once done, and "Mark as
 * not done" reopens it); tapping the rest of the row opens the task's tree.
 */
@Composable
private fun SideTaskRow(task: Task, area: Area?, late: String? = null, onClick: () -> Unit, onCheck: () -> Unit) {
    val done = task.completedAt != null
    SideRow(
        task.title,
        done,
        check = if (done) GoyoIcons.Done else GoyoIcons.NotDone,
        onCheck = onCheck,
        onClick = onClick,
    ) {
        val c = Goyo.colors
        if (area != null) AreaDot(area.color)
        val parts = listOfNotNull(task.dueTime?.let(TodayFormats::time), task.progress)
        Text(
            buildAnnotatedString {
                append(area?.name.orEmpty())
                if (late != null) {
                    append(" · ")
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(late) }
                }
                parts.forEach {
                    append(" · ")
                    append(it)
                }
            },
            style = Goyo.type.caption.copy(fontFeatureSettings = "tnum"),
            color = c.mutedForeground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * A carousel row: [check] (a task's circle) in a 48 dp check box at the start, top-aligned with the title, then the
 * title on one line and [meta] under it. With no [check] (inbox items) the text starts at the 12 dp gutter.
 */
@Composable
private fun SideRow(
    title: String,
    done: Boolean,
    check: ImageVector?,
    onCheck: (() -> Unit)?,
    onClick: () -> Unit,
    meta: @Composable () -> Unit,
) {
    val c = Goyo.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = GoyoDimens.targetMin)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = if (check != null) 0.dp else 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (check != null) {
            val label = if (done) "Mark as not done" else "Complete"
            Box(
                Modifier
                    .align(Alignment.Top)
                    .size(GoyoDimens.targetMin)
                    .then(
                        if (onCheck != null) {
                            Modifier
                                .toggleable(value = done, role = Role.Checkbox, onValueChange = { onCheck() })
                                .semantics { contentDescription = label }
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.TopCenter,
            ) {
                // 7 dp down puts the 18 dp circle on the title's line.
                GoyoIcon(check, null, Modifier.padding(top = 7.dp), size = 18.dp, tint = c.mutedForeground)
            }
        }
        Column(Modifier.weight(1f).padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = Goyo.type.label.copy(fontWeight = FontWeight.Medium),
                color = if (done) c.mutedForeground else c.foreground,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                meta()
            }
        }
    }
}
