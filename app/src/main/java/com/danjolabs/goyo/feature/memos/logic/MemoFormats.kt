package com.danjolabs.goyo.feature.memos.logic

import com.danjolabs.goyo.ui.Formats
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** Wording for the memo list's "last used" column, and a memo's shared text. */
object MemoFormats {
    /** What Share sends: the title, then the fields and description as Copy all wrote them. */
    fun shareText(memo: com.danjolabs.goyo.data.memos.Memo): String {
        val body = memo.copyAllText()
        return if (body.isBlank()) memo.title else "${memo.title}\n\n$body"
    }

    /**
     * "Today", "Yesterday", "2 days", then the weekday while still in this week ("Mon"), "Last week" for 7–13 days
     * ago, otherwise the date ("Nov 28th", "Nov 28th, 2025").
     */
    fun lastUsed(at: LocalDateTime, now: LocalDateTime): String {
        val day = at.toLocalDate()
        val today = now.toLocalDate()
        val days = ChronoUnit.DAYS.between(day, today)
        val weekStart = Formats.weekStart(today)
        return when {
            days <= 0L -> "Today"
            days == 1L -> "Yesterday"
            days == 2L -> "2 days"
            !day.isBefore(weekStart) -> Formats.weekday(day)
            days in 7L..13L -> "Last week"
            else -> Formats.dateNear(day, today)
        }
    }
}
