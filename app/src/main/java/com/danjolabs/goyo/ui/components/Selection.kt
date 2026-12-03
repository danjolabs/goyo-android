package com.danjolabs.goyo.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable

/**
 * Multi-select on a list (design README, "multi-select"). Long-pressing a row and letting go picks it, which
 * starts selecting; while [active], tapping rows adds or removes them. Picking none ends it.
 */
@Stable
class Selection(initial: List<Long> = emptyList()) {
    val ids = mutableStateListOf<Long>().also { it.addAll(initial) }

    val active: Boolean get() = ids.isNotEmpty()
    val count: Int get() = ids.size

    operator fun contains(id: Long): Boolean = id in ids

    fun toggle(id: Long) {
        if (!ids.remove(id)) ids.add(id)
    }

    fun selectAll(all: List<Long>) {
        all.forEach { if (it !in ids) ids.add(it) }
    }

    fun clear() = ids.clear()

    /** Whether row [id] shows as picked; null while not selecting (the row draws normally). */
    fun picked(id: Long): Boolean? = if (active) id in ids else null
}

@Composable
fun rememberSelection(): Selection =
    rememberSaveable(saver = listSaver(save = { it.ids.toList() }, restore = { Selection(it) })) { Selection() }

/** "1 task", "9 subtasks". */
fun count(n: Int, noun: String): String = "$n $noun" + if (n == 1) "" else "s"
