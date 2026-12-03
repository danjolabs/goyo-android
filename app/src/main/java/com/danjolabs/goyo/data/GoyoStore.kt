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
 * The prototype's in-memory data. Lists are snapshot state, so composables that read them recompose on change.
 * One sub-store per destination, each in its own file, so the screen branches don't edit the same file.
 */
class GoyoStore(val clock: Clock = Clock.systemDefaultZone()) {
    private val ids = AtomicLong(1000)
    internal fun nextId(): Long = ids.incrementAndGet()

    fun now(): LocalDateTime = LocalDateTime.now(clock)
    fun today(): LocalDate = LocalDate.now(clock)

    val tasks = TaskStore(this)
    val memos = MemoStore(this)
    val plans = PlanStore(this)
    val inbox = InboxStore(this)

    /** One-time hints the user has closed (design README, "one-time tab hints"). */
    val dismissedHints: SnapshotStateList<String> = mutableStateListOf()

    /** The drawer's persona filter (null = All). The Tasks chips show and set the same filter. */
    var personaFilter by mutableStateOf<Long?>(null)

    /** Sync changes waiting for a decision (the drawer's "N to review"). The prototype has no sync; samples set 2. */
    var syncToReview by mutableIntStateOf(0)

    companion object {
        /** The canvas "today": Thu 3 Dec 2026, 10:00 in Seoul. Screenshot tests use it to match the frames. */
        val CanvasClock: Clock = Clock.fixed(
            LocalDateTime.of(2026, 12, 3, 10, 0).atZone(ZoneId.of("Asia/Seoul")).toInstant(),
            ZoneId.of("Asia/Seoul"),
        )

        /** A store filled with the canvas sample data. */
        fun withSamples(clock: Clock = Clock.systemDefaultZone()): GoyoStore =
            GoyoStore(clock).apply {
                inbox.seed()
                tasks.seed()
                memos.seed()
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

/** Plans exist only as a Move to target in this pass (Agenda is out of scope). */
class PlanStore(private val store: GoyoStore) {
    val items: SnapshotStateList<Plan> = mutableStateListOf()

    fun addFromText(title: String, body: String): Plan =
        Plan(store.nextId(), title, body, start = null).also { items.add(it) }

    fun remove(id: Long) {
        items.removeAll { it.id == id }
    }
}
