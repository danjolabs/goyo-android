package com.danjolabs.goyo.feature.today.logic

import com.danjolabs.goyo.data.tasks.Task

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
 * time puts it ([DayGridLayout.rowDrops]), so it doesn't cover the task before it. Of the tasks due at the same time
 * only the first [leads]: it has the line and the time for all of them.
 */
data class PlacedTask(val task: Task, val half: Boolean, val drop: Float = 0f, val leads: Boolean = true)

/** Everything on a day's hour grid, placed ([DayGridLayout.of]). */
data class DayGrid(val blocks: List<PlacedBlock>, val tasks: List<PlacedTask>)

/** How tall a timed task's row is on the grid, at the usual text size; it is centred on its time's line. */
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
     * in the order they are drawn: by time, then the custom order). A row is [taskRow] dp tall and centred on its
     * time's line; one whose row would overlap the row before it moves down to just below it, which can push the
     * ones after it down in turn. The task keeps its time; only its row sits lower.
     */
    fun rowDrops(
        minutes: List<Int>,
        hourDp: Float = GridZoom.DEFAULT,
        taskRow: Float = TASK_ROW_DP.toFloat(),
    ): List<Float> {
        var prevBottom = Float.NEGATIVE_INFINITY
        return minutes.map { m ->
            val top = y(m, hourDp) - taskRow / 2f
            val shown = maxOf(top, prevBottom)
            prevBottom = shown + taskRow
            shown - top
        }
    }

    /**
     * Places [slots] and [tasks] ([tasks] null: no tasks, the carousel is open, and the blocks take the whole area).
     * Timed tasks are stacked ([rowDrops]) by time, then in the order given, whichever half they end up in.
     *
     * [DayTaskLayout.AlwaysSplit]: with tasks, every block is in the left half and every task in the right.
     *
     * [DayTaskLayout.SplitOnOverlap]: a task whose row as drawn (after [rowDrops], [taskRow] tall) overlaps a
     * block (from its start to its end, the nominal hour when it has none; [DayAppointment.startMinute],
     * [DayAppointment.endMinute]) goes in the right half, and that block in the left, with the blocks that overlap it
     * (its [TimedSlot.run]), so they keep sharing one set of lanes. Tasks due at the same time stay together: one that
     * overlaps a block takes the others to the right half with it. Every other block and task takes the full width
     * (blocks still split among the ones they overlap).
     */
    fun of(
        slots: List<TimedSlot>,
        tasks: List<Task>?,
        layout: DayTaskLayout = DAY_TASK_LAYOUT,
        hourDp: Float = GridZoom.DEFAULT,
        taskRow: Float = TASK_ROW_DP.toFloat(),
    ): DayGrid {
        if (tasks == null) return DayGrid(slots.map { PlacedBlock(it, half = false) }, emptyList())
        val minutes = tasks.map { t -> t.dueTime?.let { it.toSecondOfDay() / 60 } }
        // The sort is stable, so tasks at the same time keep their custom order.
        val byTime = minutes.indices.filter { minutes[it] != null }.sortedBy { minutes[it] }
        val dropOf = FloatArray(tasks.size)
        rowDrops(byTime.map { minutes[it]!! }, hourDp, taskRow).forEachIndexed { k, drop -> dropOf[byTime[k]] = drop }
        val leading = byTime.distinctBy { minutes[it] }.toSet()
        if (layout == DayTaskLayout.AlwaysSplit) {
            return DayGrid(
                slots.map { PlacedBlock(it, half = true) },
                tasks.mapIndexed { i, t -> PlacedTask(t, half = true, dropOf[i], leads = i in leading) },
            )
        }
        val splitRuns = mutableSetOf<Int>()
        val splitTimes = mutableSetOf<Int>()
        tasks.indices.forEach { i ->
            val hit = minutes[i]?.let { m ->
                val top = y(m, hourDp) - taskRow / 2f + dropOf[i]
                val bottom = top + taskRow
                slots.filter { top < y(it.item.endMinute, hourDp) && bottom > y(it.item.startMinute, hourDp) }
            }.orEmpty()
            hit.forEach { splitRuns += it.run }
            if (hit.isNotEmpty()) splitTimes += minutes[i]!!
        }
        val placedTasks = tasks.mapIndexed { i, t ->
            PlacedTask(t, half = minutes[i] in splitTimes, dropOf[i], leads = i in leading)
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
