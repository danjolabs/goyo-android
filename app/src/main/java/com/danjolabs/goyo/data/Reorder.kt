package com.danjolabs.goyo.data

import androidx.compose.runtime.snapshots.SnapshotStateList
import com.danjolabs.goyo.data.model.Id
import com.danjolabs.goyo.data.model.Positions

/**
 * Gives the item [id] of [part] (a run of this list, in order) a position at [targetId]'s index among the rest.
 * When its new neighbours share a position, the whole part gets fresh positions instead.
 */
internal fun <T> SnapshotStateList<T>.moveTo(
    part: List<T>,
    id: Id,
    targetId: Id,
    idOf: (T) -> Id,
    positionOf: (T) -> String,
    withPosition: (T, String) -> T,
) {
    val from = part.indexOfFirst { idOf(it) == id }
    val to = part.indexOfFirst { idOf(it) == targetId }
    if (from < 0 || to < 0 || from == to) return
    val others = part.filterIndexed { i, _ -> i != from }
    val fresh = Positions.at(others.map(positionOf), to)?.let { mapOf(id to it) }
        ?: others.toMutableList().apply { add(to, part[from]) }.map(idOf).zip(Positions.sequence(part.size)).toMap()
    for (i in indices) fresh[idOf(this[i])]?.let { this[i] = withPosition(this[i], it) }
}
