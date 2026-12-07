package com.danjolabs.goyo.feature.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danjolabs.goyo.data.Task
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.icons.Lucide
import com.danjolabs.goyo.ui.theme.Goyo
import java.time.LocalDate
import java.time.LocalDateTime

/** Width of the hour labels' gutter; strip labels, the now-line and timed tasks start here (canvas 40 px). */
private val GUTTER = 40.dp

private fun hourY(h: Float): Dp = (h * HOUR_DP + GRID_TOP_DP).dp

/**
 * `.hday .ev`: the day column. An **All-day** strip on top, the hour grid (events are placeholders until their
 * layout is decided; a task due at a time sits on its hour line; a red now-line on today), and a **Due** strip at
 * the foot with the tasks due that day at no particular time.
 */
@Composable
fun DayColumn(
    state: OverviewState,
    day: LocalDate,
    now: LocalDateTime,
    timed: List<Task>,
    untimed: List<Task>,
    onOpenTask: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = now.toLocalDate()
    Column(modifier) {
        Strip("All-day") {
            if (EventPlaceholders.hasAllDay(day, today)) {
                Text(
                    "All-day event · placeholder",
                    Modifier
                        .weight(1f)
                        .background(Goyo.colors.background, RoundedCornerShape(6.dp))
                        .dashedBorder(Goyo.colors.border, 6.dp)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    style = Goyo.type.caption, color = Goyo.colors.mutedForeground,
                )
            }
        }
        Hairline()
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            HourGrid(state, day, now, timed, onOpenTask)
            Text(
                "Events · layout to be decided",
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = GUTTER + 4.dp, end = 6.dp, bottom = 8.dp)
                    .fillMaxWidth()
                    .background(Goyo.colors.muted, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                style = Goyo.type.caption.copy(fontSize = 11.sp),
                color = Goyo.colors.mutedForeground,
                textAlign = TextAlign.Center,
            )
        }
        Hairline()
        Strip("Due") {
            untimed.forEach { TaskMark(it, onClick = { onOpenTask(it.id) }) }
        }
    }
}

/** `.strip`: a muted band with a small right-aligned label in the gutter and wrapping content. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Strip(label: String, content: @Composable androidx.compose.foundation.layout.FlowRowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 34.dp)
            .background(Goyo.colors.muted)
            .padding(top = 5.dp, bottom = 5.dp, end = 6.dp),
    ) {
        Text(
            label,
            Modifier.width(GUTTER).padding(top = 5.dp, end = 4.dp),
            style = Goyo.type.caption.copy(fontSize = 10.sp, lineHeight = 11.sp),
            color = Goyo.colors.mutedForeground,
            textAlign = TextAlign.End,
        )
        FlowRow(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content,
        )
    }
}

/** The scrolling 24-hour grid. */
@Composable
private fun HourGrid(
    state: OverviewState,
    day: LocalDate,
    now: LocalDateTime,
    timed: List<Task>,
    onOpenTask: (Long) -> Unit,
) {
    val c = Goyo.colors
    val today = now.toLocalDate()
    Box(Modifier.fillMaxSize().verticalScroll(state.gridScroll)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(hourY(24f) + GRID_TOP_DP.dp)
                .drawBehind {
                    for (h in 0..24) {
                        val y = hourY(h.toFloat()).toPx()
                        drawLine(c.border, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                },
        ) {
            // Hour labels sit on their line, on the background so the line stops short of them.
            for (h in 0..23) {
                Text(
                    OverviewFormats.hour(h),
                    Modifier
                        .offset(x = 6.dp, y = hourY(h.toFloat()) - 8.dp)
                        .height(16.dp)
                        .background(c.background)
                        .padding(horizontal = 2.dp),
                    style = Goyo.type.rowTime.copy(fontSize = 11.sp, lineHeight = 16.sp),
                    color = c.mutedForeground,
                )
            }
            EventPlaceholders.blocks(day, today).forEach { b -> PlaceholderBlock(b) }
            timed.forEach { t -> TimedTask(t, onClick = { onOpenTask(t.id) }) }
            if (day == today) NowLine(now)
        }
    }
}

/** `.ph`: a dashed, hatched box standing in for an event. */
@Composable
private fun PlaceholderBlock(b: EventPlaceholders.Block) {
    val c = Goyo.colors
    val shape = RoundedCornerShape(8.dp)
    Column(
        Modifier
            .offset(y = hourY(b.from) + 1.dp)
            .padding(start = GUTTER + 4.dp, end = 6.dp)
            .fillMaxWidth()
            .height(((b.to - b.from) * HOUR_DP - 3).dp)
            .background(c.background, shape)
            .hatched(c.muted.copy(alpha = 0.7f), 8.dp)
            .dashedBorder(c.border, 8.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            "Event", style = Goyo.type.caption.copy(fontWeight = FontWeight.SemiBold),
            color = c.foreground.copy(alpha = 0.7f), maxLines = 1,
        )
        if (b.label.isNotEmpty()) Text(b.label, style = Goyo.type.caption, color = c.mutedForeground, maxLines = 1)
    }
}

/**
 * `.tkt`: a task due at a time. A task has a due point, not a span, so it gets no box: borderless text on its hour
 * line (on the background, so the light hour line stops at it) with a darker line running on after it to the edge.
 * The title is cut with "…"; the time always shows.
 */
@Composable
private fun TimedTask(task: Task, onClick: () -> Unit) {
    val c = Goyo.colors
    val time = task.dueTime ?: return
    val ink = c.foreground.copy(alpha = 0.5f)
    Row(
        Modifier
            .offset(y = hourY(time.hour + time.minute / 60f) - 12.dp)
            .padding(start = GUTTER, end = 6.dp)
            .fillMaxWidth()
            .height(24.dp)
            .drawBehind {
                val y = size.height / 2
                drawLine(ink, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5.dp.toPx())
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TaskMark(task, onClick, Modifier.weight(1f, fill = false).background(c.background), at = OverviewFormats.time(time))
        Spacer(Modifier.width(12.dp))
    }
}

/**
 * `.tkc`: a task as a line of text: a 13 px circle (ticked when done), the title cut with "…", and [at] after it.
 * Done ones are muted and struck through.
 */
@Composable
private fun TaskMark(task: Task, onClick: () -> Unit, modifier: Modifier = Modifier, at: String? = null) {
    val c = Goyo.colors
    val done = task.completedAt != null
    Row(
        modifier
            .height(24.dp)
            .clickable(role = Role.Button, onClickLabel = "Open task", onClick = onClick)
            .padding(start = 2.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        GoyoIcon(if (done) Lucide.CircleCheck else Lucide.Circle, null, size = 13.dp, tint = c.mutedForeground)
        Text(
            task.title,
            Modifier.weight(1f, fill = false),
            style = Goyo.type.caption.copy(fontWeight = FontWeight.Medium),
            color = if (done) c.mutedForeground else c.foreground,
            textDecoration = if (done) TextDecoration.LineThrough else null,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (at != null) {
            Text(
                buildAnnotatedString { withStyle(SpanStyle(fontFeatureSettings = "tnum")) { append(at) } },
                style = Goyo.type.caption, color = c.mutedForeground, maxLines = 1, softWrap = false,
            )
        }
    }
}

/** `.now`, `.nowt`: the red now-line with a dot at its start and the time in the gutter. */
@Composable
private fun NowLine(now: LocalDateTime) {
    val c = Goyo.colors
    val y = hourY(now.hour + now.minute / 60f)
    Box(Modifier.offset(x = GUTTER, y = y - 1.dp).fillMaxWidth().height(2.dp).background(c.today))
    Box(Modifier.offset(x = GUTTER - 4.dp, y = y - 4.dp).size(8.dp).background(c.today, CircleShape))
    Text(
        OverviewFormats.time(now.toLocalTime()),
        Modifier.offset(x = 2.dp, y = y - 7.dp).background(c.background).padding(horizontal = 1.dp),
        style = Goyo.type.badge.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, lineHeight = 13.sp),
        color = c.today,
    )
}

/** A 1.5 dp dashed outline (`border: 1.5px dashed`), drawn over the content's edge. */
internal fun Modifier.dashedBorder(color: Color, radius: Dp): Modifier = drawBehind {
    val w = 1.5.dp.toPx()
    drawRoundRect(
        color,
        topLeft = Offset(w / 2, w / 2),
        size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
    )
}

/** `repeating-linear-gradient(135deg, transparent 0 6px, … 6px 12px)`: diagonal hatching inside a rounded box. */
private fun Modifier.hatched(color: Color, radius: Dp): Modifier = drawBehind {
    val step = 12.dp.toPx()
    val band = 6.dp.toPx()
    val clip = Path().apply {
        addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius.toPx())))
    }
    clipPath(clip) {
        // Bands run from bottom-left to top-right, `band` wide and `step` apart measured across them.
        val d = size.width + size.height
        var x = -size.height
        while (x < d) {
            drawLine(color, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = band)
            x += step * 1.414f
        }
    }
}
