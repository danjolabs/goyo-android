@file:UseSerializers(LocalDateSerializer::class, LocalTimeSerializer::class, LocalDateTimeSerializer::class, ZonedDateTimeSerializer::class)

package com.danjolabs.goyo.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import com.danjolabs.goyo.ui.theme.AreaColor
import java.time.ZonedDateTime

/*
 * The prototype's model. Everything lives in memory (GoyoStore) and is saved to a database (GoyoStorage). There is no
 * sync yet, but every row has the fields, names and limits the server gives it.
 *
 * Ownership while the screens are built in parallel:
 *   InboxItem ............... inbox branch
 *   Area, Task, Subtask . tasks branch (Task.kt)
 *   Memo and its parts ..... memos branch (Memo.kt)
 *   Appointments ........... appointment branch (Appointment.kt)
 */

/** An inbox item: something captured but not yet decided about. No area, no structure (concept.md). */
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
    @SerialName("task") Task,
    @SerialName("appointmentGroup") Appointment,
    @SerialName("memo") Memo,
}

/** An area categorises a task tree. One is the default ([UserSettings.defaultAreaId]; concept.md, Areas). */
@Entity(tableName = "areas")
@Serializable
data class Area(
    @PrimaryKey val id: Id,
    val name: String,
    val color: AreaColor,
    val createdAt: ZonedDateTime,
    /** Place in the custom order ([Positions]). */
    val position: String = Positions.FIRST,
    /** When it was deleted; null while it is live. The trash doesn't show areas, as what was in one has moved out. */
    val deletedAt: ZonedDateTime? = null,
)
