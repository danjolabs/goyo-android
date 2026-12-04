package com.danjolabs.goyo.feature.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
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
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.theme.Goyo
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch

private val ROW_HEIGHT = 44.dp
private val dayName = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

/**
 * `.hweek`: the week strip, Sunday first, with a grab handle under it (canvas `01-mobile-home-*`,
 * `01-mobile-week-month-*`). Pull it down to open the month, push it up (or pick a day) to close it; the rows
 * between come in faded while pulling. Swipe it sideways for the next or previous week (a month when open).
 *
 * Today's number is red; the picked day is filled (red when it is today). A dot marks days in [dotted].
 * Days outside the picked day's month are greyed (`.out`); while the month shows, the picked day's week is banded
 * (`.wr.cur`).
 */
@Composable
fun WeekStrip(
    state: TodayState,
    today: LocalDate,
    dotted: Set<LocalDate>,
    modifier: Modifier = Modifier,
) {
    val c = Goyo.colors
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val rowPx = with(density) { ROW_HEIGHT.toPx() }
    val selected = state.selected
    val month = YearMonth.from(selected)
    val grid = TodayCalendar.monthGrid(month)
    val selRow = TodayCalendar.rowOf(selected)
    val e = state.expansion.value

    val pull = rememberDraggableState { delta ->
        val next = (state.expansion.value + delta / (rowPx * (TodayCalendar.MONTH_ROWS - 1))).coerceIn(0f, 1f)
        scope.launch { state.expansion.snapTo(next) }
    }
    var sideways by remember { mutableFloatStateOf(0f) }
    val swipe = rememberDraggableState { sideways += it }

    Column(
        modifier
            .fillMaxWidth()
            .draggable(
                pull, Orientation.Vertical,
                onDragStarted = { state.pulling = true },
                onDragStopped = { v ->
                    state.pulling = false
                    val open = when {
                        v > 600f -> true
                        v < -600f -> false
                        else -> state.expansion.value >= 0.5f
                    }
                    state.settle(open)
                },
            )
            .draggable(
                swipe, Orientation.Horizontal,
                onDragStarted = { sideways = 0f },
                onDragStopped = {
                    if (abs(sideways) > rowPx) state.selected = TodayCalendar.step(state.selected, sideways < 0, state.monthOpen)
                    sideways = 0f
                },
            ),
    ) {
        Column(Modifier.padding(horizontal = 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp)) {
                TodayCalendar.weekdayInitials.forEach {
                    Text(
                        it, Modifier.weight(1f), style = Goyo.type.caption, color = c.mutedForeground,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            // The rows: the picked day's week alone, or the whole month, revealed downwards from that week.
            val rows = 1f + e * (TodayCalendar.MONTH_ROWS - 1)
            Box(Modifier.fillMaxWidth().height(ROW_HEIGHT * rows).clipToBounds()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(Alignment.Top, unbounded = true)
                        .offset(y = if (e > 0f) -ROW_HEIGHT * (selRow * (1f - e)) else 0.dp),
                ) {
                    grid.forEachIndexed { r, week ->
                        // Closed, only the picked week is composed, so hidden rows can't be tapped or read out.
                        if (e == 0f && r != selRow) return@forEachIndexed
                        val distance = abs(r - selRow)
                        val fade = if (distance == 0) 1f else (1f - (1f - e) * (0.6f + 0.35f * distance)).coerceIn(0.1f, 1f)
                        WeekRow(
                            week, month, today, selected, dotted,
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
    dotted: Set<LocalDate>,
    banded: Boolean,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .requiredHeight(ROW_HEIGHT)
            .background(if (banded) Goyo.colors.accent else Color.Transparent, RoundedCornerShape(10.dp)),
    ) {
        week.forEach { d ->
            DayCell(
                d, inMonth = YearMonth.from(d) == month, isToday = d == today, isSelected = d == selected,
                dot = d in dotted && YearMonth.from(d) == month, onClick = { onPick(d) }, modifier = Modifier.weight(1f),
            )
        }
    }
}

/** `.wr > span`: a 32 round number over a 4 px dot. */
@Composable
private fun DayCell(
    day: LocalDate,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    dot: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Goyo.colors
    val fill = when {
        isSelected && isToday -> c.today
        isSelected -> c.foreground
        else -> Color.Transparent
    }
    val ink = when {
        isSelected && isToday -> Color.White
        isSelected -> c.background
        isToday -> c.today
        inMonth -> c.foreground
        else -> c.mutedForeground.copy(alpha = 0.55f)
    }
    val weight = when {
        isSelected -> FontWeight.SemiBold
        isToday -> FontWeight.Bold
        else -> FontWeight.Normal
    }
    Column(
        modifier
            .requiredHeight(ROW_HEIGHT)
            .clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = day.format(dayName) + if (isToday) ", today" else ""
                selected = isSelected
                if (dot) stateDescription = "Has deadlines"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(32.dp).background(fill, CircleShape), contentAlignment = Alignment.Center) {
            Text(
                "${day.dayOfMonth}",
                style = Goyo.type.control.copy(fontSize = 15.sp, fontWeight = weight, fontFeatureSettings = "tnum"),
                color = ink,
            )
        }
        Spacer(Modifier.height(3.dp))
        Box(
            Modifier.size(4.dp).alpha(if (dot) 0.7f else 0f).background(c.mutedForeground, CircleShape),
        )
    }
}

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
                interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button,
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
