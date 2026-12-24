package com.danjolabs.goyo.feature.inbox

import com.danjolabs.goyo.data.model.InboxItem
import com.danjolabs.goyo.data.model.MoveTarget
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Wording for the inbox screens. */
internal object InboxFormats {
    private val hm = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    /**
     * The item page's `.cap`: "Captured today, 09:41", "Captured yesterday, 21:10", "Captured Mon, 14:02" earlier
     * this week, then "Captured 28 Nov, 18:30" (and the year when it differs). Same day buckets as the list time.
     */
    fun caption(at: LocalDateTime, now: LocalDateTime): String {
        val days = ChronoUnit.DAYS.between(at.toLocalDate(), now.toLocalDate())
        val day = when {
            days <= 0L -> "today"
            days == 1L -> "yesterday"
            days < now.dayOfWeek.value -> at.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
            at.year == now.year -> at.format(dayMonth)
            else -> at.format(dayMonthYear)
        }
        return "Captured $day, ${at.format(hm)}"
    }

    /** The Undo toast after Move to names the store (spec §4.2). */
    fun moved(target: MoveTarget): String = when (target) {
        MoveTarget.Task -> "Moved to Tasks"
        MoveTarget.Appointment -> "Moved to Appointments"
        MoveTarget.Memo -> "Moved to Memos"
    }

    fun deleted(item: InboxItem): String = "Deleted “${item.title}”"

    /** What Share sends: the title, then the body after a blank line. */
    fun shareText(item: InboxItem): String =
        if (item.body.isBlank()) item.title else "${item.title}\n\n${item.body}"

    /** A list row's second line: the first non-blank line of the body. */
    fun firstLine(body: String): String = body.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty().trim()
}
