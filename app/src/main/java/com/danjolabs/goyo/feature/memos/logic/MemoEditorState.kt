package com.danjolabs.goyo.feature.memos.logic

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.danjolabs.goyo.data.memos.Memo
import com.danjolabs.goyo.data.memos.MemoField
import com.danjolabs.goyo.data.memos.MemoParser
import com.danjolabs.goyo.data.memos.MemoText
import com.danjolabs.goyo.lib.MEMO_TEXT_MAX_LENGTH
import com.danjolabs.goyo.lib.limitEdit
import java.util.concurrent.atomic.AtomicLong

private val keys = AtomicLong()

/** A label · value row in the fields card. */
@Stable
class EditField(label: String, value: String) {
    val key = keys.incrementAndGet()
    var label by mutableStateOf(label)
    var value by mutableStateOf(value)
}

/** A top-level entry of the fields card: one field, or a group with its own fields. */
sealed interface EditEntry {
    val key: Long

    class Single(val field: EditField) : EditEntry {
        override val key get() = field.key
    }

    @Stable
    class Group(name: String, fields: List<EditField>) : EditEntry {
        override val key = keys.incrementAndGet()
        var name by mutableStateOf(name)
        val fields = mutableStateListOf<EditField>().also { it.addAll(fields) }
    }
}

/** Where a dragged field or group lands. */
sealed interface DropAt {
    /** Between top-level entries, before entry [index] ([index] = size: at the end). */
    data class Top(val index: Int) : DropAt

    /** Inside [group], before its field [index]. */
    data class InGroup(val group: EditEntry.Group, val index: Int) : DropAt

    /** On "+ Add group": a new group holding the field. */
    data object NewGroup : DropAt
}

/**
 * A field or a group being moved by long-press and drag. [y] is the finger in the card's coordinates; [target] is
 * where it lands on release (null: nowhere new).
 */
class EditDrag(val item: Any, val y: Float, val target: DropAt?) {
    val field: EditField? get() = item as? EditField
    val group: EditEntry.Group? get() = item as? EditEntry.Group
}

/**
 * A row of the fields card the finger can be over while dragging, in visual order, with where a drop just before
 * it lands. See [MemoEditorState.dropRows].
 */
data class DropRow(val id: String, val before: DropAt)

/** What gets focus next, and where its caret goes. */
data class FocusTarget(val key: Long, val caret: Int = 0)

/** The memo editor's state: the title, the fields card and the description as plain text. */
@Stable
class MemoEditorState(memo: Memo, draft: Memo = memo) {
    private val original = memo
    var title by mutableStateOf(draft.title)
    val entries = mutableStateListOf<EditEntry>().also { list ->
        draft.fields.forEach { f ->
            list += when (f) {
                is MemoField.Pair -> EditEntry.Single(EditField(f.label, f.value))
                is MemoField.Group -> EditEntry.Group(f.name, f.pairs.map { EditField(it.label, it.value) })
            }
        }
    }

    /** The description as text: a checkbox line is `- [ ] …` or `- [x] …`, a gap an empty line. */
    var description by mutableStateOf(TextFieldValue(MemoText.description(draft.description)))

    /** Whether the caret is in the description, for the ☑ tool. */
    var descriptionFocused by mutableStateOf(false)
    var focusTarget by mutableStateOf<FocusTarget?>(null)
    var drag by mutableStateOf<EditDrag?>(null)

    /** The ☑ tool is on while every line it would change is a checkbox line. */
    val checkOn: Boolean
        get() = descriptionFocused && toolLines().let { ls ->
            ls.isNotEmpty() && ls.all { CHECK.containsMatchIn(it.text) }
        }

    fun addField() {
        val f = EditField("", "")
        entries += EditEntry.Single(f)
        focusTarget = FocusTarget(f.key)
    }

    fun addGroup() {
        val g = EditEntry.Group("", emptyList())
        entries += g
        focusTarget = FocusTarget(g.key)
    }

    fun addField(to: EditEntry.Group) {
        val f = EditField("", "")
        to.fields += f
        focusTarget = FocusTarget(f.key)
    }

    fun remove(field: EditField) {
        entries.removeAll { it is EditEntry.Single && it.field === field }
        entries.filterIsInstance<EditEntry.Group>().forEach { g -> g.fields.removeAll { it === field } }
    }

    /** ✕ on a group's name row: the group goes, its fields stay where it was. */
    fun ungroup(group: EditEntry.Group) {
        val i = entries.indexOf(group)
        if (i < 0) return
        entries.removeAt(i)
        entries.addAll(i, group.fields.map { EditEntry.Single(it) })
    }

    /** Moves [field] to [at]. Indices are positions before the move, as [dropAt] gives them. */
    fun move(field: EditField, at: DropAt) {
        when (at) {
            is DropAt.Top -> {
                val was = entries.indexOfFirst { it is EditEntry.Single && it.field === field }
                if (was >= 0 && (at.index == was || at.index == was + 1)) return
                remove(field)
                val i = if (was in 0 until at.index) at.index - 1 else at.index
                entries.add(i.coerceIn(0, entries.size), EditEntry.Single(field))
            }

            is DropAt.InGroup -> {
                val was = at.group.fields.indexOfFirst { it === field }
                if (was >= 0 && (at.index == was || at.index == was + 1)) return
                remove(field)
                val i = if (was in 0 until at.index) at.index - 1 else at.index
                at.group.fields.add(i.coerceIn(0, at.group.fields.size), field)
            }

            DropAt.NewGroup -> {
                remove(field)
                val g = EditEntry.Group("", listOf(field))
                entries += g
                focusTarget = FocusTarget(g.key)
            }
        }
    }

    /** Moves [group] with its fields to top-level position [at] (an index before the move). */
    fun move(group: EditEntry.Group, at: DropAt.Top) {
        val was = entries.indexOf(group)
        if (was < 0 || at.index == was || at.index == was + 1) return
        entries.removeAt(was)
        entries.add((if (was < at.index) at.index - 1 else at.index).coerceIn(0, entries.size), group)
    }

    /**
     * The card's rows in visual order, each with where a drop just above it lands: a top-level field or a group's
     * name row (before that entry), a field in a group (before it, in the group), a group's "+ Add field to …" row
     * (the group's end). Ids: `f<key>` field, `g<key>` group name, `a<key>` group's add row.
     * A dragged group only sees top-level positions, so it skips the rows inside groups.
     */
    fun dropRows(forGroup: Boolean): List<DropRow> = buildList {
        entries.forEachIndexed { i, e ->
            when (e) {
                is EditEntry.Single -> add(DropRow("f${e.key}", DropAt.Top(i)))

                is EditEntry.Group -> {
                    add(DropRow("g${e.key}", DropAt.Top(i)))
                    if (!forGroup) {
                        e.fields.forEachIndexed { j, f -> add(DropRow("f${f.key}", DropAt.InGroup(e, j))) }
                        add(DropRow("a${e.key}", DropAt.InGroup(e, e.fields.size)))
                    }
                }
            }
        }
    }

    /**
     * Where a drop at [y] lands: just before the first row whose middle is below [y], or at the end. [span] gives a
     * row's top and bottom by id (null when not laid out); [addGroup] is "+ Add group"'s span, which makes a new
     * group for a field.
     */
    fun dropAt(
        y: Float,
        forGroup: Boolean,
        span: (String) -> ClosedFloatingPointRange<Float>?,
        addGroup: ClosedFloatingPointRange<Float>?,
    ): DropAt {
        if (!forGroup && addGroup != null && y in addGroup) return DropAt.NewGroup
        for (row in dropRows(forGroup)) {
            val r = span(row.id) ?: continue
            if (y < (r.start + r.endInclusive) / 2) return row.before
        }
        return DropAt.Top(entries.size)
    }

    /**
     * Typing in the description. Enter on a checkbox line starts the next line with an unticked box at the same
     * depth; Enter on an empty checkbox line takes a depth-1 box back to depth 0, and a depth-0 box off, as list
     * editors do.
     */
    fun onDescriptionChange(value: TextFieldValue) {
        val old = description
        description = enterOnCheck(old, value) ?: limited(old, value)
    }

    private fun limited(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
        val text = limitEdit(old.text, new.text, MEMO_TEXT_MAX_LENGTH)
        if (text.length == new.text.length) return new
        // The cut is just before the caret, which goes back by as much.
        return TextFieldValue(
            text,
            TextRange((new.selection.end - (new.text.length - text.length)).coerceIn(0, text.length)),
        )
    }

    /** The fields' text together, which has one limit ([MEMO_TEXT_MAX_LENGTH]). */
    val fieldsLength: Int
        get() = entries.sumOf { e ->
            when (e) {
                is EditEntry.Single -> e.field.label.length + e.field.value.length
                is EditEntry.Group -> e.name.length + e.fields.sumOf { it.label.length + it.value.length }
            }
        }

    /** How long [text], one of the fields' texts, can get with the others as they are. */
    fun fieldRoom(text: String): Int = (MEMO_TEXT_MAX_LENGTH - (fieldsLength - text.length)).coerceAtLeast(0)

    private fun enterOnCheck(old: TextFieldValue, new: TextFieldValue): TextFieldValue? {
        val at = old.selection.start
        val typedNewline = old.selection.collapsed && new.selection.collapsed && new.selection.start == at + 1 &&
            new.text.length == old.text.length + 1 && new.text[at] == '\n' &&
            new.text.regionMatches(
                0,
                old.text,
                0,
                at,
            ) && new.text.regionMatches(at + 1, old.text, at, old.text.length - at)
        if (!typedNewline) return null
        val lineStart = old.text.lastIndexOf('\n', at - 1) + 1
        val lineEnd = old.text.indexOf('\n', at).let { if (it < 0) old.text.length else it }
        val line = old.text.substring(lineStart, lineEnd)
        val m = CHECK.find(line) ?: return null
        // Enter inside the marker itself is plain typing.
        if (at - lineStart < m.range.last + 1) return null
        val indent = m.groups[1]!!.value
        if (line.substring(m.range.last + 1).isBlank()) {
            val replacement = if (indent.isEmpty()) "" else CHECK_PREFIX
            val text = old.text.substring(0, lineStart) + replacement + old.text.substring(lineEnd)
            return TextFieldValue(text, TextRange(lineStart + replacement.length))
        }
        val prefix = "\n" + (if (indent.isEmpty()) "" else "  ") + CHECK_PREFIX
        val text = old.text.substring(0, at) + prefix + old.text.substring(at)
        return TextFieldValue(text, TextRange(at + prefix.length))
    }

    /**
     * The ☑ tool: the caret's line, or the lines a selection covers, become checkbox lines; when they all are already,
     * they go back to text. Blank lines in a selection stay blank.
     */
    fun toggleCheckLine() {
        if (!descriptionFocused) return
        val ls = toolLines()
        if (ls.isEmpty()) return
        val off = ls.all { CHECK.containsMatchIn(it.text) }
        var text = description.text
        var sel = description.selection
        // From the last line up, so earlier lines' offsets stay put.
        for (l in ls.asReversed()) {
            if (off) {
                val m = CHECK.find(l.text)!!
                val from = l.start + m.groups[1]!!.range.last + 1
                val to = l.start + m.range.last + 1
                text = text.removeRange(from, to)
                sel = TextRange(removed(sel.start, from, to), removed(sel.end, from, to))
            } else if (!CHECK.containsMatchIn(l.text)) {
                val at = l.start + (l.text.length - l.text.trimStart().length)
                text = text.substring(0, at) + CHECK_PREFIX + text.substring(at)
                sel = TextRange(inserted(sel.start, at), inserted(sel.end, at))
            }
        }
        description = TextFieldValue(text, sel)
    }

    private class Line(val start: Int, val text: String)

    /** The lines [toggleCheckLine] works on: the caret's line, or the non-blank lines a selection touches. */
    private fun toolLines(): List<Line> {
        val text = description.text
        val from = description.selection.min
        // A selection ending at a line's start doesn't take that line.
        val to = description.selection.max.let { if (it > from && text[it - 1] == '\n') it - 1 else it }
        val all = buildList {
            var start = text.lastIndexOf('\n', from - 1) + 1
            while (true) {
                val end = text.indexOf('\n', start).let { if (it < 0) text.length else it }
                add(Line(start, text.substring(start, end)))
                if (end >= to || end == text.length) break
                start = end + 1
            }
        }
        return if (all.size == 1) all else all.filter { it.text.isNotBlank() }
    }

    /**
     * The memo as it would be saved untouched, to compare [toMemo] with ([changed]): saving normalises (trims, drops
     * empty rows), so the original itself would differ. Lazy, so building it doesn't build another baseline.
     */
    private val unchanged: Memo by lazy { MemoEditorState(original).toMemo() }

    /** Whether anything was edited: Save waits for a change, and leaving with one asks first. */
    val changed: Boolean get() = toMemo() != unchanged

    companion object {
        /** Keeps the draft across rotation and process death: the memo it started from and the edited memo. */
        val Saver: Saver<MemoEditorState, Any> = listSaver(
            save = {
                listOf(
                    Json.encodeToString(Memo.serializer(), it.original),
                    Json.encodeToString(Memo.serializer(), it.toMemo()),
                )
            },
            restore = {
                MemoEditorState(
                    Json.decodeFromString(Memo.serializer(), it[0]),
                    Json.decodeFromString(Memo.serializer(), it[1]),
                )
            },
        )
        private val Json get() = com.danjolabs.goyo.data.backup.GoyoJson.format
    }

    /** The edited memo. Empty rows are dropped; the description is read back from its text. */
    fun toMemo(): Memo {
        fun pair(f: EditField) = MemoField.Pair(f.label.trim(), f.value.trim())
        fun blank(f: EditField) = f.label.isBlank() && f.value.isBlank()
        val fields = entries.mapNotNull { e ->
            when (e) {
                is EditEntry.Single -> if (blank(e.field)) null else pair(e.field)

                is EditEntry.Group -> {
                    val pairs = e.fields.filterNot(::blank).map(::pair)
                    if (e.name.isBlank() && pairs.isEmpty()) null else MemoField.Group(e.name.trim(), pairs)
                }
            }
        }
        return original.copy(
            title = title.trim().ifEmpty { original.title },
            fields = fields,
            description = MemoParser.description(description.text),
        )
    }
}

private const val CHECK_PREFIX = "- [ ] "

/** A checkbox line's marker, as [MemoParser.description] reads it; group 1 is the indent before it. */
private val CHECK = Regex("""^(\s*)[-*+]\s+\[[ xX]]\s?""")

private fun removed(offset: Int, from: Int, to: Int) = when {
    offset <= from -> offset
    offset >= to -> offset - (to - from)
    else -> from
}

private fun inserted(offset: Int, at: Int) = if (offset >= at) offset + CHECK_PREFIX.length else offset
