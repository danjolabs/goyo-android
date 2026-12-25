@file:UseSerializers(ZonedDateTimeSerializer::class)

package com.danjolabs.goyo.data.memos

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.Positions
import com.danjolabs.goyo.lib.ZonedDateTimeSerializer
import java.time.ZonedDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/** A memo: fields on top, then a description. */
@Entity(tableName = "memos")
@Serializable
data class Memo(
    @PrimaryKey val id: Id,
    val title: String,
    val fields: List<MemoField> = emptyList(),
    val description: List<MemoLine> = emptyList(),
    val pinned: Boolean = false,
    /** Place in the custom order ([Positions]): a fractional index, so a move rewrites only this row. */
    val position: String = Positions.FIRST,
    /** Set when the memo is opened or anything is copied from it. Shown on the row; the list keeps its own order. */
    val lastUsedAt: ZonedDateTime,
    val createdAt: ZonedDateTime,
    /** When it was put in the trash; null while it is live ([trashWithUndo]). */
    val deletedAt: ZonedDateTime? = null,
    /** The row this one is a copy of, when two devices changed the same text and both versions were kept. */
    val conflictOf: Id? = null,
    val labelIds: List<Id> = emptyList(),
) {
    /** Copy all: "label: value" lines (grouped ones under their group name), then the description. */
    fun copyAllText(): String = MemoText.format(fields, description)

    /**
     * The list row's second line: the first line of [copyAllText], with its markdown shown
     * as the app shows it: "- [ ] x" as "☐ x", "- [x] x" as "☒ x", and a bullet without its "- ".
     */
    val firstLine: String
        get() = copyAllText().lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty().let(::plain)

    /** True if [query] occurs in the title, a field or the description, ignoring case. */
    fun matches(query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        return title.contains(q, ignoreCase = true) || copyAllText().contains(q, ignoreCase = true)
    }
}

/** A field entry: a label · value pair, or a named group of pairs. */
@Serializable
sealed interface MemoField {
    @Serializable
    @SerialName("pair")
    data class Pair(val label: String, val value: String) : MemoField

    @Serializable
    @SerialName("group")
    data class Group(val name: String, val pairs: List<Pair>) : MemoField
}

/** A description line: text, a checkbox, or a gap (a blank line in the source text). */
@Serializable
sealed interface MemoLine {
    @Serializable
    @SerialName("text")
    data class Text(val text: String) : MemoLine

    /** [depth] 1 sits under the checkbox above it ([MemoParser.tidy] keeps one there); there is no deeper level. */
    @Serializable
    @SerialName("check")
    data class Check(val text: String, val done: Boolean, val depth: Int = 0) : MemoLine

    @Serializable
    @SerialName("gap")
    data object Gap : MemoLine
}
