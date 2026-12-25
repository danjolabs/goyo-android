package com.danjolabs.goyo.data.memos

import com.danjolabs.goyo.lib.TITLE_MAX_LENGTH

/**
 * Parses inbox or pasted text into fields and a description, once. The result is what is stored.
 *
 * | Text | Becomes |
 * | --- | --- |
 * | `key: value` (also `- key: value`) | a field |
 * | `- group` followed by more-indented `- key: value` lines | a group with those fields; its name is kept |
 * | `- [ ] text` / `- [x] text` | a checkbox, unchecked / checked; indented (a tab or 2+ spaces) under another checkbox, one level down |
 * | any other line | text |
 * | a blank line | a gap |
 *
 * Fields keep their order. In the description, gaps next to each other become one, and gaps at its start or end
 * are dropped (they only separated lines that went to the fields).
 */
object MemoParser {
    data class Result(val fields: List<MemoField>, val description: List<MemoLine>)

    private val check = Regex("""^[-*+]\s+\[([ xX])]\s*(.*)$""")
    private val bullet = Regex("""^[-*+]\s+(.*)$""")

    /** A label of up to 40 characters with no colon in it, a colon (ASCII or full-width), a space, a value. */
    private val pair = Regex("""^([^:：]{1,40}?)\s*[:：]\s+(\S.*)$""")

    fun parse(text: String): Result {
        val lines = text.replace("\r\n", "\n").replace('\r', '\n').split('\n').map { it.trimEnd() }
        val fields = mutableListOf<MemoField>()
        val desc = mutableListOf<MemoLine>()
        var i = 0
        while (i < lines.size) {
            val raw = lines[i++]
            val line = raw.trimStart()
            val indent = raw.length - line.length
            if (line.isEmpty()) {
                desc += MemoLine.Gap
                continue
            }
            val ck = check.matchEntire(line)
            if (ck != null) {
                desc += MemoLine.Check(ck.groupValues[2].trim(), ck.groupValues[1] != " ", checkDepth(raw))
                continue
            }
            val item = bullet.matchEntire(line)?.groupValues?.get(1)?.trim()
            val asPair = pairOf(item ?: line)
            if (asPair != null) {
                fields += asPair
                continue
            }
            if (item != null && item.length in 1..TITLE_MAX_LENGTH) {
                // "- group": take the pairs indented under it.
                val members = mutableListOf<MemoField.Pair>()
                while (i < lines.size) {
                    val next = lines[i]
                    val nextLine = next.trimStart()
                    if (nextLine.isEmpty() || next.length - nextLine.length <= indent || check.matches(nextLine)) break
                    members += pairOf(bullet.matchEntire(nextLine)?.groupValues?.get(1)?.trim() ?: nextLine) ?: break
                    i++
                }
                if (members.isNotEmpty()) {
                    fields += MemoField.Group(item, members)
                    continue
                }
            }
            desc += MemoLine.Text(line)
        }
        return Result(fields, tidy(desc))
    }

    /**
     * A description's own text, as the editor holds it ([MemoText.description]): only checkboxes, text and gaps, so
     * a `key: value` line stays text. Lines are trimmed and gaps tidied as in [parse].
     */
    fun description(text: String): List<MemoLine> = tidy(
        text.replace("\r\n", "\n").replace('\r', '\n').split('\n').map { raw ->
            val line = raw.trim()
            val ck = check.matchEntire(line)
            when {
                line.isEmpty() -> MemoLine.Gap
                ck != null -> MemoLine.Check(ck.groupValues[2].trim(), ck.groupValues[1] != " ", checkDepth(raw))
                else -> MemoLine.Text(line)
            }
        },
    )

    /** 1 for a line indented by a tab or two or more spaces, else 0. */
    private fun checkDepth(raw: String): Int {
        val indent = raw.takeWhile { it == ' ' || it == '\t' }
        return if ('\t' in indent || indent.length >= 2) 1 else 0
    }

    private fun pairOf(s: String): MemoField.Pair? {
        val m = pair.matchEntire(s) ?: return null
        val label = m.groupValues[1].trim()
        return if (label.isEmpty()) null else MemoField.Pair(label, m.groupValues[2].trim())
    }

    /** One gap at most in a row, and none at the start or the end; a checkbox goes one level down only under another. */
    fun tidy(lines: List<MemoLine>): List<MemoLine> {
        val out = mutableListOf<MemoLine>()
        for (l in lines) {
            if (l == MemoLine.Gap && (out.isEmpty() || out.last() == MemoLine.Gap)) continue
            out += if (l is MemoLine.Check && l.depth > 0 && out.lastOrNull() !is MemoLine.Check) {
                l.copy(
                    depth = 0,
                )
            } else {
                l
            }
        }
        while (out.lastOrNull() == MemoLine.Gap) out.removeAt(out.lastIndex)
        return out
    }
}

/** A memo as plain text (Copy all). Written so that [MemoParser.parse] reads it back as the same memo. */
object MemoText {
    fun format(fields: List<MemoField>, description: List<MemoLine>): String = buildString {
        for (f in fields) {
            when (f) {
                is MemoField.Pair -> append(f.label).append(": ").append(f.value).append('\n')

                is MemoField.Group -> {
                    append("- ").append(f.name).append('\n')
                    f.pairs.forEach { append("  - ").append(it.label).append(": ").append(it.value).append('\n') }
                }
            }
        }
        if (fields.isNotEmpty() && description.isNotEmpty()) append('\n')
        append(description(description))
    }.trimEnd('\n')

    /** The description alone, one line per [MemoLine]: what the editor shows, read back by [MemoParser.description]. */
    fun description(lines: List<MemoLine>): String = lines.joinToString("\n") { d ->
        when (d) {
            is MemoLine.Text -> d.text
            is MemoLine.Check -> "  ".repeat(d.depth) + "- [" + (if (d.done) 'x' else ' ') + "] " + d.text
            MemoLine.Gap -> ""
        }
    }
}

private val CHECK = Regex("""^\s*[-*+]\s+\[([ xX])]\s?""")
private val BULLET = Regex("""^\s*[-*+]\s+""")

/** One line of memo text without its markdown markers. */
internal fun plain(line: String): String {
    CHECK.find(line)?.let { m ->
        return (if (m.groupValues[1] == " ") "☐ " else "☒ ") + line.substring(m.range.last + 1)
    }
    return line.replaceFirst(BULLET, "")
}
