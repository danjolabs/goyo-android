package com.danjolabs.goyo.feature.memos

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Wording for the memo list's "last used" column (canvas MEMOS `used`), and a memo's shared text. */
object MemoFormats {
    /** What Share sends: the title, then the fields and description as Copy all wrote them. */
    fun shareText(memo: com.danjolabs.goyo.data.model.Memo): String {
        val body = memo.copyAllText()
        return if (body.isBlank()) memo.title else "${memo.title}\n\n$body"
    }

    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    /**
     * "today", "yesterday", "2 days", then the weekday while still in this week ("Mon"), "last week" for 7–13 days
     * ago, otherwise the date ("28 Nov", "28 Nov 2025").
     */
    fun lastUsed(at: LocalDateTime, now: LocalDateTime): String {
        val day = at.toLocalDate()
        val today = now.toLocalDate()
        val days = ChronoUnit.DAYS.between(day, today)
        val weekStart = com.danjolabs.goyo.ui.Formats.weekStart(today)
        return when {
            days <= 0L -> "today"
            days == 1L -> "yesterday"
            days == 2L -> "2 days"
            !day.isBefore(weekStart) -> day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
            days in 7L..13L -> "last week"
            day.year == today.year -> day.format(dayMonth)
            else -> day.format(dayMonthYear)
        }
    }
}
