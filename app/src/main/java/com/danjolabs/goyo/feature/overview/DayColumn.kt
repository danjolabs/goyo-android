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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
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

/** The least width of the day column's gutter (canvas 40 px). */
private val GUTTER = 40.dp

/**
 * The day column's one gutter: the strip labels, the hour labels and the now-line's time pill sit in it; strip
 * content, timed tasks and the now-line start at its edge, so everything lines up on one x (where a separator could
 * be drawn). At least [GUTTER]; wider if a large font makes the widest strip label (plus [STRIP_LABEL_END]) or the
 * now-line's time pill (plus [NOW_PILL_START] and half the dot) not fit.
 */
@Composable
private fun rememberGutter(): Dp {
    val labelStyle = stripLabelStyle()
    val pillStyle = nowPillStyle()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(labelStyle, pillStyle, density) {
        fun width(text: String, style: TextStyle): Dp =
            with(density) { measurer.measure(text, style, maxLines = 1, softWrap = false).size.width.toDp() }
        val label = STRIP_LABELS.maxOf { width(it, labelStyle) } + STRIP_LABEL_END
        val pill = NOW_PILL_START + width("00:00", pillStyle) + NOW_PILL_PAD * 2 + NOW_DOT / 2
        maxOf(GUTTER, label, pill)
    }
}

private fun hourY(h: Float): Dp = (h * HOUR_DP + GRID_TOP_DP).dp

/**
 * `.hday .ev`: the day column. An **All-day** strip on top (empty until events land), the hour grid (a task due
 * at a time sits on its hour line; a red now-line on today), and a **Due** strip at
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
    Column(modifier) {
        val gutter = rememberGutter()
        Strip("All-day", gutter) {}
        Hairline()
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            HourGrid(state, day, now, timed, onOpenTask, gutter)
        }
        Hairline()
        Strip("Due", gutter) {
            untimed.forEach { TaskMark(it, onClick = { onOpenTask(it.id) }) }
        }
    }
}

/** The strip labels, measured for the gutter so neither wraps. */
private val STRIP_LABELS = listOf("All-day", "Due")

/** Space between a strip label and its content. */
private val STRIP_LABEL_END = 8.dp

@Composable
private fun stripLabelStyle() = Goyo.type.caption.copy(fontSize = 10.sp, lineHeight = 11.sp)

/**
 * `.strip`: a muted band with a small right-aligned label in the [gutter] and wrapping content after it. The label
 * ends [STRIP_LABEL_END] short of the gutter's edge and never wraps ("All-da / y").
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Strip(
    label: String,
    gutter: Dp,
    content: @Composable androidx.compose.foundation.layout.FlowRowScope.() -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 34.dp)
            .background(Goyo.colors.muted)
            .padding(top = 5.dp, bottom = 5.dp, end = 6.dp),
    ) {
        Text(
            label,
            Modifier.width(gutter).padding(top = 5.dp, end = STRIP_LABEL_END),
            style = stripLabelStyle(),
            color = Goyo.colors.mutedForeground,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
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
    gutter: Dp,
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
            // Hour labels sit in the gutter on their line, on the background so the line stops short of them.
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
            timed.forEach { t -> TimedTask(t, gutter, onClick = { onOpenTask(t.id) }) }
            if (day == today) NowLine(now, gutter)
        }
    }
}

/**
 * `.tkt`: a task due at a time. A task has a due point, not a span, so it gets no box: borderless text on its hour
 * line (on the background, so the light hour line stops at it) with a darker line running on after it to the edge.
 * The title is cut with "…"; the time always shows.
 */
@Composable
private fun TimedTask(task: Task, gutter: Dp, onClick: () -> Unit) {
    val c = Goyo.colors
    val time = task.dueTime ?: return
    val ink = c.foreground.copy(alpha = 0.5f)
    Row(
        Modifier
            .offset(y = hourY(time.hour + time.minute / 60f) - 12.dp)
            .padding(start = gutter, end = 6.dp)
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
private fun NowLine(now: LocalDateTime, gutter: Dp) {
    val c = Goyo.colors
    val y = hourY(now.hour + now.minute / 60f)
    Box(Modifier.offset(x = gutter, y = y - 1.dp).fillMaxWidth().height(2.dp).background(c.today))
    // The time as a red pill with white text, ending at the dot (growing leftwards if a large font makes it wider).
    // Drawn after the hour labels, so near an hour it covers that hour's label.
    Box(
        Modifier.offset(y = y - 8.dp).width(gutter - NOW_DOT / 2).height(16.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Text(
            OverviewFormats.time(now.toLocalTime()),
            Modifier
                .wrapContentWidth(Alignment.End, unbounded = true)
                .background(c.today, CircleShape)
                .padding(horizontal = NOW_PILL_PAD, vertical = 1.dp),
            style = nowPillStyle(),
            // White on the today red in both themes (the red doesn't change with the theme).
            color = Color.White,
            maxLines = 1,
            softWrap = false,
        )
    }
    // The dot last, so nothing covers it.
    Box(Modifier.offset(x = gutter - NOW_DOT / 2, y = y - NOW_DOT / 2).size(NOW_DOT).background(c.today, CircleShape))
}

@Composable
private fun nowPillStyle() = Goyo.type.badge.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, lineHeight = 13.sp)

/** The now-line's dot, the time pill's side padding, and the least space left of the pill. */
private val NOW_DOT = 8.dp
private val NOW_PILL_PAD = 4.dp
private val NOW_PILL_START = 2.dp
