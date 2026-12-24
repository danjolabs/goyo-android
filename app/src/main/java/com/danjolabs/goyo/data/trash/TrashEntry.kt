package com.danjolabs.goyo.data.trash

import com.danjolabs.goyo.data.memos.Memo
import com.danjolabs.goyo.data.tasks.Task
import com.danjolabs.goyo.lib.Id
import java.time.LocalDate
import java.time.ZonedDateTime

/** One row of the Trash screen: a deleted item, newest first. A group stands for its visits deleted with it. */
data class TrashEntry(
    val kind: Kind,
    val id: Id,
    val title: String,
    /** What else it was: a task's progress, or how many visits a group takes with it. */
    val detail: String?,
    val deletedAt: ZonedDateTime,
    /** A visit's date. */
    val date: LocalDate? = null,
) {
    enum class Kind(val label: String) {
        Inbox("Inbox item"),
        Task("Task"),
        Memo("Memo"),
        Category("Appointment category"),
        Group("Appointment group"),
        Visit("Appointment"),
    }
}
