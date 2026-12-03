package com.danjolabs.goyo.data

import com.danjolabs.goyo.ui.theme.PersonaColor
import java.time.LocalDate
import java.time.LocalDateTime

/** Titles are 1–255 characters (functional spec §1, Text). Inputs cut longer text. */
const val TITLE_MAX_LENGTH = 255

/*
 * The prototype's model, after quite-task-tracker/docs/concept.md and goyo docs/functional-spec.md.
 * Everything lives in memory (GoyoStore); there is no persistence or sync in this prototype.
 *
 * Ownership while the screens are built in parallel:
 *   InboxItem, Plan ........ inbox branch
 *   Persona, Task, Subtask . tasks branch (Task.kt)
 *   Memo and its parts ..... memos branch (Memo.kt)
 */

/** An inbox item: something captured but not yet decided about. No persona, no structure (concept.md). */
data class InboxItem(
    val id: Long,
    val title: String,
    val body: String,
    val capturedAt: LocalDateTime,
)

/**
 * A plan on the Agenda. Agenda is out of scope for this pass; the store only exists so that
 * Inbox "Move to → Plan" has somewhere to put the item (with defaults, see design handoff §4).
 */
data class Plan(
    val id: Long,
    val title: String,
    val body: String,
    val start: LocalDateTime?,
)

/** A persona categorises a task tree. Exactly one is the default (concept.md, Personas). */
data class Persona(
    val id: Long,
    val name: String,
    val color: PersonaColor,
    val isDefault: Boolean = false,
)
