package com.danjolabs.goyo.feature.appointments

import androidx.compose.runtime.saveable.rememberSaveable
import com.danjolabs.goyo.ui.components.jsonSaver
import kotlinx.serialization.builtins.nullable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.model.Appointment
import com.danjolabs.goyo.data.model.AppointmentGroup
import com.danjolabs.goyo.data.model.GroupView
import com.danjolabs.goyo.data.model.GroupVisits
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoIconButton
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuDivider
import com.danjolabs.goyo.ui.components.GoyoMenuGroup
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.components.SectionLabel
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import java.time.LocalDate

/** What a tap on an empty slot asks for (`vslot`): a visit to come, or one that already happened. */
internal enum class Slot { Next, Past }

/**
 * A group's page (`05-mobile-summary-*`, `05-mobile-timeline-*`, `05-mobile-menu-*`): ← title · ⋯, the category
 * line ("● 병원 · about every 6 months", `vhead`), then the store's [GroupView]: Summary (default) or Timeline.
 * Both end with "+ Add visit". ⋯ switches the view (for every group) and has Edit group and Delete group (Undo toast).
 * An empty Last or Next slot is itself the control; tapping a visit edits it.
 */
@Composable
internal fun GroupPage(
    group: AppointmentGroup,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    initialMenu: Boolean = false,
) {
    val store = LocalGoyoStore.current
    val appts = store.appointments
    val toaster = LocalToaster.current
    val today = store.today()
    val visits = appts.visits(group.id)
    var menu by remember { mutableStateOf(initialMenu) }
    var editGroup by rememberSaveable { mutableStateOf(false) }
    var quick by remember { mutableStateOf<Slot?>(null) }
    // A visit being edited, or a new one (id 0) from "+ Add visit".
    var draft by rememberSaveable(stateSaver = jsonSaver(Appointment.serializer().nullable)) { mutableStateOf<Appointment?>(null) }

    PageScaffold(
        header = {
            BackHeader(onBack, title = group.title, actions = {
                Box {
                    GoyoIconButton(GoyoIcons.More, "More", { menu = true }, selected = menu)
                    GroupMenu(
                        expanded = menu,
                        view = appts.view,
                        onDismiss = { menu = false },
                        onView = { appts.view = it },
                        onEdit = { editGroup = true },
                        onDelete = {
                            toaster.show("Deleted “${group.title}”", appts.deleteGroup(group.id))
                            onDeleted()
                        },
                    )
                }
            })
        },
        toastOffset = 16.dp,
    ) {
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            CategoryLine(group, visits)
            val onSlot: (Slot) -> Unit = { quick = it }
            val onVisit: (Appointment) -> Unit = { draft = it }
            when (appts.view) {
                GroupView.Summary -> SummaryView(visits, today, onSlot, onVisit)
                GroupView.Timeline -> TimelineView(visits, today, onSlot, onVisit)
            }
            AddButtonRow("Add visit", { draft = Appointment(NEW_VISIT_ID, group.id, today, createdAt = store.moment()) })
            Spacer(Modifier.height(16.dp))
        }
    }

    quick?.let { slot ->
        QuickVisitFlow(
            slot, today,
            onDone = { date, time, end -> appts.addVisit(group.id, date, time, end = end); quick = null },
            onCancel = { quick = null },
        )
    }
    draft?.let { d ->
        VisitDialog(
            initial = d,
            isNew = d.id == NEW_VISIT_ID,
            onSave = { a ->
                if (a.id == NEW_VISIT_ID) appts.addVisit(group.id, a.date, a.time, a.note, a.endAt) else appts.updateVisit(a)
                draft = null
            },
            onDelete = {
                val undo = appts.deleteVisit(d.id)
                toaster.show("Deleted the visit on ${AppointmentFormats.fullDate(d.date)}", undo)
                draft = null
            },
            onDismiss = { draft = null },
        )
    }
    if (editGroup) {
        EditGroupDialog(
            group,
            onSave = { title, categoryId -> appts.updateGroup(group.id, title, categoryId); editGroup = false },
            onDismiss = { editGroup = false },
        )
    }
}

/** ⋯ (`vmenu`): View · Summary / Timeline (the current one checked), then Edit group and Delete group. */
@Composable
private fun GroupMenu(
    expanded: Boolean,
    view: GroupView,
    onDismiss: () -> Unit,
    onView: (GroupView) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    GoyoMenu(expanded, onDismiss) {
        GoyoMenuGroup("View")
        GoyoMenuItem("Summary", { onDismiss(); onView(GroupView.Summary) }, icon = GoyoIcons.SummaryView, selected = view == GroupView.Summary)
        GoyoMenuItem("Timeline", { onDismiss(); onView(GroupView.Timeline) }, icon = GoyoIcons.Time, selected = view == GroupView.Timeline)
        GoyoMenuDivider()
        GoyoMenuItem("Edit group", { onDismiss(); onEdit() }, icon = GoyoIcons.Edit)
        GoyoMenuItem("Delete group", { onDismiss(); onDelete() }, icon = GoyoIcons.Delete, danger = true)
    }
}

/** `vhead` (`.vdet .cat`): dot · category, and " · about every 6 months" once there are two past visits. 13 muted. */
@Composable
private fun CategoryLine(group: AppointmentGroup, visits: GroupVisits) {
    val store = LocalGoyoStore.current
    val cat = store.appointments.category(group.categoryId)
    val gap = visits.usualGapDays?.let(AppointmentFormats::usualGap)
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CategoryDot(areaColor(store, cat))
        Text(
            listOfNotNull(cat?.name ?: NO_CATEGORY_NAME, gap).joinToString(" · "),
            style = Goyo.type.rowMeta, color = Goyo.colors.mutedForeground, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Summary (`vsum`): a Last | Next strip (`.vsum`, 14 px radius), then "All visits": upcoming ones (bold date,
 * "· upcoming") and past ones, newest first (`.vhist`: 92 px date column, note).
 */
@Composable
private fun SummaryView(visits: GroupVisits, today: LocalDate, onSlot: (Slot) -> Unit, onVisit: (Appointment) -> Unit) {
    val c = Goyo.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(shape)
            .border(1.dp, c.border, shape),
    ) {
        val last = visits.last
        val next = visits.next
        SummaryCell(
            "Last", last?.let { AppointmentFormats.day(it.date, today) }, last?.let { AppointmentFormats.relative(it.date, today) },
            none = "No visits yet", action = "Add past", modifier = Modifier.weight(1f),
            onClick = { if (last != null) onVisit(last) else onSlot(Slot.Past) },
        )
        Box(Modifier.width(1.dp).fillMaxHeight().background(c.border))
        SummaryCell(
            "Next", next?.let { AppointmentFormats.dayTime(it, today) }, next?.let { AppointmentFormats.relative(it.date, today) },
            none = "Not scheduled", action = "Schedule", modifier = Modifier.weight(1f),
            onClick = { if (next != null) onVisit(next) else onSlot(Slot.Next) },
        )
    }
    if (visits.upcoming.isEmpty() && visits.past.isEmpty()) return
    SectionLabel("All visits")
    Column(Modifier.padding(horizontal = 16.dp)) {
        visits.upcoming.asReversed().forEach { a -> HistoryRow(a, upcoming = true, onClick = { onVisit(a) }) }
        visits.past.forEach { a -> HistoryRow(a, upcoming = false, onClick = { onVisit(a) }) }
    }
}

/** One `.vsum` cell: small label, the date (15 semibold) and how far (12 muted); empty, `vslot` with "+ action". */
@Composable
private fun SummaryCell(
    label: String,
    date: String?,
    relative: String?,
    none: String,
    action: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val c = Goyo.colors
    Column(
        modifier
            .clickable(role = Role.Button, onClickLabel = if (date == null) action else null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = Goyo.type.section.copy(letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified), color = c.mutedForeground)
        Text(
            date ?: none,
            style = Goyo.type.rowTitle.copy(fontWeight = if (date != null) FontWeight.SemiBold else FontWeight.Medium),
            color = if (date != null) c.foreground else c.mutedForeground,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Box(Modifier.height(17.dp), contentAlignment = Alignment.CenterStart) {
            if (date != null) {
                Text(relative.orEmpty(), style = Goyo.type.caption, color = c.mutedForeground, maxLines = 1)
            } else {
                GoLine(action)
            }
        }
    }
}

/** `.vgo`: "+ Schedule next visit" (13 medium, foreground, 14 px +). */
@Composable
private fun GoLine(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        GoyoIcon(GoyoIcons.Add, null, size = 14.dp, tint = Goyo.colors.foreground)
        Text(text, style = Goyo.type.rowMeta.copy(fontWeight = FontWeight.Medium), color = Goyo.colors.foreground, maxLines = 1)
    }
}

/** `.vhist`: date (92 wide, muted, tabular; bold foreground when upcoming) · note (14), rule under it. */
@Composable
private fun HistoryRow(a: Appointment, upcoming: Boolean, onClick: () -> Unit) {
    val c = Goyo.colors
    val style = Goyo.type.label.copy(fontFeatureSettings = "tnum")
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            Text(
                AppointmentFormats.fullDate(a.date), Modifier.width(92.dp),
                style = if (upcoming) style.copy(fontWeight = FontWeight.SemiBold) else style,
                color = if (upcoming) c.foreground else c.mutedForeground,
                maxLines = 1,
            )
            Spacer(Modifier.width(12.dp))
            val text = buildAnnotatedString {
                append(a.note)
                if (upcoming) withStyle(SpanStyle(color = c.mutedForeground)) { append(if (a.note.isBlank()) "upcoming" else " · upcoming") }
            }
            Text(text, Modifier.weight(1f), style = Goyo.type.label, color = c.foreground)
        }
        Hairline()
    }
}

/**
 * Timeline (`vtl`): one vertical line; upcoming visits above a red "TODAY · THU 3 DEC" line (the next one with a
 * filled dot), past visits below, newest first. An empty side is a dashed-dot slot that is itself the control.
 */
@Composable
private fun TimelineView(visits: GroupVisits, today: LocalDate, onSlot: (Slot) -> Unit, onVisit: (Appointment) -> Unit) {
    // `.vtl` pads 16; tappable items reach 8 further out (`.it.tap`), so every item gets 8 of its own.
    Column(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp)) {
        if (visits.upcoming.isEmpty()) {
            TimelineItem(Dot.Ghost, onClick = { onSlot(Slot.Next) }) { SlotText("Not scheduled", "Schedule next visit") }
        } else {
            visits.upcoming.asReversed().forEach { a ->
                TimelineItem(Dot.Up, onClick = { onVisit(a) }) {
                    VisitText(AppointmentFormats.dayTime(a, today), AppointmentFormats.relative(a.date, today), a.note, bold = true)
                }
            }
        }
        TodayLine(today)
        if (visits.past.isEmpty()) {
            TimelineItem(Dot.Ghost, onClick = { onSlot(Slot.Past) }) { SlotText("No visits yet", "Add a past visit") }
        } else {
            visits.past.forEachIndexed { i, a ->
                TimelineItem(Dot.Past, onClick = { onVisit(a) }) {
                    VisitText(
                        AppointmentFormats.fullDate(a.date), if (i == 0) AppointmentFormats.relative(a.date, today) else null, a.note,
                        bold = false,
                    )
                }
            }
        }
    }
}

private enum class Dot { Up, Past, Ghost }

/** `.vtl .it`: the 1.5 px line through the 14 px dot's column, the dot, then the text. Tappable, 10 px radius. */
@Composable
private fun TimelineItem(dot: Dot, onClick: () -> Unit, content: @Composable () -> Unit) {
    val c = Goyo.colors
    Row(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val x = 8.dp.toPx() + 6.dp.toPx() + 0.75.dp.toPx()
                drawLine(c.border, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5.dp.toPx())
            }
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
    ) {
        Box(
            Modifier.padding(top = 2.dp).size(14.dp).drawBehind {
                val stroke = 2.dp.toPx()
                val r = (size.minDimension - stroke) / 2
                when (dot) {
                    Dot.Up -> drawCircle(c.foreground, radius = size.minDimension / 2)
                    Dot.Past -> {
                        drawCircle(c.background, radius = size.minDimension / 2)
                        drawCircle(c.mutedForeground, radius = r, style = Stroke(stroke))
                    }
                    Dot.Ghost -> {
                        drawCircle(c.background, radius = size.minDimension / 2)
                        drawCircle(
                            c.mutedForeground, radius = r,
                            style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx()))),
                        )
                    }
                }
            },
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { content() }
    }
}

/** `.it b` (15; semibold above today, medium below), `.sub` (13 muted), `.note` (14, 2 px above). */
@Composable
private fun VisitText(title: String, sub: String?, note: String, bold: Boolean) {
    val c = Goyo.colors
    Text(title, style = Goyo.type.rowTitle.copy(fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium), color = c.foreground)
    if (sub != null) Text(sub, style = Goyo.type.rowMeta, color = c.mutedForeground)
    if (note.isNotBlank()) Text(note, Modifier.padding(top = 2.dp), style = Goyo.type.label, color = c.foreground)
}

/** `.it.ghost`: muted title and the `.vgo` action under it, 2 px apart. */
@Composable
private fun SlotText(title: String, action: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = Goyo.type.rowTitle, color = Goyo.colors.mutedForeground)
        GoLine(action)
    }
}

/** `.vtl .today`: "TODAY · THU 3 DEC" in 11 bold `--today`, then a 1.5 px rule in the same red. */
@Composable
private fun TodayLine(today: LocalDate) {
    val red = Goyo.colors.today
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(AppointmentFormats.todayLine(today), style = Goyo.type.section.copy(fontWeight = FontWeight.Bold, letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified), color = red)
        Box(Modifier.weight(1f).height(1.5.dp).background(red))
    }
}

/** The id of a visit draft that hasn't been saved yet; saving it adds a visit with a real id. */
private const val NEW_VISIT_ID = ""
