package com.danjolabs.goyo.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.staticCompositionLocalOf
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicLong

/**
 * The app's data, held in memory and saved to a file by [GoyoPersistence]. Lists are snapshot state, so composables that read them recompose on change.
 * One sub-store per destination, each in its own file, so the screen branches don't edit the same file.
 */
class GoyoStore(val clock: Clock = Clock.systemDefaultZone()) {
    private val ids = AtomicLong(1000)
    internal fun nextId(): Long = ids.incrementAndGet()

    fun now(): LocalDateTime = LocalDateTime.now(clock)
    fun today(): LocalDate = LocalDate.now(clock)

    val tasks = TaskStore(this)
    val memos = MemoStore(this)
    val appointments = AppointmentStore(this)
    val inbox = InboxStore(this)

    /** One-time hints the user has closed (design README, "one-time tab hints"). */
    val dismissedHints: SnapshotStateList<String> = mutableStateListOf()

    /** The drawer's persona filter (null = All). The Tasks chips show and set the same filter. */
    var personaFilter by mutableStateOf<Long?>(null)

    /** Sync changes waiting for a decision (the drawer's "N to review"). The prototype has no sync; samples set 2. */
    var syncToReview by mutableIntStateOf(0)

    /** What is saved between launches (see [GoyoData]). Reads every list, so a snapshotFlow over it sees each change. */
    fun toData(): GoyoData = GoyoData(
        lastId = ids.get(),
        personas = tasks.personas.toList(),
        tasks = tasks.items.toList(),
        memos = memos.items.toList(),
        appointmentCategories = appointments.categories.toList(),
        appointmentGroups = appointments.groups.toList(),
        appointments = appointments.items.toList(),
        inbox = inbox.items.toList(),
        dismissedHints = dismissedHints.toList(),
        groupView = appointments.view,
    )

    /** Replaces everything with [data]. The id counter moves past every saved id, so new ids stay unique. */
    fun restore(data: GoyoData) {
        clearLists()
        tasks.personas.addAll(data.personas)
        tasks.items.addAll(data.tasks)
        memos.items.addAll(data.memos)
        appointments.categories.addAll(data.appointmentCategories)
        appointments.groups.addAll(data.appointmentGroups)
        appointments.items.addAll(data.appointments)
        inbox.items.addAll(data.inbox)
        dismissedHints.addAll(data.dismissedHints)
        appointments.view = data.groupView
        val maxId = (
            data.personas.map { it.id } + data.tasks.flatMap { t -> listOf(t.id) + t.subtasks.map { it.id } } +
                data.memos.map { it.id } + data.appointmentCategories.map { it.id } + data.appointmentGroups.map { it.id } +
                data.appointments.map { it.id } + data.inbox.map { it.id }
            ).maxOrNull() ?: 0L
        ids.set(maxOf(ids.get(), data.lastId, maxId))
        tasks.ensureDefaultPersona()
    }

    /** Settings → Clear all data: everything goes, leaving the one default persona the app needs. */
    fun clearAll() {
        clearLists()
        personaFilter = null
        syncToReview = 0
        tasks.ensureDefaultPersona()
    }

    private fun clearLists() {
        tasks.personas.clear()
        tasks.items.clear()
        memos.items.clear()
        appointments.categories.clear()
        appointments.groups.clear()
        appointments.items.clear()
        inbox.items.clear()
        dismissedHints.clear()
    }

    /**
     * Settings → Load sample data: adds the canvas samples to what is already here, with fresh ids so nothing
     * clashes. Sample personas join an existing persona with the same name; the existing default stays the default.
     * Tasks go after the existing ones in the custom order; inbox items fall in by capture time.
     */
    fun addSamples() {
        val s = withSamples(clock)
        val personaIds = s.tasks.personas.associate { p ->
            val existing = tasks.personas.firstOrNull { it.name == p.name }
            p.id to (existing?.id ?: nextId().also { id -> tasks.personas.add(p.copy(id = id, isDefault = false)) })
        }
        tasks.ensureDefaultPersona()
        val categoryIds = s.appointments.categories.associate { c ->
            c.id to nextId().also { id -> appointments.categories.add(c.copy(id = id, personaId = personaIds.getValue(c.personaId))) }
        }
        val groupIds = s.appointments.groups.associate { g ->
            g.id to nextId().also { id -> appointments.groups.add(g.copy(id = id, categoryId = categoryIds.getValue(g.categoryId))) }
        }
        s.appointments.items.forEach { a -> appointments.items.add(a.copy(id = nextId(), groupId = groupIds.getValue(a.groupId))) }
        val orderBase = tasks.items.maxOfOrNull { it.order } ?: 0
        s.tasks.items.sortedBy { it.order }.forEach { t ->
            tasks.items.add(
                t.copy(
                    id = nextId(),
                    personaId = personaIds.getValue(t.personaId),
                    order = orderBase + t.order,
                    tree = t.tree.map { g -> g.map { it.copy(id = nextId()) } },
                ),
            )
        }
        s.memos.items.forEach { memos.items.add(it.copy(id = nextId())) }
        // The inbox is oldest first, so the samples go in by capture time rather than at the end.
        val mergedInbox = (inbox.items + s.inbox.items.map { it.copy(id = nextId()) }).sortedBy { it.capturedAt }
        inbox.items.clear()
        inbox.items.addAll(mergedInbox)
    }

    companion object {
        /** The canvas "today": Thu 3 Dec 2026, 10:00 in Seoul. Screenshot tests use it to match the frames. */
        val CanvasClock: Clock = Clock.fixed(
            LocalDateTime.of(2026, 12, 3, 10, 0).atZone(ZoneId.of("Asia/Seoul")).toInstant(),
            ZoneId.of("Asia/Seoul"),
        )

        /** The app's starting point when nothing is saved: no data, just the default persona. */
        fun empty(clock: Clock = Clock.systemDefaultZone()): GoyoStore = GoyoStore(clock).apply { tasks.ensureDefaultPersona() }

        /** A store filled with the canvas sample data. */
        fun withSamples(clock: Clock = Clock.systemDefaultZone()): GoyoStore =
            GoyoStore(clock).apply {
                inbox.seed()
                tasks.seed()
                memos.seed()
                appointments.seed()
                syncToReview = 2
            }
    }
}

/**
 * Removes every element matching [predicate] and returns an undo that puts them back where they were
 * (one Undo toast for a multi-select delete).
 */
internal fun <T> SnapshotStateList<T>.removeAllWithUndo(predicate: (T) -> Boolean): () -> Unit {
    val removed = withIndex().filter { predicate(it.value) }.map { it.index to it.value }
    if (removed.isEmpty()) return {}
    removed.asReversed().forEach { (i, _) -> removeAt(i) }
    return { removed.forEach { (i, v) -> if (v !in this) add(i.coerceAtMost(size), v) } }
}

val LocalGoyoStore = staticCompositionLocalOf<GoyoStore> { error("No GoyoStore provided") }
