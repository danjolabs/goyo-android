package com.danjolabs.goyo.feature.overview

import com.danjolabs.goyo.data.model.Id
import com.danjolabs.goyo.data.model.Appointment
import com.danjolabs.goyo.data.model.AppointmentGroup
import com.danjolabs.goyo.data.model.Task
import com.danjolabs.goyo.data.model.TaskState
import com.danjolabs.goyo.feature.appointments.AppointmentFormats
import com.danjolabs.goyo.ui.theme.PersonaColor
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Calendar layout for Today's week strip and month (canvas `hweek`): Sunday first, like the sidebar calendar.
 * Plain Kotlin, so it is unit tested.
 */
object OverviewCalendar {
    /** Weekday initials over the strip: S M T W T F S. */
    val weekdayInitials: List<String> = listOf("S", "M", "T", "W", "T", "F", "S")

    /** How many week rows the open month shows. Always six, as on the canvas, so its height never jumps. */
    const val MONTH_ROWS = 6

    /** The Sunday that starts [day]'s week. */
    fun weekStart(day: LocalDate): LocalDate = com.danjolabs.goyo.ui.Formats.weekStart(day)

    /** The seven days of [day]'s week, Sunday first. */
    fun week(day: LocalDate): List<LocalDate> = weekStart(day).let { s -> List(7) { s.plusDays(it.toLong()) } }

    /**
     * The month grid for [month]: [MONTH_ROWS] weeks from the Sunday on or before the 1st. Days of the months on
     * either side fill the first and last rows (drawn greyed, `.out`).
     */
    fun monthGrid(month: YearMonth): List<List<LocalDate>> {
        val start = weekStart(month.atDay(1))
        return List(MONTH_ROWS) { r -> List(7) { c -> start.plusDays((r * 7 + c).toLong()) } }
    }

    /** Which row of [day]'s month grid holds [day]. */
    fun rowOf(day: LocalDate): Int =
        (ChronoUnit.DAYS.between(weekStart(YearMonth.from(day).atDay(1)), day) / 7).toInt()

    /**
     * The day a sideways swipe on the strip lands on: a week ([month] false) or a month away, on the same weekday
     * or, for a month, the same day number (cut to the month's last day).
     */
    fun step(day: LocalDate, forward: Boolean, month: Boolean): LocalDate {
        val n = if (forward) 1L else -1L
        return if (month) day.plusMonths(n) else day.plusWeeks(n)
    }
}

/** Date wording on Today. English only for now, as on the canvas. */
object OverviewFormats {
    private val time = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    /** "1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd", "23rd". */
    fun ordinal(n: Int): String {
        val suffix = when {
            n % 100 in 11..13 -> "th"
            n % 10 == 1 -> "st"
            n % 10 == 2 -> "nd"
            n % 10 == 3 -> "rd"
            else -> "th"
        }
        return "$n$suffix"
    }

    /** The top bar's title: "December 3rd"; the year is added outside the current one ("January 4th 2027"). */
    fun title(day: LocalDate, today: LocalDate): String {
        val month = day.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        val base = "$month ${ordinal(day.dayOfMonth)}"
        return if (day.year == today.year) base else "$base ${day.year}"
    }

    /** "17:00". */
    fun time(t: LocalTime): String = t.format(time)

    /** "11:00–12:00", "22:00–01:30 +1d" with an end on a later day, or "11:00" with no [end]. */
    fun timeRange(start: LocalDateTime, end: LocalDateTime?): String = AppointmentFormats.timeRange(start, end)

    /** An hour label on the grid: "09", "17". */
    fun hour(h: Int): String = h.toString().padStart(2, '0')
}

/**
 * The Tasks page of the carousel for one day (canvas `HTASKS`): **Overdue** (only when the day is today) and
 * **Due** (that day's deadline). No counts and no dates in the sections; the week strip already names the day.
 */
data class OverviewTaskPage(val overdue: List<Task>, val due: List<Task>) {
    /** "Tasks 3" on the carousel title: open tasks shown. Done ones are listed but not counted. */
    val openCount: Int get() = overdue.size + due.count { it.completedAt == null }
}

/** Which tasks Today shows where. Plain Kotlin, so it is unit tested. */
object OverviewTasks {
    private fun Task.isDone() = completedAt != null

    /** Tasks due on [day], archived ones left out; done ones stay (struck through). */
    private fun dueOn(tasks: List<Task>, day: LocalDate): List<Task> =
        tasks.filter { it.deadline == day && !it.archived }

    /**
     * Rows in a day's Due list: open before done; among open ones, timed tasks by time first, then the rest in the
     * custom order. Done ones keep the custom order.
     */
    private val dueOrder: Comparator<Task> = compareBy<Task> { it.isDone() }
        .thenBy { if (it.isDone()) null else it.dueTime == null }
        .thenBy { if (it.isDone()) null else it.dueTime }
        .thenBy { it.position }

    /** The carousel's Tasks page for [day]. Overdue is today's only: most late first, then the custom order. */
    fun page(tasks: List<Task>, day: LocalDate, today: LocalDate): OverviewTaskPage {
        val overdue = if (day != today) emptyList() else tasks
            .filter { it.state(today) == TaskState.Backlog }
            .sortedWith(compareBy<Task> { it.deadline }.thenBy { it.position })
        return OverviewTaskPage(overdue, dueOn(tasks, day).sortedWith(dueOrder))
    }

    /** Tasks due at a time on [day], for the hour grid, by time. */
    fun timed(tasks: List<Task>, day: LocalDate): List<Task> =
        dueOn(tasks, day).filter { it.dueTime != null }.sortedWith(compareBy<Task> { it.dueTime }.thenBy { it.position })

    /** Tasks due on [day] with no time, for the Due strip at the foot of the day column. */
    fun untimed(tasks: List<Task>, day: LocalDate): List<Task> =
        dueOn(tasks, day).filter { it.dueTime == null }.sortedWith(dueOrder)
}

/**
 * An appointment as the day column draws it on one day: with its [group] (whose title it shows) and its category's
 * persona [color]; [passed] ones are muted (IA: "passed ones dimmed"). A timed one's block runs from [startMinute]
 * to [endMinute] (minutes from that day's midnight): an appointment running over several days starts at 0 on the
 * days after its first and ends at 24:00 on the days before its last.
 */
data class DayAppointment(
    val appointment: Appointment,
    val group: AppointmentGroup,
    val color: PersonaColor,
    val passed: Boolean,
    val startMinute: Int = 0,
    val endMinute: Int = MINUTES_PER_DAY,
) {
    /** The group's full title ("피부과 - DDD 피부과"); the day column cuts it with "…" where it doesn't fit. */
    val title: String get() = group.title
}

private const val MINUTES_PER_DAY = 24 * 60

/**
 * A day's appointments: date-only ones for the All-day strip (with, after them, timed ones that cover the whole day,
 * the middle days of a multi-day appointment), timed ones for the hour grid.
 */
data class DayAppointments(val allDay: List<DayAppointment>, val timed: List<DayAppointment>)

/**
 * A timed appointment's place on the hour grid: [lane] of [lanes] side by side, shared by every block it overlaps
 * (directly or through others), so overlapping blocks split the width instead of covering each other. Blocks that
 * overlap that way make one [run] (numbered from 0 down the day).
 */
data class TimedSlot(val item: DayAppointment, val lane: Int, val lanes: Int, val run: Int = 0)

/**
 * Which appointments Today shows where (spec §5.4 "Elsewhere": on Today's day view and as dots, in their category's
 * colour). Plain Kotlin, so it is unit tested.
 */
object OverviewAppointments {
    /**
     * How long a timed appointment's block is on the grid when it has no end time (the end is optional; the spec
     * gives appointments no duration): a nominal hour.
     */
    const val NOMINAL_MINUTES = 60

    /**
     * The appointments on [day] ([Appointment.isOn]), each with its group and colour (one whose group is gone is left
     * out), split into the All-day strip's and the grid's. A timed one that runs over several days is on the grid on
     * its first day from its start to 24:00 and on its last day from 00:00 to its end; on the days in between it
     * covers the whole day, so it goes in the All-day strip (after the date-only ones) instead of filling the grid.
     * The grid's are by their start on [day], then as stored; each is passed per its end ([Appointment.hasPassed]).
     */
    fun on(
        items: List<Appointment>,
        group: (Id) -> AppointmentGroup?,
        color: (AppointmentGroup) -> PersonaColor,
        day: LocalDate,
        now: LocalDateTime,
    ): DayAppointments {
        val all = items.filter { it.isOn(day) }.mapNotNull { a ->
            group(a.groupId)?.let { g -> dayAppointment(a, g, color(g), day, now) }
        }
        // A day in the middle: begun on an earlier day and running past this one.
        val (grid, strip) = all.partition {
            it.appointment.time != null && !(it.appointment.date < day && it.endMinute == MINUTES_PER_DAY)
        }
        return DayAppointments(
            strip.sortedBy { it.appointment.time != null },
            grid.sortedBy { it.startMinute },
        )
    }

    private fun dayAppointment(a: Appointment, g: AppointmentGroup, color: PersonaColor, day: LocalDate, now: LocalDateTime) =
        span(a, day).let { (from, to) -> DayAppointment(a, g, color, a.hasPassed(now), from, to) }

    /**
     * Minutes from [day]'s midnight where [a]'s block starts and ends on that day: 0 when it began on an earlier
     * day; its end, or 24:00 when that is on a later day; with no end, [NOMINAL_MINUTES] after the start, cut at
     * midnight. A date-only one spans the whole day.
     */
    fun span(a: Appointment, day: LocalDate): Pair<Int, Int> {
        val start = a.start ?: return 0 to MINUTES_PER_DAY
        val from = if (start.toLocalDate() < day) 0 else start.toLocalTime().toSecondOfDay() / 60
        val end = a.validEnd
        val to = when {
            end == null -> minOf(from + NOMINAL_MINUTES, MINUTES_PER_DAY)
            end.toLocalDate() > day -> MINUTES_PER_DAY
            else -> end.toLocalTime().toSecondOfDay() / 60
        }
        return from to to
    }

    /**
     * Lays the timed appointments out in lanes: each takes the first lane free at its start; a run of blocks that
     * overlap one another shares that run's lane count. Blocks run from start to end ([endMinute]).
     */
    fun lanes(timed: List<DayAppointment>): List<TimedSlot> {
        val result = mutableListOf<TimedSlot>()
        val run = mutableListOf<Pair<DayAppointment, Int>>()
        val laneEnds = mutableListOf<Int>()
        var runEnd = -1
        var runIndex = 0
        fun closeRun() {
            if (run.isEmpty()) return
            run.forEach { (item, lane) -> result.add(TimedSlot(item, lane, laneEnds.size, runIndex)) }
            runIndex++
            run.clear()
            laneEnds.clear()
        }
        for (item in timed.sortedBy { it.startMinute }) {
            val start = startMinute(item)
            val end = endMinute(item)
            if (start >= runEnd) closeRun()
            val lane = laneEnds.indexOfFirst { it <= start }.takeIf { it >= 0 } ?: laneEnds.size.also { laneEnds.add(0) }
            laneEnds[lane] = end
            run.add(item to lane)
            runEnd = maxOf(runEnd, end)
        }
        closeRun()
        return result
    }

    /** Minutes from midnight where [item]'s block starts on its day ([span]). */
    fun startMinute(item: DayAppointment): Int = item.startMinute

    /** Minutes from midnight where [item]'s block ends on its day ([span]). */
    fun endMinute(item: DayAppointment): Int = item.endMinute

    /** Where [a] comes among [day]'s appointments: date-only ones first, then by their start on that day. */
    internal fun orderOn(a: Appointment, day: LocalDate): Int = if (a.time == null) -1 else span(a, day).first
}

/**
 * How the day column (with the carousel closed) shares the grid's item area between appointment blocks and timed
 * tasks. [AlwaysSplit] ("a"): blocks always in the left half, tasks always in the right. [SplitOnOverlap] ("c"):
 * everything takes the full width unless a task's row overlaps a block, and then only those split.
 */
enum class DayTaskLayout { AlwaysSplit, SplitOnOverlap }

/** The layout the day column uses. Set it to [DayTaskLayout.AlwaysSplit] to go back to "a". */
val DAY_TASK_LAYOUT: DayTaskLayout = DayTaskLayout.SplitOnOverlap

/** An appointment block on the grid: its [slot], in the item area's left [half] or across all of it. */
data class PlacedBlock(val slot: TimedSlot, val half: Boolean)

/**
 * A timed task on the grid: in the item area's right [half] or across all of it, its row [drop] dp below where its
 * time puts it ([DayGridLayout.rowDrops]), so it doesn't cover the task before it.
 */
data class PlacedTask(val task: Task, val half: Boolean, val drop: Float = 0f)

/** Everything on a day's hour grid, placed ([DayGridLayout.of]). */
data class DayGrid(val blocks: List<PlacedBlock>, val tasks: List<PlacedTask>)

/** How tall a timed task's row is on the grid; it is centred on its time's line. */
const val TASK_ROW_DP = 24

/** How far the day column's grid zooms: the hour height, in dp, and what follows from it. */
object GridZoom {
    const val DEFAULT = HOUR_DP.toFloat()
    const val MIN = DEFAULT / 2
    const val MAX = DEFAULT * 2

    /** Below this hour height the labels, 16 dp tall, would crowd each other, so only every second hour has one. */
    const val SPARSE_LABELS_BELOW = 36f

    fun clamp(hourDp: Float): Float = hourDp.coerceIn(MIN, MAX)

    /** Every how many hours a label is drawn. */
    fun labelStep(hourDp: Float): Int = if (hourDp < SPARSE_LABELS_BELOW) 2 else 1

    /**
     * The scroll that keeps the time at [anchor] (below the viewport's top) in place when an hour goes from [oldHour]
     * to [newHour] tall, from [scroll]; the grid's lines start [top] below its top edge. All in px.
     */
    fun anchoredScroll(scroll: Float, anchor: Float, top: Float, oldHour: Float, newHour: Float): Float {
        val hours = (scroll + anchor - top) / oldHour
        return (hours * newHour + top - anchor).coerceAtLeast(0f)
    }
}

/** Where blocks and timed tasks go on the day column's grid. Plain Kotlin, so it is unit tested. */
object DayGridLayout {
    /** Where [minute] is on the grid, in dp below 00:00's line, with an hour [hourDp] tall. */
    fun y(minute: Int, hourDp: Float = GridZoom.DEFAULT): Float = minute * hourDp / 60f

    /**
     * How far each timed task's row is moved down, in dp, given the tasks' times ([minutes], minutes from midnight,
     * in the order they are drawn: by time, then the custom order). A row is [TASK_ROW_DP] tall and centred on its
     * time's line; one whose row would overlap the row before it moves down to just below it, which can push the
     * ones after it down in turn. The task keeps its time; only its row sits lower.
     */
    fun rowDrops(minutes: List<Int>, hourDp: Float = GridZoom.DEFAULT): List<Float> {
        var prevBottom = Float.NEGATIVE_INFINITY
        return minutes.map { m ->
            val top = y(m, hourDp) - TASK_ROW_DP / 2f
            val shown = maxOf(top, prevBottom)
            prevBottom = shown + TASK_ROW_DP
            shown - top
        }
    }

    /**
     * Places [slots] and [tasks] ([tasks] null: no tasks, the carousel is open, and the blocks take the whole area).
     * Timed tasks are stacked ([rowDrops]) by time, then in the order given, whichever half they end up in.
     *
     * [DayTaskLayout.AlwaysSplit]: with tasks, every block is in the left half and every task in the right.
     *
     * [DayTaskLayout.SplitOnOverlap]: a task whose row as drawn (after [rowDrops], [TASK_ROW_DP] tall) overlaps a
     * block (from its start to its end, the nominal hour when it has none; [DayAppointment.startMinute],
     * [DayAppointment.endMinute]) goes in the right half, and that block in the left, with the blocks that overlap it
     * (its [TimedSlot.run]), so they keep sharing one set of lanes. Every other block and task takes the full width
     * (blocks still split among the ones they overlap).
     */
    fun of(
        slots: List<TimedSlot>,
        tasks: List<Task>?,
        layout: DayTaskLayout = DAY_TASK_LAYOUT,
        hourDp: Float = GridZoom.DEFAULT,
    ): DayGrid {
        if (tasks == null) return DayGrid(slots.map { PlacedBlock(it, half = false) }, emptyList())
        val minutes = tasks.map { t -> t.dueTime?.let { it.toSecondOfDay() / 60 } }
        val byTime = minutes.indices.filter { minutes[it] != null }.sortedBy { minutes[it] } // stable: custom order kept
        val dropOf = FloatArray(tasks.size)
        rowDrops(byTime.map { minutes[it]!! }, hourDp).forEachIndexed { k, drop -> dropOf[byTime[k]] = drop }
        if (layout == DayTaskLayout.AlwaysSplit) {
            return DayGrid(
                slots.map { PlacedBlock(it, half = true) },
                tasks.mapIndexed { i, t -> PlacedTask(t, half = true, dropOf[i]) },
            )
        }
        val splitRuns = mutableSetOf<Int>()
        val placedTasks = tasks.mapIndexed { i, t ->
            val hit = minutes[i]?.let { m ->
                val top = y(m, hourDp) - TASK_ROW_DP / 2f + dropOf[i]
                val bottom = top + TASK_ROW_DP
                slots.filter { top < y(it.item.endMinute, hourDp) && bottom > y(it.item.startMinute, hourDp) }
            }.orEmpty()
            hit.forEach { splitRuns += it.run }
            PlacedTask(t, half = hit.isNotEmpty(), dropOf[i])
        }
        return DayGrid(slots.map { PlacedBlock(it, half = it.run in splitRuns) }, placedTasks)
    }
}

/** A line of text in a timed appointment's block ([BlockText.lines]). */
enum class BlockLine {
    /** The group's title in bold (cut with "…") with the time after it, which always shows. */
    TitleAndTime,

    /** The appointment's note, cut with "…". */
    Note,

    /** The time alone: "14:00–15:30". */
    Time,

    /** The group's title alone in bold, cut with "…". */
    Title,
}

/** What a timed appointment's block says. Plain Kotlin, so it is unit tested. */
object BlockText {
    /**
     * The least room, in dp, the title needs beside the time on one line; with less, the block is narrow. About four
     * Hangul or seven Latin letters at caption size.
     */
    const val MIN_TITLE_DP = 48f

    /**
     * The least width, in dp, a block's text needs to show anything; with less, the block is a bare tint and accent
     * bar. Four overlapping blocks in the left half (about 26 dp of text) are unreadable; three with the carousel
     * open (about 34 dp) still read.
     */
    const val MIN_TEXT_DP = 30f

    /**
     * The block's lines, top to bottom, given the width its text has ([textWidth]), the widths its title and time
     * would take on one line ([titleWidth], [timeWidth]) with [gap] between them, and how many lines its height has
     * room for ([linesThatFit]). All in dp.
     *
     * The block is **narrow** when the room the time leaves for the title on its line is less than the whole title
     * and less than [MIN_TITLE_DP]. A wide block shows the title and time, then the note ([hasNote]); a narrow one
     * the time, then the title, and no note. A block too short for two lines shows its first line only, and one whose
     * text is narrower than [MIN_TEXT_DP] shows nothing.
     */
    fun lines(
        textWidth: Float,
        titleWidth: Float,
        timeWidth: Float,
        gap: Float,
        linesThatFit: Int,
        hasNote: Boolean,
    ): List<BlockLine> {
        if (textWidth < MIN_TEXT_DP) return emptyList()
        val room = textWidth - timeWidth - gap
        val narrow = room < minOf(titleWidth, MIN_TITLE_DP)
        val two = linesThatFit >= 2
        return when {
            narrow -> listOfNotNull(BlockLine.Time, BlockLine.Title.takeIf { two })
            else -> listOfNotNull(BlockLine.TitleAndTime, BlockLine.Note.takeIf { two && hasNote })
        }
    }
}

/**
 * What marks a day in the week strip: the distinct persona [colors] of its appointments and its tasks due, in that
 * order (one dot each), and how many [appointments] and [tasks] there are, for a screen reader.
 */
data class DayMarks(val colors: List<PersonaColor>, val appointments: Int, val tasks: Int)

/** The dots under a day in the week strip. Plain Kotlin, so it is unit tested. */
object WeekDots {
    /**
     * The marks of every day with something on it. Every appointment and every task belongs to a persona, so each
     * dot is a persona colour: first those of the day's appointments ([Appointment.days]: each day it covers;
     * date-only ones first, then by start), then those of its tasks due (timed ones by time, then the rest in the
     * custom order), each colour once. Tasks count when they are open: archived and completed ones are left out (a
     * done task needs no attention). Appointments whose group is gone are left out. No cap: there are at most as many
     * dots as persona colours.
     */
    fun marks(
        appointments: List<Appointment>,
        group: (Id) -> AppointmentGroup?,
        appointmentColor: (AppointmentGroup) -> PersonaColor,
        tasks: List<Task>,
        taskColor: (Task) -> PersonaColor,
    ): Map<LocalDate, DayMarks> {
        val appts = appointments
            .mapNotNull { a -> group(a.groupId)?.let { a to it } }
            .flatMap { (a, g) -> a.days().map { d -> Triple(d, a, g) } }
            .groupBy({ it.first }, { (d, a, g) -> Triple(OverviewAppointments.orderOn(a, d), a, g) })
        val due = tasks
            .filter { it.deadline != null && !it.archived && it.completedAt == null }
            .groupBy { it.deadline!! }
        return (appts.keys + due.keys).associateWith { day ->
            val dayAppts = appts[day].orEmpty().sortedBy { it.first }
            val dayTasks = due[day].orEmpty().sortedWith(compareBy<Task>({ it.dueTime == null }, { it.dueTime }, { it.position }))
            DayMarks(
                (dayAppts.map { appointmentColor(it.third) } + dayTasks.map(taskColor)).distinct(),
                dayAppts.size,
                dayTasks.size,
            )
        }
    }

    /** What the dots say, for a screen reader: "Has 2 appointments and 1 task due"; null with no dots. */
    fun description(marks: DayMarks?): String? {
        val parts = listOfNotNull(
            marks?.appointments?.takeIf { it > 0 }?.let { if (it == 1) "1 appointment" else "$it appointments" },
            marks?.tasks?.takeIf { it > 0 }?.let { if (it == 1) "1 task due" else "$it tasks due" },
        )
        return if (parts.isEmpty()) null else "Has " + parts.joinToString(" and ")
    }
}
