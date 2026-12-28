package com.danjolabs.goyo.feature.appointments.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.appointments.Appointment
import com.danjolabs.goyo.data.appointments.AppointmentGroup
import com.danjolabs.goyo.data.appointments.GroupVisits
import com.danjolabs.goyo.feature.appointments.logic.AppointmentFormats
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.SectionLabel
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import java.time.LocalDate

/** What a tap on an empty slot asks for (`vslot`): a visit to come, or one that already happened. */
internal enum class Slot { Next, Past }

/** `vhead` (`.vdet .cat`): dot · category, and " · about every 6 months" once there are two past visits. 13 muted. */
@Composable
internal fun CategoryLine(group: AppointmentGroup, visits: GroupVisits) {
    val store = LocalGoyoStore.current
    val cat = store.appointments.category(group.categoryId)
    val gap = visits.usualGapDays?.let(AppointmentFormats::usualGap)
    Row(
        Modifier.fillMaxWidth().padding(start = GoyoDimens.gutter, end = GoyoDimens.gutter, top = 2.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceSm),
    ) {
        CategoryDot(areaColor(store, cat))
        Text(
            listOfNotNull(cat?.name ?: NO_CATEGORY_NAME, gap).joinToString(" · "),
            style = Goyo.type.rowMeta,
            color = Goyo.colors.mutedForeground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Summary (`vsum`): a Last | Next strip (`.vsum`, 14 px radius), then "All visits": upcoming ones (bold date,
 * "· upcoming") and past ones, newest first (`.vhist`: 92 px date column, note).
 */
@Composable
internal fun SummaryView(
    visits: GroupVisits,
    today: LocalDate,
    onSlot: (Slot) -> Unit,
    onVisit: (Appointment) -> Unit,
) {
    val c = Goyo.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .padding(start = GoyoDimens.gutter, end = GoyoDimens.gutter, top = 4.dp, bottom = 8.dp)
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(shape)
            .border(1.dp, c.border, shape),
    ) {
        val last = visits.last
        val next = visits.next
        SummaryCell(
            "Last",
            last?.let {
                Formats.weekdayDate(it.date, today)
            },
            last?.let { AppointmentFormats.relative(it.date, today) },
            none = "No visits yet",
            action = "Add past",
            modifier = Modifier.weight(1f),
            onClick = { if (last != null) onVisit(last) else onSlot(Slot.Past) },
        )
        Box(Modifier.width(1.dp).fillMaxHeight().background(c.border))
        SummaryCell(
            "Next",
            next?.let {
                Formats.weekdayDate(it.date, today)
            },
            next?.let { AppointmentFormats.timeAndRelative(it, today) },
            none = "Not scheduled",
            action = "Schedule",
            modifier = Modifier.weight(1f),
            onClick = { if (next != null) onVisit(next) else onSlot(Slot.Next) },
        )
    }
    if (visits.upcoming.isEmpty() && visits.past.isEmpty()) return
    SectionLabel("All visits")
    Column(Modifier.padding(horizontal = GoyoDimens.gutter)) {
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
        verticalArrangement = Arrangement.spacedBy(GoyoDimens.spaceXxs),
    ) {
        Text(label, style = Goyo.type.section, color = c.mutedForeground)
        Text(
            date ?: none,
            style = Goyo.type.rowTitle.copy(fontWeight = if (date != null) FontWeight.SemiBold else FontWeight.Medium),
            color = if (date != null) c.foreground else c.mutedForeground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(Modifier.heightIn(min = 17.dp), contentAlignment = Alignment.CenterStart) {
            if (date != null) {
                Text(
                    relative.orEmpty(),
                    style = Goyo.type.caption,
                    color = c.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                GoLine(action)
            }
        }
    }
}

/** `.vgo`: "+ Schedule next visit" (13 medium, foreground, 14 px +). */
@Composable
private fun GoLine(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceXs),
    ) {
        GoyoIcon(GoyoIcons.Add, null, size = 14.dp, tint = Goyo.colors.foreground)
        Text(
            text,
            style = Goyo.type.rowMetaStrong,
            color = Goyo.colors.foreground,
            maxLines = 1,
        )
    }
}

/** `.vhist`: date (116 wide, muted, tabular; bold foreground when upcoming) · note (14), rule under it. */
@Composable
private fun HistoryRow(a: Appointment, upcoming: Boolean, onClick: () -> Unit) {
    val c = Goyo.colors
    val style = Goyo.type.labelFigures
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            Text(
                Formats.fullDate(a.date),
                Modifier.width(116.dp * minOf(Goyo.textScale, 1.7f)),
                style = if (upcoming) style.copy(fontWeight = FontWeight.SemiBold) else style,
                color = if (upcoming) c.foreground else c.mutedForeground,
                maxLines = 1,
            )
            Spacer(Modifier.width(12.dp))
            val text = buildAnnotatedString {
                append(a.note)
                if (upcoming) {
                    withStyle(SpanStyle(color = c.mutedForeground)) {
                        append(if (a.note.isBlank()) "upcoming" else " · upcoming")
                    }
                }
            }
            Text(text, Modifier.weight(1f), style = Goyo.type.label, color = c.foreground)
        }
        Hairline()
    }
}

/**
 * Timeline (`vtl`): one vertical line; upcoming visits above a red "Today · Dec 3rd (Thu)" line (the next one with a
 * filled dot), past visits below, newest first. An empty side is a dashed-dot slot that is itself the control.
 */
@Composable
internal fun TimelineView(
    visits: GroupVisits,
    today: LocalDate,
    onSlot: (Slot) -> Unit,
    onVisit: (Appointment) -> Unit,
) {
    // `.vtl` pads 16; tappable items reach 8 further out (`.it.tap`), so every item gets 8 of its own.
    Column(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp)) {
        if (visits.upcoming.isEmpty()) {
            TimelineItem(Dot.Ghost, onClick = {
                onSlot(Slot.Next)
            }) { SlotText("Not scheduled", "Schedule next visit") }
        } else {
            visits.upcoming.asReversed().forEach { a ->
                TimelineItem(Dot.Up, onClick = { onVisit(a) }) {
                    VisitText(
                        AppointmentFormats.dayTime(a, today),
                        AppointmentFormats.relative(a.date, today),
                        a.note,
                        bold = true,
                    )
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
                        Formats.fullDate(a.date),
                        if (i == 0) AppointmentFormats.relative(a.date, today) else null,
                        a.note,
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
                            c.mutedForeground,
                            radius = r,
                            style = Stroke(
                                stroke,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx())),
                            ),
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
    Text(
        title,
        style = Goyo.type.rowTitle.copy(fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium),
        color = c.foreground,
    )
    if (sub != null) Text(sub, style = Goyo.type.rowMeta, color = c.mutedForeground)
    if (note.isNotBlank()) Text(note, Modifier.padding(top = 2.dp), style = Goyo.type.label, color = c.foreground)
}

/** `.it.ghost`: muted title and the `.vgo` action under it, 2 px apart. */
@Composable
private fun SlotText(title: String, action: String) {
    Column(verticalArrangement = Arrangement.spacedBy(GoyoDimens.spaceXxs)) {
        Text(title, style = Goyo.type.rowTitle, color = Goyo.colors.mutedForeground)
        GoLine(action)
    }
}

/** `.vtl .today`: "Today · Dec 3rd (Thu)" in 11 bold `--today`, then a 1.5 px rule in the same red. */
@Composable
private fun TodayLine(today: LocalDate) {
    val red = Goyo.colors.today
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceMd),
    ) {
        Text(
            AppointmentFormats.todayLine(today),
            style = Goyo.type.section.copy(fontWeight = FontWeight.Bold),
            color = red,
        )
        Box(Modifier.weight(1f).height(1.5.dp).background(red))
    }
}
