package com.danjolabs.goyo.data

import java.time.LocalDateTime

/*
 * Owned by the memos branch. Keep `MemoStore.addFromText` working: the inbox's Move to → Memo calls it.
 */

/** A memo: fields on top, then a description (design README, "memo = fields + description"). */
data class Memo(
    val id: Long,
    val title: String,
    val fields: List<MemoField> = emptyList(),
    val description: List<MemoLine> = emptyList(),
    val pinned: Boolean = false,
    val lastUsed: LocalDateTime,
)

/** A field entry: a label · value pair, or a named group of pairs. */
sealed interface MemoField {
    data class Pair(val label: String, val value: String) : MemoField
    data class Group(val name: String, val pairs: List<Pair>) : MemoField
}

/** A description line: text, a checkbox, or a gap (a blank line in the source text). */
sealed interface MemoLine {
    data class Text(val text: String) : MemoLine
    data class Check(val text: String, val done: Boolean) : MemoLine
    data object Gap : MemoLine
}

/** Parses inbox or pasted text into fields and a description, once (spec §6.7). The memos branch implements it. */
object MemoParser {
    data class Result(val fields: List<MemoField>, val description: List<MemoLine>)

    /** Placeholder until the memos branch lands: every line becomes text, blank lines become gaps. */
    fun parse(text: String): Result = Result(
        fields = emptyList(),
        description = text.lines().map { if (it.isBlank()) MemoLine.Gap else MemoLine.Text(it) },
    )
}
