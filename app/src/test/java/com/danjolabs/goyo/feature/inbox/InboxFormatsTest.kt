package com.danjolabs.goyo.feature.inbox

import com.danjolabs.goyo.data.inbox.InboxItem
import com.danjolabs.goyo.data.inbox.MoveTarget
import com.danjolabs.goyo.feature.inbox.logic.InboxFormats
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.ui.Formats
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class InboxFormatsTest {
    /** The canvas today, Thu 3 Dec 2026. */
    private val now = LocalDateTime.of(2026, 12, 3, 10, 0)

    @Test fun captionReadsLikeTheCanvas() {
        assertEquals("Captured today, 09:41", InboxFormats.caption(now.withHour(9).withMinute(41), now))
        assertEquals("Captured yesterday, 21:10", InboxFormats.caption(LocalDateTime.of(2026, 12, 2, 21, 10), now))
        assertEquals("Captured Mon, 14:02", InboxFormats.caption(LocalDateTime.of(2026, 11, 30, 14, 2), now))
        assertEquals("Captured Nov 28th, 18:30", InboxFormats.caption(LocalDateTime.of(2026, 11, 28, 18, 30), now))
        assertEquals("Captured Nov 28th, 2025, 08:05", InboxFormats.caption(LocalDateTime.of(2025, 11, 28, 8, 5), now))
    }

    @Test fun listTimeUsesWeekdaysOnlyThisWeek() {
        assertEquals("Mon", Formats.listTime(LocalDateTime.of(2026, 11, 30, 14, 2), now))
        assertEquals("Nov 28th", Formats.listTime(LocalDateTime.of(2026, 11, 28, 18, 30), now))
        // On a Monday, Sunday is still "Yesterday" and Saturday is a date.
        val monday = LocalDateTime.of(2026, 12, 7, 9, 0)
        assertEquals("Yesterday", Formats.listTime(LocalDateTime.of(2026, 12, 6, 9, 0), monday))
        assertEquals("Dec 5th", Formats.listTime(LocalDateTime.of(2026, 12, 5, 9, 0), monday))
    }

    @Test fun shareTextAndFirstLine() {
        val item = InboxItem(
            sampleId(1),
            "Groceries",
            "\nEggs, tofu\nrice",
            now.atZone(java.time.ZoneId.of("Asia/Seoul")),
        )
        assertEquals("Groceries\n\n\nEggs, tofu\nrice", InboxFormats.shareText(item))
        assertEquals("Groceries", InboxFormats.shareText(item.copy(body = " ")))
        assertEquals("Eggs, tofu", InboxFormats.firstLine(item.body))
    }

    @Test fun toastsNameTheStore() {
        assertEquals("Moved to Tasks", InboxFormats.moved(MoveTarget.Task))
        assertEquals("Moved to Appointments", InboxFormats.moved(MoveTarget.Appointment))
        assertEquals("Moved to Memos", InboxFormats.moved(MoveTarget.Memo))
        assertEquals(
            "Deleted “Groceries”",
            InboxFormats.deleted(
                InboxItem(sampleId(4), "Groceries", "", now.atZone(java.time.ZoneId.of("Asia/Seoul"))),
            ),
        )
    }
}
