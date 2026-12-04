package com.danjolabs.goyo.feature.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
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
import com.danjolabs.goyo.data.InboxItem
import com.danjolabs.goyo.data.Persona
import com.danjolabs.goyo.data.Task
import com.danjolabs.goyo.feature.tasks.TaskLists
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.PagerDots
import com.danjolabs.goyo.ui.components.PersonaDot
import com.danjolabs.goyo.ui.icons.Lucide
import com.danjolabs.goyo.ui.theme.Goyo
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.launch

/**
 * `.hday .side`: the Tasks · Inbox carousel. Titles centred on top with counts ("Tasks 3": open tasks shown;
 * "Inbox 4": every inbox item), page dots centred at the bottom; swipe or tap a title to switch. No separators.
 * Tasks shows **Overdue** and **Due** for the picked day; Inbox lists every item, oldest first, whatever the day.
 */
@Composable
fun TodayCarousel(
    state: TodayState,
    tasks: TodayTaskPage,
    inbox: List<InboxItem>,
    persona: (Long) -> Persona?,
    now: LocalDateTime,
    onOpenTask: (Long) -> Unit,
    onOpenInboxItem: (Long) -> Unit,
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
                    tasks, persona, now.toLocalDate(), onOpenTask,
                    if (pager.currentPageOffsetFraction != 0f) Modifier.pageEdge() else Modifier,
                )
                CarouselPage.Inbox -> InboxPage(inbox, now, onOpenInboxItem)
            }
        }
        // `.side .pager`: 8 above and 10 below the dots (PagerDots brings 4 and 8).
        PagerDots(pager.currentPage, CarouselPage.entries.size, Modifier.padding(top = 4.dp, bottom = 2.dp))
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
                    fontSize = 12.sp, fontWeight = FontWeight.Medium, color = c.mutedForeground,
                    fontFeatureSettings = "tnum",
                ),
            ) { append("$count") }
        },
        Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Tab,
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

/** While swiping, the Tasks page's right edge shows as a hairline between the two pages (canvas `01-mobile-home-b`). */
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
    persona: (Long) -> Persona?,
    today: LocalDate,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.fillMaxSize()) {
        if (page.overdue.isNotEmpty()) {
            item(key = "h:overdue") { SideSection("Overdue", late = true) }
            items(page.overdue, key = { "o:${it.id}" }) { t ->
                SideTaskRow(t, persona(t.personaId), late = TaskLists.lateText(t.deadline!!, today), onClick = { onOpen(t.id) })
            }
        }
        if (page.due.isNotEmpty()) {
            item(key = "h:due") { SideSection("Due") }
            items(page.due, key = { "d:${it.id}" }) { t -> SideTaskRow(t, persona(t.personaId), onClick = { onOpen(t.id) }) }
        }
        if (page.overdue.isEmpty() && page.due.isEmpty()) {
            item(key = "empty") {
                Text(
                    "Nothing due", Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    style = Goyo.type.caption, color = Goyo.colors.mutedForeground,
                )
            }
        }
    }
}

@Composable
private fun InboxPage(items: List<InboxItem>, now: LocalDateTime, onOpen: (Long) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        items(items, key = { it.id }) { item ->
            SideRow(item.title, done = false, check = null, onClick = { onOpen(item.id) }) {
                Text(
                    Formats.listTime(item.capturedAt, now), style = Goyo.type.rowTime, color = Goyo.colors.mutedForeground,
                    maxLines = 1,
                )
            }
        }
        if (items.isEmpty()) {
            item(key = "empty") {
                Text(
                    "Inbox is empty", Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    style = Goyo.type.caption, color = Goyo.colors.mutedForeground,
                )
            }
        }
    }
}

/** `.hs`: a small section label, not uppercased; red for Overdue (`.hs.late`). */
@Composable
private fun SideSection(text: String, late: Boolean = false) {
    Text(
        text,
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 2.dp),
        style = Goyo.type.section.copy(letterSpacing = 0.sp),
        color = if (late) Goyo.colors.today else Goyo.colors.mutedForeground,
    )
}

/**
 * `.hmr`: a task row. Circle, the title on one line cut with "…", then persona dot · persona · meta (how late,
 * the due time, subtask progress). Tapping it opens the task's tree.
 */
@Composable
private fun SideTaskRow(task: Task, persona: Persona?, late: String? = null, onClick: () -> Unit) {
    val done = task.completedAt != null
    SideRow(task.title, done, check = if (done) Lucide.CircleCheck else Lucide.Circle, onClick = onClick) {
        val c = Goyo.colors
        if (persona != null) PersonaDot(persona.color)
        val parts = listOfNotNull(task.dueTime?.let(TodayFormats::time), task.progress)
        Text(
            buildAnnotatedString {
                append(persona?.name.orEmpty())
                if (late != null) {
                    append(" · ")
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(late) }
                }
                parts.forEach { append(" · "); append(it) }
            },
            style = Goyo.type.caption.copy(fontFeatureSettings = "tnum"), color = c.mutedForeground,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SideRow(
    title: String,
    done: Boolean,
    check: androidx.compose.ui.graphics.vector.ImageVector?,
    onClick: () -> Unit,
    meta: @Composable () -> Unit,
) {
    val c = Goyo.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (check != null) {
            Box(Modifier.align(Alignment.Top).padding(top = 1.dp)) { GoyoIcon(check, null, size = 18.dp, tint = c.mutedForeground) }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = Goyo.type.label.copy(fontWeight = FontWeight.Medium),
                color = if (done) c.mutedForeground else c.foreground,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) { meta() }
        }
    }
}
