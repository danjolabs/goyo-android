package com.danjolabs.goyo.feature.tasks

/** Where a dragged subtask lands relative to the row under the finger (design README, "drag in the tree"). */
enum class Drop {
    /** Top half of the row: move above it. */
    Above,

    /** Bottom half, left or right third: move below it. */
    Below,

    /** Bottom-centre third ("↓ Then"): follow it, making a sequence or joining the target's, right after it. */
    Then,
}

/**
 * Sequence logic for one task's tree, on ids. A layout is concept.md's structure document at depth two:
 * each entry is a single subtask (a list of one) or a sequence of 2+ members, in order.
 *
 * Rules:
 * - Only [Drop.Then] makes or extends a sequence.
 * - [Drop.Above] and [Drop.Below] never put a subtask inside a sequence: on a sequence member they resolve to
 *   just before or just after the whole sequence.
 * - Taking a member out relinks its neighbours; a sequence left with one member dissolves into a single subtask.
 */
object Sequences {
    fun normalize(layout: List<List<Long>>): List<List<Long>> = layout.filter { it.isNotEmpty() }

    /** [layout] without [id]. Its sequence closes the gap; one left alone becomes a single subtask. */
    fun remove(layout: List<List<Long>>, id: Long): List<List<Long>> = normalize(layout.map { g -> g.filter { it != id } })

    /** Moves [id] relative to [target]. Returns [layout] unchanged when either is missing or they are the same. */
    fun move(layout: List<List<Long>>, id: Long, target: Long, drop: Drop): List<List<Long>> {
        if (id == target || layout.none { id in it } || layout.none { target in it }) return layout
        val rest = remove(layout, id)
        val gi = rest.indexOfFirst { target in it }
        val group = rest[gi]
        val out = rest.toMutableList()
        when (drop) {
            Drop.Then -> {
                val ti = group.indexOf(target)
                out[gi] = group.take(ti + 1) + id + group.drop(ti + 1)
            }
            Drop.Above -> out.add(gi, listOf(id))
            Drop.Below -> out.add(gi + 1, listOf(id))
        }
        return out
    }

    /** Every "a then b" pair. Two layouts with the same links have the same sequences. */
    fun links(layout: List<List<Long>>): Set<Pair<Long, Long>> =
        layout.flatMap { g -> g.zipWithNext() }.toSet()

    fun inSequence(layout: List<List<Long>>, id: Long): Boolean = layout.any { it.size > 1 && id in it }

    /** Whether going from [before] to [after] changed any sequence (shows the Undo toast). */
    fun sequencesChanged(before: List<List<Long>>, after: List<List<Long>>): Boolean = links(before) != links(after)

    /** True when [id] is in a sequence in [before] and a single subtask in [after]. */
    fun leaves(before: List<List<Long>>, after: List<List<Long>>, id: Long): Boolean =
        inSequence(before, id) && !inSequence(after, id)

    /** The member [id] follows in [layout], if any. */
    fun predecessor(layout: List<List<Long>>, id: Long): Long? =
        layout.firstNotNullOfOrNull { g -> g.indexOf(id).takeIf { it > 0 }?.let { g[it - 1] } }
}
