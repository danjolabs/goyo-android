@file:UseSerializers(LocalDateSerializer::class, LocalTimeSerializer::class, LocalDateTimeSerializer::class, ZonedDateTimeSerializer::class)

package com.danjolabs.goyo.data.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import com.danjolabs.goyo.ui.theme.PersonaColor
import java.time.ZonedDateTime

/** Titles are 1–255 characters (functional spec §1, Text). Inputs cut longer text. */
const val TITLE_MAX_LENGTH = 255

/*
 * The prototype's model, after quite-task-tracker/docs/concept.md and goyo-spec spec/functional-spec.md.
 * Everything lives in memory (GoyoStore) and is saved to one JSON file (GoyoPersistence). There is no sync.
 *
 * Ownership while the screens are built in parallel:
 *   InboxItem ............... inbox branch
 *   Persona, Task, Subtask . tasks branch (Task.kt)
 *   Memo and its parts ..... memos branch (Memo.kt)
 *   Appointments ........... appointment branch (Appointment.kt)
 */

/** An inbox item: something captured but not yet decided about. No persona, no structure (concept.md). */
@Serializable
data class InboxItem(
    val id: Id,
    val title: String,
    val body: String,
    /** When it was captured, in the zone it was captured in ([Moments]). */
    val capturedAt: ZonedDateTime,
    /** When it was put in the trash; null while it is live ([trashWithUndo]). */
    val deletedAt: ZonedDateTime? = null,
)

/** A persona categorises a task tree. One is the default ([UserSettings.defaultPersonaId]; concept.md, Personas). */
@Serializable
data class Persona(
    val id: Id,
    val name: String,
    val color: PersonaColor,
)
