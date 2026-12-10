package com.danjolabs.goyo.feature.memos

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.danjolabs.goyo.data.model.Memo
import com.danjolabs.goyo.data.model.MemoField
import com.danjolabs.goyo.data.model.MemoLine
import com.danjolabs.goyo.data.model.MemoParser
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

/** A description line in the editor. An empty text line is a gap. */
@Stable
class EditLine(text: String, check: Boolean = false, done: Boolean = false) {
    val key = keys.incrementAndGet()
    var value by mutableStateOf(TextFieldValue(text))
    var check by mutableStateOf(check)
    var done by mutableStateOf(done)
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

/** The memo editor's state: the title, the fields card and the description as rendered lines. */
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
    val lines = mutableStateListOf<EditLine>().also { list ->
        draft.description.forEach { l ->
            list += when (l) {
                is MemoLine.Text -> EditLine(l.text)
                is MemoLine.Check -> EditLine(l.text, check = true, done = l.done)
                MemoLine.Gap -> EditLine("")
            }
        }
        if (list.isEmpty()) list += EditLine("")
    }

    /** The description line the caret is in, for the ☑ tool; null while the caret is elsewhere. */
    var focusedLine by mutableStateOf<Long?>(null)
    var focusTarget by mutableStateOf<FocusTarget?>(null)
    var drag by mutableStateOf<EditDrag?>(null)

    val checkOn: Boolean get() = lines.firstOrNull { it.key == focusedLine }?.check == true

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

    /** The ☑ tool: the current line becomes a checkbox line, or back to text. */
    fun toggleCheckLine() {
        val l = lines.firstOrNull { it.key == focusedLine } ?: return
        l.check = !l.check
        if (!l.check) l.done = false
        focusTarget = FocusTarget(l.key, l.value.selection.end)
    }

    /** Typing in a line. A newline splits it; the new line keeps the checkbox, unless the line was an empty one. */
    fun onLineChange(line: EditLine, value: TextFieldValue) {
        val text = value.text
        val nl = text.indexOf('\n')
        if (nl < 0) {
            line.value = value
            return
        }
        val before = text.substring(0, nl)
        val after = text.substring(nl + 1).replace("\n", " ")
        if (line.check && before.isEmpty() && after.isEmpty()) {
            line.check = false
            line.done = false
            line.value = TextFieldValue("")
            return
        }
        line.value = TextFieldValue(before, TextRange(before.length))
        val next = EditLine(after, check = line.check)
        lines.add(lines.indexOf(line) + 1, next)
        focusTarget = FocusTarget(next.key, 0)
    }

    /** Backspace at the start of a line: a checkbox turns back into text; text joins the line above. */
    fun onBackspaceAtStart(line: EditLine): Boolean {
        if (line.check) {
            line.check = false
            line.done = false
            return true
        }
        val i = lines.indexOf(line)
        if (i <= 0) return false
        val prev = lines[i - 1]
        val join = prev.value.text.length
        prev.value = TextFieldValue(prev.value.text + line.value.text, TextRange(join))
        lines.removeAt(i)
        focusTarget = FocusTarget(prev.key, join)
        return true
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
        val Saver: androidx.compose.runtime.saveable.Saver<MemoEditorState, Any> = androidx.compose.runtime.saveable.listSaver(
            save = { listOf(Json.encodeToString(Memo.serializer(), it.original), Json.encodeToString(Memo.serializer(), it.toMemo())) },
            restore = { MemoEditorState(Json.decodeFromString(Memo.serializer(), it[0]), Json.decodeFromString(Memo.serializer(), it[1])) },
        )
        private val Json get() = com.danjolabs.goyo.data.GoyoPersistence.JSON
    }

    /** The edited memo. Empty rows are dropped; an empty text line is a gap. */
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
        val description = MemoParser.tidy(
            lines.map { l ->
                val t = l.value.text.trim()
                when {
                    l.check -> MemoLine.Check(t, l.done)
                    t.isEmpty() -> MemoLine.Gap
                    else -> MemoLine.Text(t)
                }
            },
        )
        return original.copy(title = title.trim().ifEmpty { original.title }, fields = fields, description = description)
    }
}
