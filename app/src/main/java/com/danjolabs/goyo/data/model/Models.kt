@file:UseSerializers(LocalDateSerializer::class, LocalTimeSerializer::class, LocalDateTimeSerializer::class, ZonedDateTimeSerializer::class)

package com.danjolabs.goyo.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import com.danjolabs.goyo.ui.theme.AreaColor
import java.time.ZonedDateTime

/*
 * The prototype's model, after quite-task-tracker/docs/concept.md and goyo-spec spec/functional-spec.md.
 * Everything lives in memory (GoyoStore) and is saved to a database (GoyoStorage). There is no sync.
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
    /** When it was captured, in the zone it was captured in ([Moments]). */
    val capturedAt: ZonedDateTime,
    /** When it was put in the trash; null while it is live ([trashWithUndo]). */
    val deletedAt: ZonedDateTime? = null,
)

/** An area categorises a task tree. One is the default ([UserSettings.defaultAreaId]; concept.md, Areas). */
@Serializable
data class Area(
    val id: Id,
    val name: String,
    val color: AreaColor,
    /** When it was made; null when that was before it was kept. */
    val createdAt: ZonedDateTime? = null,
)
