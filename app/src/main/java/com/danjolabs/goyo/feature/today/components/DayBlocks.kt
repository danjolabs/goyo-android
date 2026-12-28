package com.danjolabs.goyo.feature.today.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.tasks.Task
import com.danjolabs.goyo.feature.today.logic.BlockLine
import com.danjolabs.goyo.feature.today.logic.BlockText
import com.danjolabs.goyo.feature.today.logic.DayAppointment
import com.danjolabs.goyo.feature.today.logic.PlacedTask
import com.danjolabs.goyo.feature.today.logic.TASK_ROW_DP
import com.danjolabs.goyo.feature.today.logic.TimedSlot
import com.danjolabs.goyo.feature.today.logic.TodayAppointments
import com.danjolabs.goyo.feature.today.logic.TodayFormats
import com.danjolabs.goyo.ui.components.AreaDot
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo

/** Space between the gutter and an appointment block. */
internal val BLOCK_START = 4.dp

/** Space above and below a block's text. */
private val BLOCK_PAD_V = 4.dp

/** Space left and right of a block's text. */
private val BLOCK_PAD_H = 6.dp

/** The block's accent bar on the left. */
private val BLOCK_BAR = 3.dp

/** Space between a block's title and its time on one line. */
private val TITLE_TIME_GAP = 4.dp

/**
 * `.ph`: a timed appointment as a block from
 * its start to its end on this day ([DayAppointment.startMinute]–[DayAppointment.endMinute]: from 00:00 or to 24:00
 * where it runs over midnight; [TodayAppointments.NOMINAL_MINUTES] long when it has no end), 1 px below its line
 * and 3 px short of the end, as the canvas draws `.ph`. A light tint of the area colour with an accent bar on the
 * left. Its text is as [BlockText.lines] says, measured here: a wide block has the group's full title in bold (as
 * `.ph b`), cut with "…", with the time ("11:00–12:00", "22:00–01:30 +1d", or just the start without an end) after
 * it, which always shows, and the note on the second line; a narrow one (too little room for the title beside the
 * time) has the time, then the title. The second line, cut with "…", is left out when the block is too short for
 * two lines, and a block too thin for any text ([BlockText.MIN_TEXT_DP]) is bare. Blocks that overlap share the width ([TimedSlot]). A passed one
 * ([com.danjolabs.goyo.data.appointments.Appointment.hasPassed]: at its end, or at its start when it has none) is muted.
 */
@Composable
internal fun TimedAppointment(
    slot: TimedSlot,
    hourDp: Float,
    areaStart: Dp,
    areaWidth: Dp,
    restAreaWidth: Dp,
    onClick: () -> Unit,
) {
    val c = Goyo.colors
    val a = slot.item
    val time = a.appointment.start ?: return
    val accent = c.area(a.color)
    val start = TodayAppointments.startMinute(a) / 60f
    val end = TodayAppointments.endMinute(a) / 60f
    val gap = if (slot.lane < slot.lanes - 1) BLOCK_GAP else 0.dp
    val laneWidth = areaWidth / slot.lanes
    val blockWidth = laneWidth - gap
    // What the text is laid out for: the block's width once the carousel stops moving ([areaWidth] at rest).
    val restBlockWidth = restAreaWidth / slot.lanes - gap
    val height = hourY(end, hourDp) - hourY(start, hourDp) - 3.dp
    val titleStyle = Goyo.type.caption.copy(fontWeight = FontWeight.SemiBold)
    val timeStyle = Goyo.type.caption.copy(fontFeatureSettings = "tnum")
    val density = LocalDensity.current
    val scale = Goyo.textScale
    val measurer = rememberTextMeasurer()
    val textWidth = restBlockWidth - BLOCK_BAR - BLOCK_PAD_H * 2
    val timeText = TodayFormats.timeRange(time, a.appointment.validEnd).let { range ->
        // Larger text rarely leaves room for both times in a narrow block, and half an end time misleads.
        val fits = scale == 1f ||
            with(density) { measurer.measure(range, timeStyle, maxLines = 1).size.width.toDp() } <= textWidth
        if (fits) range else TodayFormats.time(time.toLocalTime())
    }
    val lines = remember(a.title, timeText, restBlockWidth, height, titleStyle, timeStyle, density) {
        fun width(text: String, style: TextStyle): Float =
            with(density) { measurer.measure(text, style, maxLines = 1, softWrap = false).size.width.toDp().value }
        val lineHeight = with(density) { titleStyle.lineHeight.toDp() }
        BlockText.lines(
            // As at the usual text size, which the least widths are for.
            textWidth = textWidth.value / scale,
            titleWidth = width(a.title, titleStyle) / scale,
            timeWidth = width(timeText, timeStyle) / scale,
            gap = TITLE_TIME_GAP.value / scale,
            linesThatFit = ((height - BLOCK_PAD_V * 2) / lineHeight).toInt(),
            hasNote = a.appointment.note.isNotBlank(),
        )
    }
    val shape = RoundedCornerShape(6.dp)
    // Only the colour of a passed one fades: its text has to stay readable.
    val strength = if (a.passed) 0.5f else 1f
    val ink = if (a.passed) c.mutedForeground else c.foreground
    Row(
        Modifier
            .offset(x = areaStart + laneWidth * slot.lane, y = hourY(start, hourDp) + 1.dp)
            .width(blockWidth)
            .height(height)
            .clip(shape)
            .background(c.background)
            .background(accent.copy(alpha = (if (c.isDark) 0.28f else 0.16f) * strength))
            .clickable(role = Role.Button, onClickLabel = "Open appointment", onClick = onClick),
    ) {
        Box(Modifier.width(BLOCK_BAR).fillMaxHeight().background(accent.copy(alpha = strength)))
        Column(Modifier.weight(1f).padding(horizontal = BLOCK_PAD_H, vertical = BLOCK_PAD_V)) {
            lines.forEach { line ->
                when (line) {
                    BlockLine.TitleAndTime -> Row(horizontalArrangement = Arrangement.spacedBy(TITLE_TIME_GAP)) {
                        Text(
                            a.title,
                            Modifier.weight(1f, fill = false),
                            style = titleStyle,
                            color = ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(timeText, style = timeStyle, color = c.mutedForeground, maxLines = 1, softWrap = false)
                    }

                    BlockLine.Note -> Text(
                        a.appointment.note,
                        style = Goyo.type.caption,
                        color = c.mutedForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    BlockLine.Time ->
                        Text(timeText, style = timeStyle, color = c.mutedForeground, maxLines = 1, softWrap = false)

                    BlockLine.Title -> Text(
                        a.title,
                        style = titleStyle,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * `.phc` made real: a date-only appointment in the All-day strip, a chip on the background with the area dot and
 * the group's full title (cut with "…"). A passed one is muted.
 */
@Composable
internal fun AllDayAppointment(a: DayAppointment, onClick: () -> Unit) {
    val c = Goyo.colors
    Row(
        Modifier
            .height(TASK_ROW_DP.dp * Goyo.textScale)
            .clip(RoundedCornerShape(6.dp))
            .background(c.background)
            .clickable(role = Role.Button, onClickLabel = "Open appointment", onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        AreaDot(a.color)
        Text(
            a.title,
            Modifier.weight(1f, fill = false),
            style = Goyo.type.caption.copy(fontWeight = FontWeight.Medium),
            color = if (a.passed) c.mutedForeground else c.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * `.tkt`: a task due at a time. A task has a due point, not a span, so it gets no box: borderless text on its hour
 * line (on the background, so the light hour line stops at it) with a darker line running on after it to the end of
 * its area, [width] wide from [start] (the item area, or its right half where it shares the time with a block). The
 * row is [TASK_ROW_DP] tall, [PlacedTask.drop] below its hour line where it would cover the task before it (the line
 * then runs on its row). The title is cut with "…"; the time always shows. Tasks due at the same time are listed
 * under the first ([PlacedTask.leads]), without a line or a time of their own; a screen reader still says the time.
 */
@Composable
internal fun TimedTask(placed: PlacedTask, hourDp: Float, start: Dp, width: Dp, alpha: Float, onClick: () -> Unit) {
    val c = Goyo.colors
    val (task, _, drop, leads) = placed
    val time = task.dueTime ?: return
    val ink = c.foreground.copy(alpha = 0.5f)
    val rowHeight = TASK_ROW_DP.dp * Goyo.textScale
    Row(
        Modifier
            .offset(x = start, y = hourY(time.hour + time.minute / 60f, hourDp) - rowHeight / 2 + drop.dp)
            .alpha(alpha)
            .width(width)
            .height(rowHeight)
            .drawBehind {
                if (!leads) return@drawBehind
                val y = size.height / 2
                drawLine(ink, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5.dp.toPx())
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TaskMark(
            task,
            onClick,
            Modifier
                .weight(1f, fill = false)
                .background(c.background)
                .semantics { if (!leads) stateDescription = TodayFormats.time(time) },
            at = TodayFormats.time(time).takeIf { leads },
        )
        Spacer(Modifier.width(12.dp))
    }
}

/**
 * `.tkc`: a task as a line of text: a 13 px circle (ticked when done), the title cut with "…", and [at] after it.
 * Done ones are muted and struck through.
 */
@Composable
internal fun TaskMark(task: Task, onClick: () -> Unit, modifier: Modifier = Modifier, at: String? = null) {
    val c = Goyo.colors
    val done = task.completedAt != null
    Row(
        modifier
            .height(TASK_ROW_DP.dp * Goyo.textScale)
            .clickable(role = Role.Button, onClickLabel = "Open task", onClick = onClick)
            .padding(start = 2.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        GoyoIcon(if (done) GoyoIcons.Done else GoyoIcons.NotDone, null, size = 13.dp, tint = c.mutedForeground)
        Text(
            task.title,
            Modifier.weight(1f, fill = false),
            style = Goyo.type.caption.copy(fontWeight = FontWeight.Medium),
            color = if (done) c.mutedForeground else c.foreground,
            textDecoration = if (done) TextDecoration.LineThrough else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (at != null) {
            Text(
                buildAnnotatedString { withStyle(SpanStyle(fontFeatureSettings = "tnum")) { append(at) } },
                style = Goyo.type.caption,
                color = c.mutedForeground,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
