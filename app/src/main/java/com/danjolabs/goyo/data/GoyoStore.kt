package com.danjolabs.goyo.data

import com.danjolabs.goyo.data.model.Appointment
import com.danjolabs.goyo.data.model.AppointmentCategory
import com.danjolabs.goyo.data.model.AppointmentGroup
import com.danjolabs.goyo.data.model.Id
import com.danjolabs.goyo.data.model.Ids
import com.danjolabs.goyo.data.model.InboxItem
import com.danjolabs.goyo.data.model.Memo
import com.danjolabs.goyo.data.model.Positions
import com.danjolabs.goyo.data.model.Task
import com.danjolabs.goyo.data.model.TrashEntry
import com.danjolabs.goyo.data.model.UserSettings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.staticCompositionLocalOf
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * The app's data, held in memory and saved by [GoyoStorage]. Lists are snapshot state, so composables that read them recompose on change.
 * One sub-store per destination, each in its own file, so the screen branches don't edit the same file.
 */
class GoyoStore(val clock: Clock = DeviceClock) {
    /** A new UUIDv7 ([Ids]), timed by [clock]. */
    internal fun nextId(): Id = Ids.new(clock)

    /**
     * Bumped every minute and when the date, time or zone changes ([tick]). [now] and [today] read it, so whatever
     * shows them (the now-line, Due and Backlog, Next and Last, "Yesterday") recomposes and moves on by itself.
     */
    private var ticks by mutableIntStateOf(0)

    /** The clock moved on (the system's minute tick, or a date, time or zone change). */
    fun tick() {
        ticks++
    }

    fun now(): LocalDateTime {
        ticks
        return LocalDateTime.now(clock)
    }

    /** Now as a moment, to the millisecond, as the server keeps it: the instant with the zone it happens in. */
    fun moment(): ZonedDateTime = ZonedDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS)

    private var lastDelete: java.time.Instant? = null

    /**
     * The moment for a delete, always after the previous one. Rows deleted in one action share it, which is how a
     * group knows the visits deleted with it (see [AppointmentStore.deleteGroup]); two actions never share one, even
     * within the clock's resolution.
     */
    internal fun deleteMoment(): ZonedDateTime {
        var m = moment()
        val last = lastDelete
        if (last != null && !m.toInstant().isAfter(last)) m = last.plusMillis(1).atZone(clock.zone)
        lastDelete = m.toInstant()
        return m
    }

    /** [at], a wall-clock time in this store's zone, as a moment (sample data). */
    internal fun moment(at: LocalDateTime): ZonedDateTime = at.atZone(clock.zone)
    fun today(): LocalDate = now().toLocalDate()

    val tasks = TaskStore(this)
    val memos = MemoStore(this)
    val appointments = AppointmentStore(this)
    val inbox = InboxStore(this)

    /** The user's settings ([UserSettings]), saved and (later) synced with the data. */
    var settings by mutableStateOf(UserSettings())

    /** The drawer's area filter (null = All). The Tasks chips show and set the same filter. */
    var areaFilter by mutableStateOf<Id?>(null)


    /** What is saved between launches (see [GoyoData]). Reads every list, so a snapshotFlow over it sees each change. */
    fun toData(): GoyoData = GoyoData(
        settings = settings,
        areas = tasks.areas + tasks.trashedAreas,
        tasks = tasks.items + tasks.trash,
        memos = memos.items + memos.trash,
        appointmentCategories = appointments.categories + appointments.trashedCategories,
        appointmentGroups = appointments.groups + appointments.trashedGroups,
        appointments = appointments.items + appointments.trashedItems,
        inbox = inbox.items + inbox.trash,
    )

    /** Replaces everything with [data]. */
    fun restore(data: GoyoData) {
        clearLists()
        settings = data.settings
        data.areas.splitInto(tasks.areas, tasks.trashedAreas) { it.deletedAt }
        data.tasks.splitInto(tasks.items, tasks.trash) { it.deletedAt }
        data.memos.splitInto(memos.items, memos.trash) { it.deletedAt }
        data.appointmentCategories.splitInto(appointments.categories, appointments.trashedCategories) { it.deletedAt }
        data.appointmentGroups.splitInto(appointments.groups, appointments.trashedGroups) { it.deletedAt }
        data.appointments.splitInto(appointments.items, appointments.trashedItems) { it.deletedAt }
        data.inbox.splitInto(inbox.items, inbox.trash) { it.deletedAt }
        tasks.sortAreas()
        memos.sort()
        appointments.sort()
        tasks.ensureDefaultArea()
    }

    /** Settings → Import JSON: [data] replaces everything. Returns what puts the old data back. */
    fun import(data: GoyoData): () -> Unit {
        val before = toData()
        areaFilter = null
        restore(data)
        return {
            areaFilter = null
            restore(before)
        }
    }

    /** Settings → Clear all data: everything goes, leaving the one default area the app needs. */
    fun clearAll() {
        clearLists()
        areaFilter = null
        tasks.ensureDefaultArea()
    }

    private fun clearLists() {
        listOf(
            tasks.areas, tasks.trashedAreas, tasks.items, tasks.trash, memos.items, memos.trash, inbox.items, inbox.trash,
            appointments.categories, appointments.trashedCategories, appointments.groups, appointments.trashedGroups,
            appointments.items, appointments.trashedItems,
        ).forEach { it.clear() }
    }

    /** Everything in the trash, newest first (the Trash screen). */
    val trash: List<TrashEntry>
        get() {
            val groupsById = (appointments.groups + appointments.trashedGroups).associateBy { it.id }
            val trashedGroups = appointments.trashedGroups.associateBy { it.id }
            return buildList {
                inbox.trash.filter { it.movedTo == null }.forEach { add(TrashEntry(TrashEntry.Kind.Inbox, it.id, it.title, null, it.deletedAt!!)) }
                tasks.trash.forEach { add(TrashEntry(TrashEntry.Kind.Task, it.id, it.title, it.progress, it.deletedAt!!)) }
                memos.trash.forEach { add(TrashEntry(TrashEntry.Kind.Memo, it.id, it.title, null, it.deletedAt!!)) }
                appointments.trashedCategories.forEach {
                    add(TrashEntry(TrashEntry.Kind.Category, it.id, it.name, null, it.deletedAt!!))
                }
                appointments.trashedGroups.forEach { g ->
                    val visits = appointments.trashedItems.count { it.groupId == g.id && it.deletedAt == g.deletedAt }
                    val detail = when (visits) { 0 -> null; 1 -> "1 appointment"; else -> "$visits appointments" }
                    add(TrashEntry(TrashEntry.Kind.Group, g.id, g.title, detail, g.deletedAt!!))
                }
                appointments.trashedItems
                    // Visits deleted with their group are part of the group's entry.
                    .filter { a -> trashedGroups[a.groupId]?.deletedAt != a.deletedAt }
                    .forEach { a ->
                        val title = groupsById[a.groupId]?.title ?: "Appointment"
                        add(TrashEntry(TrashEntry.Kind.Visit, a.id, title, null, a.deletedAt!!, a.date))
                    }
            }.sortedByDescending { it.deletedAt.toInstant() }
        }

    /** Trash → Restore. */
    fun restore(entry: TrashEntry) = when (entry.kind) {
        TrashEntry.Kind.Inbox -> inbox.restoreFromTrash(entry.id)
        TrashEntry.Kind.Task -> tasks.restoreFromTrash(entry.id)
        TrashEntry.Kind.Memo -> memos.restoreFromTrash(entry.id)
        TrashEntry.Kind.Category -> appointments.restoreCategory(entry.id)
        TrashEntry.Kind.Group -> appointments.restoreGroup(entry.id)
        TrashEntry.Kind.Visit -> appointments.restoreVisit(entry.id)
    }

    /** Trash → Delete forever. */
    fun purge(entry: TrashEntry) = when (entry.kind) {
        TrashEntry.Kind.Inbox -> inbox.purge(entry.id)
        TrashEntry.Kind.Task -> tasks.purge(entry.id)
        TrashEntry.Kind.Memo -> memos.purge(entry.id)
        TrashEntry.Kind.Category -> appointments.purgeCategory(entry.id)
        TrashEntry.Kind.Group -> appointments.purgeGroup(entry.id)
        TrashEntry.Kind.Visit -> appointments.purgeVisit(entry.id)
    }

    /**
     * Deletes forever what was deleted more than [TRASH_DAYS] ago (run at launch), including what the Trash screen
     * doesn't show: areas, moved inbox items and single subtasks. Returns how many trash entries went.
     */
    fun purgeExpiredTrash(): Int {
        val cutoff = moment().toInstant().minus(java.time.Duration.ofDays(TRASH_DAYS))
        val expired = trash.filter { it.deletedAt.toInstant().isBefore(cutoff) }
        expired.forEach(::purge)
        fun old(at: ZonedDateTime?) = at != null && at.toInstant().isBefore(cutoff)
        tasks.trashedAreas.removeAll { old(it.deletedAt) }
        inbox.trash.removeAll { old(it.deletedAt) }
        for (list in listOf(tasks.items, tasks.trash)) for (i in list.indices) {
            val kept = list[i].subtaskById.filterValues { !old(it.deletedAt) }
            if (kept.size < list[i].subtaskById.size) list[i] = list[i].copy(subtaskById = kept)
        }
        return expired.size
    }

    /** Trash → Empty trash. */
    fun emptyTrash() {
        inbox.trash.removeAll { it.movedTo == null }
        listOf(
            tasks.trash, memos.trash,
            appointments.trashedCategories, appointments.trashedGroups, appointments.trashedItems,
        ).forEach { it.clear() }
    }

    /**
     * Settings → Load sample data: adds the canvas samples to what is already here, with fresh ids so nothing
     * clashes. Sample areas join an existing area with the same name; the existing default stays the default.
     * Tasks go after the existing ones in the custom order; inbox items fall in by capture time.
     */
    fun addSamples() {
        val s = withSamples(clock)
        val areaIds = s.tasks.areas.associate { p ->
            val existing = tasks.areas.firstOrNull { it.name == p.name }
            p.id to (existing?.id ?: nextId().also { id -> tasks.areas.add(p.copy(id = id, position = Positions.after(tasks.areas.lastOrNull()?.position))) })
        }
        tasks.ensureDefaultArea()
        val categoryIds = s.appointments.categories.associate { c ->
            c.id to appointments.addCategory(c.name, areaIds.getValue(c.areaId)).id
        }
        val groupIds = s.appointments.groups.associate { g ->
            g.id to appointments.addGroup(g.categoryId?.let(categoryIds::getValue), g.title).id
        }
        s.appointments.items.forEach { a -> appointments.items.add(a.copy(id = nextId(), groupId = groupIds.getValue(a.groupId))) }
        var position = (tasks.items + tasks.trash).maxOfOrNull { it.position }
        s.tasks.items.sortedBy { it.position }.forEach { t ->
            position = Positions.after(position)
            tasks.items.add(
                t.copy(
                    id = nextId(),
                    areaId = areaIds.getValue(t.areaId),
                    position = position!!,
                ).withTree(t.tree.map { g -> g.map { it.copy(id = nextId()) } }),
            )
        }
        s.memos.items.forEach { m ->
            val part = if (m.pinned) memos.pinned else memos.others
            memos.items.add(m.copy(id = nextId(), position = Positions.after(part.lastOrNull()?.position)))
            memos.sort()
        }
        // The inbox is oldest first, so the samples go in by capture time rather than at the end.
        val mergedInbox = (inbox.items + s.inbox.items.map { it.copy(id = nextId()) }).sortedBy { it.createdAt }
        inbox.items.clear()
        inbox.items.addAll(mergedInbox)
    }

    companion object {
        /** How long a deleted item stays in the trash before it is deleted forever. */
        const val TRASH_DAYS = 30L

        /** The canvas "today": Thu 3 Dec 2026, 10:00 in Seoul. Screenshot tests use it to match the frames. */
        val CanvasClock: Clock = Clock.fixed(
            LocalDateTime.of(2026, 12, 3, 10, 0).atZone(ZoneId.of("Asia/Seoul")).toInstant(),
            ZoneId.of("Asia/Seoul"),
        )

        /** The app's starting point when nothing is saved: no data, just the default area. */
        fun empty(clock: Clock = DeviceClock): GoyoStore = GoyoStore(clock).apply { tasks.ensureDefaultArea() }

        /** A store filled with the canvas sample data. */
        fun withSamples(clock: Clock = DeviceClock): GoyoStore =
            GoyoStore(clock).apply {
                inbox.seed()
                tasks.seed()
                memos.seed()
                appointments.seed()
            }
    }
}

/**
 * The system clock in the device's current zone. Unlike [Clock.systemDefaultZone], which keeps the zone it was made
 * in, it follows a zone change (travel, or the user changing it) without restarting the app.
 */
object DeviceClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()
    override fun withZone(zone: ZoneId): Clock = Clock.system(zone)
    override fun instant(): java.time.Instant = java.time.Instant.now()
}

/** Adds each of these rows to [live], or to [trash] when [deletedAt] says it was deleted. */
private fun <T> List<T>.splitInto(live: MutableList<T>, trash: MutableList<T>, deletedAt: (T) -> Any?) {
    forEach { if (deletedAt(it) == null) live.add(it) else trash.add(it) }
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
