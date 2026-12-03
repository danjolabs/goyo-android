package com.danjolabs.goyo.feature.memos

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.danjolabs.goyo.data.Memo
import com.danjolabs.goyo.data.MemoField
import com.danjolabs.goyo.data.MemoLine
import com.danjolabs.goyo.data.MemoParser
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

/** A field being moved by long-press and drag. [target] is the group it would join on release. */
class FieldDrag(val field: EditField, val y: Float, val target: EditEntry.Group?)

/** What gets focus next, and where its caret goes. */
data class FocusTarget(val key: Long, val caret: Int = 0)

/** The memo editor's state: the title, the fields card and the description as rendered lines. */
@Stable
class MemoEditorState(memo: Memo) {
    private val original = memo
    var title by mutableStateOf(memo.title)
    val entries = mutableStateListOf<EditEntry>().also { list ->
        memo.fields.forEach { f ->
            list += when (f) {
                is MemoField.Pair -> EditEntry.Single(EditField(f.label, f.value))
                is MemoField.Group -> EditEntry.Group(f.name, f.pairs.map { EditField(it.label, it.value) })
            }
        }
    }
    val lines = mutableStateListOf<EditLine>().also { list ->
        memo.description.forEach { l ->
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
    var drag by mutableStateOf<FieldDrag?>(null)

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

    /** Moves [field] to the end of [group], or to the top level at [topIndex] when [group] is null. */
    fun move(field: EditField, group: EditEntry.Group?, topIndex: Int = entries.size) {
        val wasTop = entries.indexOfFirst { it is EditEntry.Single && it.field === field }
        remove(field)
        if (group != null) {
            group.fields += field
        } else {
            val at = if (wasTop in 0 until topIndex) topIndex - 1 else topIndex
            entries.add(at.coerceIn(0, entries.size), EditEntry.Single(field))
        }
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
