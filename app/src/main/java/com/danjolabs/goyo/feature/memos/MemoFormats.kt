package com.danjolabs.goyo.feature.memos

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Wording for the memo list's "last used" column (canvas MEMOS `used`). */
object MemoFormats {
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
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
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
