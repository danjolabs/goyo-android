package com.danjolabs.goyo.data

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.danjolabs.goyo.ui.theme.PersonaColor

/** Owned by the tasks branch. Keep [addFromText] and [remove]: the inbox's Move to uses them. */
class TaskStore(private val store: GoyoStore) {
    val personas: SnapshotStateList<Persona> = mutableStateListOf()
    val items: SnapshotStateList<Task> = mutableStateListOf()

    fun persona(id: Long): Persona? = personas.firstOrNull { it.id == id }
    val defaultPersona: Persona get() = personas.first { it.isDefault }

    /** A new task with no deadline in the default persona, at the end of the custom order. */
    fun addFromText(title: String, note: String = ""): Task =
        Task(
            id = store.nextId(),
            title = title,
            note = note,
            personaId = defaultPersona.id,
            createdAt = store.now(),
            order = (items.maxOfOrNull { it.order } ?: 0) + 1,
        ).also { items.add(it) }

    fun remove(id: Long) {
        items.removeAll { it.id == id }
    }

    /** Sample data. The tasks branch replaces it with the canvas's task samples. */
    internal fun seed() {
        personas.addAll(
            listOf(
                Persona(1, "Personal", PersonaColor.Blue, isDefault = true),
                Persona(2, "Work", PersonaColor.Gray),
                Persona(3, "Family", PersonaColor.Brown),
            ),
        )
        val now = store.now()
        val today = store.today()
        items.addAll(
            listOf(
                Task(101, "Renew passport", personaId = 1, createdAt = now.minusDays(10), order = 1),
                Task(102, "Ship v2", personaId = 2, deadline = today.plusDays(8), createdAt = now.minusDays(20), order = 2),
                Task(103, "Book the car service", personaId = 3, deadline = today.minusDays(3), createdAt = now.minusDays(30), order = 3),
            ),
        )
    }
}
