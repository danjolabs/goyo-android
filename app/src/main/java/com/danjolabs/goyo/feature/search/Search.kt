package com.danjolabs.goyo.feature.search

import com.danjolabs.goyo.data.model.Id
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.model.TaskState
import com.danjolabs.goyo.data.model.plain
import com.danjolabs.goyo.feature.appointments.AppointmentFormats
import com.danjolabs.goyo.feature.inbox.InboxFormats
import com.danjolabs.goyo.feature.memos.MemoFormats
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.navigation.Destination
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The stores search looks in, in the order "everywhere" lists them (spec §10: Memos, Appointments, Tasks, Inbox). */
enum class SearchStore(val label: String) { Memos("Memos"), Appointments("Appointments"), Tasks("Tasks"), Inbox("Inbox") }

/** One result row: title, a line under it, and a time or state on the right. */
data class SearchHit(val store: SearchStore, val id: Id, val title: String, val body: String, val end: String)

/**
 * Search over the in-memory stores, case-insensitive. The search screen shows the current screen's store first
 * ([scopeOf]) and offers "Search everywhere"; Today starts everywhere.
 */
object Search {
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

    fun scopeOf(d: Destination): SearchStore? = when (d) {
        Destination.Inbox -> SearchStore.Inbox
        Destination.Tasks -> SearchStore.Tasks
        Destination.Memos -> SearchStore.Memos
        Destination.Appointments -> SearchStore.Appointments
        Destination.Overview -> null
    }

    fun find(store: GoyoStore, query: String, where: SearchStore): List<SearchHit> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        fun has(s: String) = s.contains(q, ignoreCase = true)
        val now = store.now()
        return when (where) {
            SearchStore.Memos -> (store.memos.pinned + store.memos.others).filter { it.matches(q) }.map { m ->
                // The line that matched, as the row shows it; else the memo's first line.
                val line = m.copyAllText().lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() && has(it) }
                SearchHit(where, m.id, m.title, line?.let(::plain) ?: m.firstLine, MemoFormats.lastUsed(m.lastUsed.toLocalDateTime(), now))
            }
            // Appointment groups, matched on the title, the category or a visit's note; they open on the group page.
            SearchStore.Appointments -> store.appointments.groups.mapNotNull { g ->
                val cat = store.appointments.category(g.categoryId)?.name.orEmpty()
                val visits = store.appointments.visits(g.id)
                val note = (visits.upcoming + visits.past).firstOrNull { has(it.note) }?.note
                if (!has(g.title) && !has(cat) && note == null) return@mapNotNull null
                val today = store.today()
                SearchHit(where, g.id, g.title, note ?: cat, visits.next?.let { AppointmentFormats.day(it.date, today) }.orEmpty())
            }
            SearchStore.Tasks -> store.tasks.items.filter { t -> has(t.title) || has(t.description) || t.subtasks.any { has(it.title) } }
                .sortedBy { it.position }
                .map { t ->
                    val sub = t.subtasks.firstOrNull { has(it.title) && !has(t.title) }
                    val persona = store.tasks.persona(t.personaId)?.name.orEmpty()
                    val end = when (t.state(store.today())) {
                        TaskState.Done -> "Done"
                        TaskState.Archive -> "Archived"
                        else -> t.deadline?.format(dayMonth).orEmpty()
                    }
                    SearchHit(where, t.id, t.title, sub?.title ?: listOfNotNull(persona, t.progress).joinToString(" · "), end)
                }
            SearchStore.Inbox -> store.inbox.items.filter { has(it.title) || has(it.body) }.asReversed().map { i ->
                SearchHit(where, i.id, i.title, InboxFormats.firstLine(i.body), Formats.listTime(i.capturedAt.toLocalDateTime(), now))
            }
        }
    }

    /** Every store, in [SearchStore] order, leaving out the empty ones. */
    fun everywhere(store: GoyoStore, query: String): List<Pair<SearchStore, List<SearchHit>>> =
        SearchStore.entries.map { it to find(store, query, it) }.filter { it.second.isNotEmpty() }
}
