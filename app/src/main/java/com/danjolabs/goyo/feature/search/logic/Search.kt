package com.danjolabs.goyo.feature.search.logic

import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.memos.plain
import com.danjolabs.goyo.data.tasks.TaskState
import com.danjolabs.goyo.feature.inbox.logic.InboxFormats
import com.danjolabs.goyo.feature.memos.logic.MemoFormats
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.ui.Formats

/** The stores search looks in, in the order "everywhere" lists them. */
enum class SearchStore(val label: String) {
    Memos("Memos"),
    Appointments("Appointments"),
    Tasks("Tasks"),
    Inbox("Inbox"),
}

/** One result row: title, a line under it, and a time or state on the right. */
data class SearchHit(val store: SearchStore, val id: Id, val title: String, val body: String, val end: String)

/**
 * Search over the in-memory stores, case-insensitive. The search screen shows the current screen's store first
 * ([scopeOf]) and offers "Search everywhere"; Today starts everywhere.
 */
object Search {
    fun scopeOf(d: Destination): SearchStore? = when (d) {
        Destination.Inbox -> SearchStore.Inbox
        Destination.Tasks -> SearchStore.Tasks
        Destination.Memos -> SearchStore.Memos
        Destination.Appointments -> SearchStore.Appointments
        Destination.Today -> null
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
                SearchHit(
                    where,
                    m.id,
                    m.title,
                    line?.let(::plain) ?: m.firstLine,
                    MemoFormats.lastUsed(m.lastUsedAt.toLocalDateTime(), now),
                )
            }

            // Appointment groups, matched on the title, the category or a visit's note; they open on the group page.
            SearchStore.Appointments -> store.appointments.groups.mapNotNull { g ->
                val cat = store.appointments.category(g.categoryId)?.name.orEmpty()
                val visits = store.appointments.visits(g.id)
                val note = (visits.upcoming + visits.past).firstOrNull { has(it.note) }?.note
                if (!has(g.title) && !has(cat) && note == null) return@mapNotNull null
                val today = store.today()
                SearchHit(
                    where,
                    g.id,
                    g.title,
                    note ?: cat,
                    visits.next?.let {
                        Formats.weekdayDate(it.date, today)
                    }.orEmpty(),
                )
            }

            SearchStore.Tasks -> store.tasks.items.filter { t ->
                has(t.title) || has(t.note) || t.subtasks.any { has(it.title) }
            }
                .sortedBy { it.position }
                .map { t ->
                    val sub = t.subtasks.firstOrNull { has(it.title) && !has(t.title) }
                    val area = store.areas.get(t.areaId)?.name.orEmpty()
                    val end = when (t.state(store.today())) {
                        TaskState.Done -> "Done"
                        TaskState.Archive -> "Archived"
                        else -> t.deadline?.let { Formats.dateNear(it, store.today()) }.orEmpty()
                    }
                    SearchHit(
                        where,
                        t.id,
                        t.title,
                        sub?.title ?: listOfNotNull(area, t.progress).joinToString(" · "),
                        end,
                    )
                }

            SearchStore.Inbox -> store.inbox.items.filter { has(it.title) || has(it.body) }.asReversed().map { i ->
                SearchHit(
                    where,
                    i.id,
                    i.title,
                    InboxFormats.firstLine(i.body),
                    Formats.listTime(i.createdAt.toLocalDateTime(), now),
                )
            }
        }
    }

    /** Every store, in [SearchStore] order, leaving out the empty ones. */
    fun everywhere(store: GoyoStore, query: String): List<Pair<SearchStore, List<SearchHit>>> =
        SearchStore.entries.map { it to find(store, query, it) }.filter { it.second.isNotEmpty() }
}
