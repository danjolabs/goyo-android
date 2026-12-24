package com.danjolabs.goyo.data.trash

import androidx.compose.runtime.snapshots.SnapshotStateList
import java.time.ZonedDateTime

/*
 * Soft delete. Deleting a row moves it from its store's live list to the store's trash list with `deletedAt` set;
 * nothing is removed until Delete forever or Empty trash. Undo and Restore move it back with `deletedAt` cleared.
 * A deleted row is kept (and saved) so that sync can later tell other devices about the delete.
 */

/**
 * Moves every row matching [predicate] from this list to [trash], marked deleted at [at] by [mark], and returns
 * an undo that puts each one back where it was, unmarked. One undo covers a multi-select delete.
 */
internal fun <T> SnapshotStateList<T>.trashWithUndo(
    trash: SnapshotStateList<T>,
    at: ZonedDateTime,
    mark: (T, ZonedDateTime?) -> T,
    predicate: (T) -> Boolean,
): () -> Unit {
    val removed = withIndex().filter { predicate(it.value) }.map { it.index to it.value }
    if (removed.isEmpty()) return {}
    removed.asReversed().forEach { (i, _) -> removeAt(i) }
    val marked = removed.map { (i, v) -> i to mark(v, at) }
    trash.addAll(marked.map { it.second })
    return { marked.forEach { (i, v) -> if (trash.remove(v)) add(i.coerceAtMost(size), mark(v, null)) } }
}

/** Takes the rows matching [predicate] out of [trash], unmarked, and adds them to the end of this list. */
internal fun <T> SnapshotStateList<T>.restoreFrom(
    trash: SnapshotStateList<T>,
    mark: (T, ZonedDateTime?) -> T,
    predicate: (T) -> Boolean,
): List<T> {
    val back = trash.filter(predicate)
    trash.removeAll(back.toSet())
    return back.map { mark(it, null) }.also { addAll(it) }
}
