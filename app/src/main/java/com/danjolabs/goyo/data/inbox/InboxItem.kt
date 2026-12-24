@file:UseSerializers(ZonedDateTimeSerializer::class)

package com.danjolabs.goyo.data.inbox

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.danjolabs.goyo.data.appointments.Appointment
import com.danjolabs.goyo.data.memos.Memo
import com.danjolabs.goyo.data.tasks.Task
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.ZonedDateTimeSerializer
import java.time.ZonedDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/** An inbox item: something captured but not yet decided about. No area, no structure. */
@Entity(tableName = "inbox_items")
@Serializable
data class InboxItem(
    @PrimaryKey val id: Id,
    val title: String,
    val body: String,
    /** When it was captured, in the zone it was captured in. */
    val createdAt: ZonedDateTime,
    /** When it was put in the trash or moved; null while it is in the inbox ([trashWithUndo]). */
    val deletedAt: ZonedDateTime? = null,
    /** The row this one is a copy of, when two devices changed the same text and both versions were kept. */
    val conflictOf: Id? = null,
    /** What Move to made of it, and that row's id. A moved item is deleted but not shown in the trash. */
    val movedTo: MoveTarget? = null,
    val movedToId: Id? = null,
)

@Serializable
enum class MoveTarget {
    @SerialName("task")
    Task,

    @SerialName("appointmentGroup")
    Appointment,

    @SerialName("memo")
    Memo,
}
