package com.danjolabs.goyo.widget

import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.appointments.Appointment
import com.danjolabs.goyo.data.appointments.AppointmentGroup
import com.danjolabs.goyo.data.inbox.InboxItem
import com.danjolabs.goyo.data.memos.Memo
import com.danjolabs.goyo.feature.tasks.logic.SortMode
import com.danjolabs.goyo.feature.tasks.logic.TaskGroup
import com.danjolabs.goyo.feature.tasks.logic.TaskLists
import com.danjolabs.goyo.feature.tasks.logic.TaskTab
import java.time.LocalDateTime

/** An upcoming appointment with the group whose title it shows. */
data class UpcomingVisit(val visit: Appointment, val group: AppointmentGroup)

/** What each widget lists. Plain Kotlin over the store, so it is unit tested. */
object WidgetLists {
    /** A widget's list is a remote collection; past this many rows the app is the better place to look. */
    const val MAX_ROWS = 50

    /** Newest first: the widget shows what was just captured at the top. */
    fun inbox(store: GoyoStore): List<InboxItem> = store.inbox.items.asReversed().take(MAX_ROWS)

    /** Not-done tasks with a deadline, in every area: Overdue, then each deadline day. */
    fun tasks(store: GoyoStore): List<TaskGroup> {
        fun groups(tab: TaskTab) =
            TaskLists.groups(store.tasks.items, tab, SortMode.Custom, areaId = null, today = store.today())
        val overdue = groups(TaskTab.Backlog).map {
            TaskGroup("overdue", "Overdue · ${it.tasks.size}", it.tasks, late = true)
        }
        return overdue + groups(TaskTab.Due).filterNot { it.done }
    }

    /** Appointments that haven't passed, soonest first. */
    fun appointments(store: GoyoStore): List<UpcomingVisit> {
        val now = store.now()
        return store.appointments.items
            .filter { !it.hasPassed(now) }
            .mapNotNull { a -> store.appointments.group(a.groupId)?.let { UpcomingVisit(a, it) } }
            .sortedBy { it.visit.at }
            .take(MAX_ROWS)
    }

    fun memos(store: GoyoStore): List<Memo> = (store.memos.pinned + store.memos.others).take(MAX_ROWS)

    /**
     * The next moment after [now] at which a widget's rows change by themselves, with no edit: midnight (tasks
     * become overdue, day labels move on) or a timed appointment passing.
     */
    fun nextChange(store: GoyoStore, now: LocalDateTime): LocalDateTime {
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay()
        val passing = store.appointments.items.mapNotNull { a -> (a.validEnd ?: a.start)?.takeIf { it.isAfter(now) } }
        return (passing + midnight).min()
    }
}
