package com.danjolabs.goyo.data.model

/*
 * The longest texts, in UTF-16 units. The server turns down anything longer, so the inputs stop here. Text that is
 * longer already is kept: it can be edited, but not grow.
 */

/** Titles are 1–255 characters. */
const val TITLE_MAX_LENGTH = 255
const val AREA_NAME_MAX_LENGTH = 60
const val TASK_DESCRIPTION_MAX_LENGTH = 1_000
const val VISIT_NOTE_MAX_LENGTH = 1_000
const val INBOX_BODY_MAX_LENGTH = 10_000

/** A memo's description, and separately all its fields together. As long as an inbox body, so any item fits. */
const val MEMO_TEXT_MAX_LENGTH = 10_000

/**
 * [new], an edit of [old], with only what was typed or pasted cut to make the whole fit in [max] characters. Text
 * after the caret is never pushed out.
 */
fun limitEdit(old: String, new: String, max: Int): String {
    if (new.length <= max || new.length <= old.length) return new
    val before = old.commonPrefixWith(new).length
    val after = old.substring(before).commonSuffixWith(new.substring(before)).length
    var end = before + maxOf(max, old.length) - before - after
    // Never half an emoji.
    if (end > before && new[end - 1].isHighSurrogate()) end--
    return new.substring(0, end) + new.substring(new.length - after)
}
