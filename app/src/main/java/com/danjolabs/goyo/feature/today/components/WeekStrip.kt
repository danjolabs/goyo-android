package com.danjolabs.goyo.feature.today.components

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.DragScope
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danjolabs.goyo.feature.today.logic.DayMarks
import com.danjolabs.goyo.feature.today.logic.TodayCalendar
import com.danjolabs.goyo.feature.today.logic.TodayState
import com.danjolabs.goyo.feature.today.logic.WeekDots
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.theme.AreaColor
import com.danjolabs.goyo.ui.theme.Goyo
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlinx.coroutines.launch

/** A day's round number with its dots under it. */
private val rowHeight @Composable get() = dayDisc + 12.dp

/** Release speed (per second) above which a pull counts as a flick and goes the way it was flung. */
private val FLICK_SPEED = 125.dp

/**
 * `.hweek`: the week strip, Sunday first, with a grab handle under it. Pull it down to open the month, push it up (or pick a day) to close it; the rows
 * between come in faded while pulling. Swipe it sideways for the next or previous week (a month when open).
 *
 * Today's number is red; the picked day is filled (red when it is today). Dots under a day ([marks], see
 * [WeekDots.marks]) mark what is on it: one per area colour of its appointments, then of its open
 * tasks due, each colour once.
 * Days outside the picked day's month are greyed (`.out`); while the month shows, the picked day's week is banded
 * (`.wr.cur`).
 */
@Composable
fun WeekStrip(state: TodayState, today: LocalDate, marks: Map<LocalDate, DayMarks>, modifier: Modifier = Modifier) {
    val c = Goyo.colors
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val rowHeight = rowHeight
    val rowPx = with(density) { rowHeight.toPx() }
    val selected = state.selected
    val month = YearMonth.from(selected)
    val grid = TodayCalendar.monthGrid(month)
    val selRow = TodayCalendar.rowOf(selected)
    val e = state.expansion

    // The pull moves the strip at once, inside the state's own drag, so no step of it can land after the release's
    // settle and cancel it (which used to leave the strip stuck part-way open).
    val pullPx = rowPx * (TodayCalendar.MONTH_ROWS - 1)
    // A release faster than this (px/s) goes the way it was flung; slower, to the nearer side.
    val flickPx = with(density) { FLICK_SPEED.toPx() }
    val pull = remember(state, pullPx) {
        object : DraggableState {
            private val dragScope = object : DragScope {
                override fun dragBy(pixels: Float) = state.dragBy(pixels / pullPx)
            }

            override fun dispatchRawDelta(delta: Float) = state.dragBy(delta / pullPx)

            override suspend fun drag(dragPriority: MutatePriority, block: suspend DragScope.() -> Unit) =
                state.drag(dragPriority) { dragScope.block() }
        }
    }
    // Whatever cut a pull or a settle short, the strip only rests on the week or the month.
    LaunchedEffect(state) {
        // Launched, so a pull that takes over (cancelling the settle) doesn't end this watch too.
        snapshotFlow { state.stranded }.collect { if (it) launch { state.settle(state.monthOpen) } }
    }
    var sideways by remember { mutableFloatStateOf(0f) }
    val swipe = rememberDraggableState { sideways += it }

    Column(
        modifier
            .fillMaxWidth()
            .draggable(
                pull,
                Orientation.Vertical,
                onDragStopped = { v ->
                    val open = when {
                        v > flickPx -> true
                        v < -flickPx -> false
                        else -> state.expansion >= 0.5f
                    }
                    state.settle(open, velocity = v / pullPx)
                },
            )
            .draggable(
                swipe,
                Orientation.Horizontal,
                onDragStarted = { sideways = 0f },
                onDragStopped = {
                    if (abs(
                            sideways,
                        ) > rowPx
                    ) {
                        state.selected = TodayCalendar.step(state.selected, sideways < 0, state.monthOpen)
                    }
                    sideways = 0f
                },
            ),
    ) {
        Column(Modifier.padding(horizontal = 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp)) {
                TodayCalendar.weekdayInitials.forEach {
                    Text(
                        it,
                        Modifier.weight(1f),
                        style = Goyo.type.caption,
                        color = c.mutedForeground,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            // The rows: the picked day's week alone, or the whole month, revealed downwards from that week.
            val rows = 1f + e * (TodayCalendar.MONTH_ROWS - 1)
            Box(Modifier.fillMaxWidth().height(rowHeight * rows).clipToBounds()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(Alignment.Top, unbounded = true)
                        .offset(y = if (e > 0f) -rowHeight * (selRow * (1f - e)) else 0.dp),
                ) {
                    grid.forEachIndexed { r, week ->
                        // Closed, only the picked week is composed, so hidden rows can't be tapped or read out.
                        if (e == 0f && r != selRow) return@forEachIndexed
                        val distance = abs(r - selRow)
                        val fade = if (distance == 0) {
                            1f
                        } else {
                            (1f - (1f - e) * (0.6f + 0.35f * distance)).coerceIn(
                                0.1f,
                                1f,
                            )
                        }
                        WeekRow(
                            week,
                            month,
                            today,
                            selected,
                            marks,
                            banded = e > 0f && r == selRow,
                            modifier = Modifier.alpha(fade),
                            onPick = { d -> scope.launch { state.pick(d) } },
                        )
                    }
                }
            }
        }
        GrabHandle(state.pulling, open = state.monthOpen) { scope.launch { state.settle(!state.monthOpen) } }
        Hairline()
    }
}

@Composable
private fun WeekRow(
    week: List<LocalDate>,
    month: YearMonth,
    today: LocalDate,
    selected: LocalDate,
    marks: Map<LocalDate, DayMarks>,
    banded: Boolean,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val band = Goyo.colors.accent
    val dayDisc = dayDisc
    Row(
        modifier
            .fillMaxWidth()
            .requiredHeight(rowHeight)
            .drawBehind {
                if (!banded) return@drawBehind
                val disc = dayDisc.toPx()
                // Every day takes an equal share of the row, so this is the space between a cell's edge and its disc.
                val inset = (size.width / 7 - disc) / 2
                drawRoundRect(
                    band,
                    topLeft = Offset(inset, 0f),
                    size = Size(size.width - inset * 2, disc),
                    cornerRadius = CornerRadius(disc / 2),
                )
            },
    ) {
        week.forEach { d ->
            val inMonth = YearMonth.from(d) == month
            DayCell(
                d,
                today = today,
                inMonth = inMonth,
                isSelected = d == selected,
                marks = marks[d]?.takeIf { inMonth },
                onClick = { onPick(d) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * `.wr > span`: a 32 round number over a centred row of 4 px dots ([DayDots]), one per colour in the day's [marks].
 */
@Composable
private fun DayCell(
    day: LocalDate,
    today: LocalDate,
    inMonth: Boolean,
    isSelected: Boolean,
    marks: DayMarks?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Goyo.colors
    val isToday = day == today
    val fill = when {
        isSelected && isToday -> c.todayFill
        isSelected -> c.foreground
        else -> Color.Transparent
    }
    val ink = when {
        isSelected && isToday -> c.onToday

        isSelected -> c.background

        isToday -> c.today

        inMonth -> c.foreground

        // Out-of-month days: muted, but still readable (they were faded to about 2:1).
        else -> c.mutedForeground
    }
    val weight = when {
        isSelected -> FontWeight.SemiBold
        isToday -> FontWeight.Bold
        else -> FontWeight.Normal
    }
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier
            .requiredHeight(rowHeight)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = Formats.weekdayDate(day, today) + if (isToday) ", today" else ""
                selected = isSelected
                WeekDots.description(marks)?.let { stateDescription = it }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(dayDisc).clip(CircleShape).background(fill).indication(interaction, ripple(color = ink)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "${day.dayOfMonth}",
                style = Goyo.type.control.copy(fontSize = 15.sp, fontWeight = weight, fontFeatureSettings = "tnum"),
                color = ink,
            )
        }
        Spacer(Modifier.height(DISC_TO_DOTS))
        DayDots(marks?.colors.orEmpty())
    }
}

/**
 * A day's round number, also the height of the band behind the picked week, and the space under it. Two digits at
 * twice the usual text size fit in 44 dp, and seven of those across a narrow phone.
 */
private val dayDisc @Composable get() = minOf(32.dp * Goyo.textScale, 44.dp)
private val DISC_TO_DOTS = 3.dp

/**
 * The day's dots, centred under its number: [DOT] round, [DOT_GAP] apart. A row too long for the cell closes up
 * the gaps first, then shrinks the dots, so every dot still shows.
 */
@Composable
private fun DayDots(colors: List<AreaColor>) {
    val c = Goyo.colors
    BoxWithConstraints(Modifier.fillMaxWidth().height(DOT), contentAlignment = Alignment.Center) {
        val n = colors.size
        if (n == 0) return@BoxWithConstraints
        val room = maxWidth - DOT_SIDE * 2
        val dot = minOf(DOT, room / n)
        val gap = if (n > 1) ((room - dot * n) / (n - 1)).coerceIn(0.dp, DOT_GAP) else 0.dp
        Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
            colors.forEach { color -> Box(Modifier.size(dot).background(c.area(color), CircleShape)) }
        }
    }
}

/** A week-strip dot, the space between dots, and the least space left at either side of a day's row of dots. */
private val DOT = 4.dp
private val DOT_GAP = 2.dp
private val DOT_SIDE = 2.dp

/**
 * `.grab`: the handle under the strip; darker and wider while held (`.grab.on`). Tapping it also opens or closes
 * the month, for anyone who can't drag.
 */
@Composable
private fun GrabHandle(held: Boolean, open: Boolean, onClick: () -> Unit) {
    val c = Goyo.colors
    Box(
        Modifier
            .fillMaxWidth()
            .height(16.dp)
            .clickable(
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = if (open) "Push up for the week" else "Pull down for the month" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .width(if (held) 44.dp else 36.dp)
                .height(4.dp)
                .background(if (held) c.mutedForeground else c.border, RoundedCornerShape(2.dp)),
        )
    }
}
