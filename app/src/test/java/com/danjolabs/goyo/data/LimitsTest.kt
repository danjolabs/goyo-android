package com.danjolabs.goyo.data

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.danjolabs.goyo.data.model.MEMO_TEXT_MAX_LENGTH
import com.danjolabs.goyo.data.model.MemoField
import com.danjolabs.goyo.data.model.limitEdit
import com.danjolabs.goyo.feature.memos.EditEntry
import com.danjolabs.goyo.feature.memos.MemoEditorState
import org.junit.Assert.assertEquals
import org.junit.Test

class LimitsTest {
    @Test fun whatFitsIsLeftAlone() {
        assertEquals("abc", limitEdit("ab", "abc", 3))
        assertEquals("", limitEdit("abc", "", 3))
    }

    @Test fun onlyTheInsertedTextIsCut() {
        assertEquals("abcd", limitEdit("abcd", "abXcd", 4))
        assertEquals("abXYcd", limitEdit("abcd", "abXYZcd", 6))
        assertEquals("abc", limitEdit("", "abcdef", 3))
    }

    @Test fun replacingASelectionUsesItsRoom() {
        assertEquals("aXYd", limitEdit("abcd", "aXYZd", 4))
    }

    @Test fun textAlreadyTooLongCanShrinkButNotGrow() {
        assertEquals("abcde", limitEdit("abcdef", "abcde", 3))
        assertEquals("abcdeX", limitEdit("abcdef", "abcdeX", 3))
        assertEquals("abcdef", limitEdit("abcdef", "abcdefg", 3))
    }

    @Test fun anEmojiIsNeverSplit() {
        assertEquals("ab", limitEdit("ab", "ab\uD83D\uDE00", 3))
        assertEquals("ab\uD83D\uDE00", limitEdit("ab", "ab\uD83D\uDE00", 4))
    }

    @Test fun repeatedCharactersKeepTheLength() {
        assertEquals("aaaa", limitEdit("aaaa", "aaaaa", 4))
    }

    @Test fun aPasteIntoAFullMemoKeepsWhatFollowsTheCaret() {
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        val state = MemoEditorState(store.memos.draft("Long", "start end"))
        val pasted = "x".repeat(MEMO_TEXT_MAX_LENGTH)
        state.description = TextFieldValue("start end", TextRange(6))
        state.onDescriptionChange(TextFieldValue("start " + pasted + "end", TextRange(6 + pasted.length)))
        assertEquals(MEMO_TEXT_MAX_LENGTH, state.description.text.length)
        assertEquals("xend", state.description.text.takeLast(4))
        assertEquals(TextRange(MEMO_TEXT_MAX_LENGTH - 3), state.description.selection)
    }

    @Test fun aMemosFieldsShareOneLimit() {
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        val memo = store.memos.draft("Fields", "").copy(fields = listOf(MemoField.Pair("aa", "b".repeat(9_000)), MemoField.Pair("cc", "dd")))
        val state = MemoEditorState(memo)
        val last = (state.entries.last() as EditEntry.Single).field
        assertEquals(996, state.fieldRoom(last.value))
    }

    @Test fun anInboxBodyThatFitsMakesAMemoThatFits() {
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        val memo = store.memos.draft("Long", "- " + "g".repeat(300) + "\n  - a: b")
        assertEquals("a name too long for a group stays text", 0, memo.fields.count { it is MemoField.Group })
    }
}
