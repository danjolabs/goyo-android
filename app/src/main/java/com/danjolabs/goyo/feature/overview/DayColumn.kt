package com.danjolabs.goyo.feature.overview

import com.danjolabs.goyo.data.model.Id
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.danjolabs.goyo.data.model.Task
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.PersonaDot
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt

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

/** Where hour [h] is on the grid, with an hour [hourDp] tall. */
private fun hourY(h: Float, hourDp: Float): Dp = (h * hourDp + GRID_TOP_DP).dp

/**
 * `.hday .ev`: the day column. An **All-day** strip on top (the day's date-only appointments), the hour grid (timed
 * appointments as blocks; a red now-line on today), and, when [showTasks], the day's tasks: each task due at a time
 * on its hour line, and a **Due** strip at the foot with the first task due that day at no particular time and
 * "+N" for the rest, which opens the carousel on Tasks ([onShowAllTasks]).
 *
 * With [showTasks] (the carousel closed), blocks and timed tasks share the grid's item area (right of the gutter)
 * as [DAY_TASK_LAYOUT] says ([DayGridLayout]): by default each takes the full width, and only where a task's row
 * overlaps a block do they split, the block in the left half and the task in the right, so the task never covers
 * it. Tasks at (nearly) the same time stack, each row below the one before ([DayGridLayout.rowDrops]). Without (the carousel open, which lists the tasks already), the column shows no tasks and the blocks take the
 * whole item area. Tapping an appointment opens its group ([onOpenAppointment] gets the group id).
 *
 * [showTasks] is where the carousel is headed; [tasksShown] is how far the tasks are shown right now (1 − how far
 * the carousel is open), so as it moves the tasks fade, the Due strip grows or shrinks, and split blocks move
 * between the left half and the full width with it, in step. [restWidth] is the column's width once the carousel
 * stops, which the blocks' text is laid out for.
 *
 * Pinching the grid zooms it, from the whole day on screen to a few hours ([GridZoom]), keeping the time between the
 * fingers in place; a double tap goes back to the usual hour height. The zoom is [OverviewState.hourDp], shared by
 * every day.
 */
@Composable
fun DayColumn(
    state: OverviewState,
    day: LocalDate,
    now: LocalDateTime,
    appointments: DayAppointments,
    timed: List<Task>,
    untimed: List<Task>,
    showTasks: Boolean,
    tasksShown: Float,
    restWidth: Dp,
    onOpenAppointment: (Id) -> Unit,
    onOpenTask: (Id) -> Unit,
    onShowAllTasks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        val gutter = rememberGutter()
        Strip("All-day", gutter) {
            FlowRow(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                appointments.allDay.forEach { AllDayAppointment(it, onClick = { onOpenAppointment(it.group.id) }) }
            }
        }
        Hairline()
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            // Placed as with the tasks shown; where they are hidden, the blocks take the full width instead.
            val hourDp = state.hourDp
            val grid = remember(appointments.timed, timed, hourDp) {
                DayGridLayout.of(OverviewAppointments.lanes(appointments.timed), timed, hourDp = hourDp)
            }
            HourGrid(
                state, day, now, grid, tasksShown, showTasks, restWidth - gutter - ITEM_END,
                onOpenAppointment, onOpenTask, gutter,
            )
        }
        if (tasksShown > 0f) {
            Column(Modifier.revealHeight(tasksShown).alpha(tasksShown)) {
                Hairline()
                Strip("Due", gutter) {
                    DueLine(untimed, onOpenTask, onShowAllTasks, Modifier.weight(1f))
                }
            }
        }
    }
}

/** Space between the item area and the column's right edge. */
private val ITEM_END = 6.dp

/**
 * Takes [fraction] of the content's height, showing its top part, so the content can grow in from its top edge
 * (the Due strip as the carousel closes).
 */
private fun Modifier.revealHeight(fraction: Float): Modifier = clipToBounds().layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0))
    layout(placeable.width, (placeable.height * fraction).roundToInt()) { placeable.place(0, 0) }
}

/** The strip labels, measured for the gutter so neither wraps. */
private val STRIP_LABELS = listOf("All-day", "Due")

/** Space between a strip label and its content. */
private val STRIP_LABEL_END = 8.dp

@Composable
private fun stripLabelStyle() = Goyo.type.caption.copy(fontSize = 10.sp, lineHeight = 11.sp)

/**
 * `.strip`: a muted band with a small right-aligned label in the [gutter] and the [content] after it (which takes
 * the rest of the width with `weight`). The label ends [STRIP_LABEL_END] short of the gutter's edge and never wraps
 * ("All-da / y").
 */
@Composable
private fun Strip(
    label: String,
    gutter: Dp,
    content: @Composable RowScope.() -> Unit,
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
        content()
    }
}

/**
 * The Due strip's one line: the first of [untimed] (cut with "…") and, when there are more, "+N" after it, which
 * always stays visible. "+N" opens the carousel on Tasks ([onShowAll]), which lists them all. Its touch target is
 * [GoyoDimens.targetMin] square, reaching above and below its 24 dp row so the strip keeps its height.
 */
@Composable
private fun DueLine(untimed: List<Task>, onOpenTask: (Id) -> Unit, onShowAll: () -> Unit, modifier: Modifier = Modifier) {
    val first = untimed.firstOrNull() ?: return
    val more = untimed.size - 1
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        TaskMark(first, onClick = { onOpenTask(first.id) }, Modifier.weight(1f, fill = false))
        if (more > 0) {
            val description = "$more more tasks due"
            Box(
                Modifier
                    .overflowHeight(24.dp)
                    .sizeIn(minWidth = GoyoDimens.targetMin, minHeight = GoyoDimens.targetMin)
                    .clickable(role = Role.Button, onClickLabel = "Open Tasks", onClick = onShowAll)
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "+$more",
                    style = Goyo.type.caption.copy(fontFeatureSettings = "tnum"),
                    color = Goyo.colors.mutedForeground,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * Tells the parent the content is [height] tall while it is laid out at its own (larger) height, centred, so a
 * touch target can reach past a short row without making the row taller.
 */
private fun Modifier.overflowHeight(height: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val h = height.roundToPx()
    layout(placeable.width, h) { placeable.place(0, (h - placeable.height) / 2) }
}

/**
 * The scrolling 24-hour grid. Drawn bottom to top: hour labels, appointment blocks, timed tasks, then the now-line
 * across the full width. Each block and task takes the whole item area (right of the gutter) or, where [grid] says
 * so, its left half (blocks) or right half (tasks). Small hours have a label every second hour only.
 */
@Composable
private fun HourGrid(
    state: OverviewState,
    day: LocalDate,
    now: LocalDateTime,
    grid: DayGrid,
    tasksShown: Float,
    showTasks: Boolean,
    restItemWidth: Dp,
    onOpenAppointment: (Id) -> Unit,
    onOpenTask: (Id) -> Unit,
    gutter: Dp,
) {
    val c = Goyo.colors
    val today = now.toLocalDate()
    val hourDp = state.hourDp
    val scope = rememberCoroutineScope()
    Box(
        Modifier
            .fillMaxSize()
            .pinchToZoom(state)
            .pointerInput(state) {
                detectTapGestures(
                    onDoubleTap = { at ->
                        scope.launch {
                            animate(state.hourDp, GridZoom.DEFAULT) { v, _ -> state.zoomTo(v, at.y, density) }
                        }
                    },
                )
            }
            .layout { measurable, constraints ->
                // Read so a zoom lays the grid out again, which is when its scroll can follow.
                state.hourDp
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    state.applyZoomScroll()
                    placeable.place(0, 0)
                }
            }
            .verticalScroll(state.gridScroll),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(hourY(24f, hourDp) + GRID_TOP_DP.dp)
                .drawBehind {
                    for (h in 0..24) {
                        val y = hourY(h.toFloat(), hourDp).toPx()
                        drawLine(c.border, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                },
        ) {
            // Hour labels sit in the gutter on their line, on the background so the line stops short of them.
            for (h in 0..23 step GridZoom.labelStep(hourDp)) {
                Text(
                    OverviewFormats.hour(h),
                    Modifier
                        .offset(x = 6.dp, y = hourY(h.toFloat(), hourDp) - 8.dp)
                        .height(16.dp)
                        .background(c.background)
                        .padding(horizontal = 2.dp),
                    style = Goyo.type.rowTime.copy(fontSize = 11.sp, lineHeight = 16.sp),
                    color = c.mutedForeground,
                )
            }
            // The item area: from the gutter to 6 dp short of the edge.
            BoxWithConstraints(Modifier.padding(start = gutter, end = ITEM_END).fillMaxWidth()) {
                fun blockWidth(area: Dp, split: Float): Dp =
                    lerp(area - BLOCK_START, area / 2 - BLOCK_START - HALF_GAP, split)
                grid.blocks.forEach { (s, inHalf) ->
                    // Between the full width (tasks hidden) and the left half (shown), as far as the tasks are shown.
                    TimedAppointment(
                        s, hourDp, BLOCK_START,
                        areaWidth = blockWidth(maxWidth, if (inHalf) tasksShown else 0f),
                        // The text is laid out for where the block comes to rest, so it doesn't change from frame to
                        // frame while the carousel moves.
                        restAreaWidth = blockWidth(restItemWidth, if (inHalf && showTasks) 1f else 0f),
                        onClick = { onOpenAppointment(s.item.group.id) },
                    )
                }
                if (tasksShown > 0f) {
                    // A task in the right half starts where the split blocks end, so it slides in from the right edge
                    // and out to it as they widen, never over them.
                    val half = lerp(maxWidth, maxWidth / 2, tasksShown)
                    grid.tasks.forEach { (t, inHalf, drop) ->
                        if (inHalf) {
                            TimedTask(t, hourDp, half, maxWidth - half, drop.dp, tasksShown, onClick = { onOpenTask(t.id) })
                        } else {
                            TimedTask(t, hourDp, 0.dp, maxWidth, drop.dp, tasksShown, onClick = { onOpenTask(t.id) })
                        }
                    }
                }
            }
            if (day == today) NowLine(now, hourDp, gutter)
        }
    }
}

/**
 * Two fingers on the grid zoom it, the time between them staying put. Taken before the scroll sees them, so a pinch
 * never scrolls too; one finger is left to the scroll.
 */
private fun Modifier.pinchToZoom(state: OverviewState): Modifier = pointerInput(state) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.count { it.pressed } >= 2) {
                val zoom = event.calculateZoom()
                if (zoom != 1f) state.zoomTo(state.hourDp * zoom, event.calculateCentroid().y, density)
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
    }
}

/** Space between the gutter and an appointment block (canvas `.ph`: left 44 px on a 40 px gutter). */
private val BLOCK_START = 4.dp

/** Space above and below a block's text. */
private val BLOCK_PAD_V = 4.dp

/** Space left and right of a block's text. */
private val BLOCK_PAD_H = 6.dp

/** The block's accent bar on the left. */
private val BLOCK_BAR = 3.dp

/** Space between a block's title and its time on one line. */
private val TITLE_TIME_GAP = 4.dp

/** Space between the appointments' half of the item area and the tasks' half. */
private val HALF_GAP = 4.dp

/** Space between blocks side by side. */
private val BLOCK_GAP = 2.dp

/**
 * `.ph` (the canvas's "Events · layout to be decided" placeholder, made real): a timed appointment as a block from
 * its start to its end on this day ([DayAppointment.startMinute]–[DayAppointment.endMinute]: from 00:00 or to 24:00
 * where it runs over midnight; [OverviewAppointments.NOMINAL_MINUTES] long when it has no end), 1 px below its line
 * and 3 px short of the end, as the canvas draws `.ph`. A light tint of the persona colour with an accent bar on the
 * left. Its text is as [BlockText.lines] says, measured here: a wide block has the group's full title in bold (as
 * `.ph b`), cut with "…", with the time ("11:00–12:00", "22:00–01:30 +1d", or just the start without an end) after
 * it, which always shows, and the note on the second line; a narrow one (too little room for the title beside the
 * time) has the time, then the title. The second line, cut with "…", is left out when the block is too short for
 * two lines, and a block too thin for any text ([BlockText.MIN_TEXT_DP]) is bare. Blocks that overlap share the width ([TimedSlot]). A passed one
 * ([com.danjolabs.goyo.data.model.Appointment.hasPassed]: at its end, or at its start when it has none) is muted.
 */
@Composable
private fun TimedAppointment(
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
    val accent = c.persona(a.color)
    val start = OverviewAppointments.startMinute(a) / 60f
    val end = OverviewAppointments.endMinute(a) / 60f
    val gap = if (slot.lane < slot.lanes - 1) BLOCK_GAP else 0.dp
    val laneWidth = areaWidth / slot.lanes
    val blockWidth = laneWidth - gap
    // What the text is laid out for: the block's width once the carousel stops moving ([areaWidth] at rest).
    val restBlockWidth = restAreaWidth / slot.lanes - gap
    val height = hourY(end, hourDp) - hourY(start, hourDp) - 3.dp
    val titleStyle = Goyo.type.caption.copy(fontWeight = FontWeight.SemiBold)
    val timeStyle = Goyo.type.caption.copy(fontFeatureSettings = "tnum")
    val timeText = OverviewFormats.timeRange(time, a.appointment.validEnd)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val lines = remember(a.title, timeText, restBlockWidth, height, titleStyle, timeStyle, density) {
        fun width(text: String, style: TextStyle): Float =
            with(density) { measurer.measure(text, style, maxLines = 1, softWrap = false).size.width.toDp().value }
        val lineHeight = with(density) { titleStyle.lineHeight.toDp() }
        BlockText.lines(
            textWidth = (restBlockWidth - BLOCK_BAR - BLOCK_PAD_H * 2).value,
            titleWidth = width(a.title, titleStyle),
            timeWidth = width(timeText, timeStyle),
            gap = TITLE_TIME_GAP.value,
            linesThatFit = ((height - BLOCK_PAD_V * 2) / lineHeight).toInt(),
            hasNote = a.appointment.note.isNotBlank(),
        )
    }
    val shape = RoundedCornerShape(6.dp)
    Row(
        Modifier
            .offset(x = areaStart + laneWidth * slot.lane, y = hourY(start, hourDp) + 1.dp)
            .width(blockWidth)
            .height(height)
            .alpha(if (a.passed) 0.5f else 1f)
            .clip(shape)
            .background(c.background)
            .background(accent.copy(alpha = if (c.isDark) 0.28f else 0.16f))
            .clickable(role = Role.Button, onClickLabel = "Open appointment", onClick = onClick),
    ) {
        Box(Modifier.width(BLOCK_BAR).fillMaxHeight().background(accent))
        Column(Modifier.weight(1f).padding(horizontal = BLOCK_PAD_H, vertical = BLOCK_PAD_V)) {
            lines.forEach { line ->
                when (line) {
                    BlockLine.TitleAndTime -> Row(horizontalArrangement = Arrangement.spacedBy(TITLE_TIME_GAP)) {
                        Text(
                            a.title, Modifier.weight(1f, fill = false), style = titleStyle, color = c.foreground,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(timeText, style = timeStyle, color = c.mutedForeground, maxLines = 1, softWrap = false)
                    }
                    BlockLine.Note -> Text(
                        a.appointment.note, style = Goyo.type.caption, color = c.mutedForeground,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    BlockLine.Time ->
                        Text(timeText, style = timeStyle, color = c.mutedForeground, maxLines = 1, softWrap = false)
                    BlockLine.Title -> Text(
                        a.title, style = titleStyle, color = c.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * `.phc` made real: a date-only appointment in the All-day strip, a chip on the background with the persona dot and
 * the group's full title (cut with "…"). A passed one is muted.
 */
@Composable
private fun AllDayAppointment(a: DayAppointment, onClick: () -> Unit) {
    val c = Goyo.colors
    Row(
        Modifier
            .height(24.dp)
            .alpha(if (a.passed) 0.5f else 1f)
            .clip(RoundedCornerShape(6.dp))
            .background(c.background)
            .clickable(role = Role.Button, onClickLabel = "Open appointment", onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        PersonaDot(a.color)
        Text(
            a.title, Modifier.weight(1f, fill = false),
            style = Goyo.type.caption.copy(fontWeight = FontWeight.Medium), color = c.foreground,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * `.tkt`: a task due at a time. A task has a due point, not a span, so it gets no box: borderless text on its hour
 * line (on the background, so the light hour line stops at it) with a darker line running on after it to the end of
 * its area, [width] wide from [start] (the item area, or its right half where it shares the time with a block). The
 * row is [TASK_ROW_DP] tall, [drop] below its hour line where it would cover the task before it (the line then runs
 * on its row). The title is cut with "…"; the time always shows.
 */
@Composable
private fun TimedTask(task: Task, hourDp: Float, start: Dp, width: Dp, drop: Dp, alpha: Float, onClick: () -> Unit) {
    val c = Goyo.colors
    val time = task.dueTime ?: return
    val ink = c.foreground.copy(alpha = 0.5f)
    Row(
        Modifier
            .offset(x = start, y = hourY(time.hour + time.minute / 60f, hourDp) - (TASK_ROW_DP / 2).dp + drop)
            .alpha(alpha)
            .width(width)
            .height(TASK_ROW_DP.dp)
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
        GoyoIcon(if (done) GoyoIcons.Done else GoyoIcons.NotDone, null, size = 13.dp, tint = c.mutedForeground)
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
private fun NowLine(now: LocalDateTime, hourDp: Float, gutter: Dp) {
    val c = Goyo.colors
    val y = hourY(now.hour + now.minute / 60f, hourDp)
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
                .background(c.todayFill, CircleShape)
                .padding(horizontal = NOW_PILL_PAD, vertical = 1.dp),
            style = nowPillStyle(),
            color = c.onToday,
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
