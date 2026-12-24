package com.danjolabs.goyo.feature.inbox.logic

import com.danjolabs.goyo.data.inbox.InboxItem
import com.danjolabs.goyo.data.inbox.MoveTarget
import com.danjolabs.goyo.ui.Formats
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Wording for the inbox screens. */
internal object InboxFormats {
    private val hm = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    /**
     * The item page's `.cap`: "Captured today, 09:41", "Captured yesterday, 21:10", "Captured Mon, 14:02" earlier
     * this week, then "Captured Nov 28th, 18:30" (and the year when it differs). Same day buckets as the list time.
     */
    fun caption(at: LocalDateTime, now: LocalDateTime): String {
        val days = ChronoUnit.DAYS.between(at.toLocalDate(), now.toLocalDate())
        val day = when {
            days <= 0L -> "today"
            days == 1L -> "yesterday"
            days < now.dayOfWeek.value -> Formats.weekday(at.toLocalDate())
            else -> Formats.dateNear(at.toLocalDate(), now.toLocalDate())
        }
        return "Captured $day, ${at.format(hm)}"
    }

    /** The Undo toast after Move to names the store. */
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
