package com.danjolabs.goyo.feature.memos

import com.danjolabs.goyo.data.memos.Memo
import com.danjolabs.goyo.data.memos.MemoField
import com.danjolabs.goyo.feature.memos.logic.DropAt
import com.danjolabs.goyo.feature.memos.logic.EditEntry
import com.danjolabs.goyo.feature.memos.logic.MemoEditorState
import com.danjolabs.goyo.lib.sampleId
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class MemoEditorDragTest {
    // A, then group G (x, y), then B.
    private val memo = Memo(
        sampleId(1),
        "Test",
        fields = listOf(
            MemoField.Pair("A", "1"),
            MemoField.Group("G", listOf(MemoField.Pair("x", "2"), MemoField.Pair("y", "3"))),
            MemoField.Pair("B", "4"),
        ),
        description = emptyList(),
        createdAt = java.time.ZonedDateTime.parse("2026-12-01T09:00+09:00[Asia/Seoul]"),
        lastUsedAt = LocalDateTime.of(2026, 12, 3, 10, 0).atZone(java.time.ZoneId.of("Asia/Seoul")),
    )
    private val state = MemoEditorState(memo)
    private val group get() = state.entries.filterIsInstance<EditEntry.Group>().single()
    private fun single(label: String) =
        state.entries.filterIsInstance<EditEntry.Single>().first { it.field.label == label }.field
    private fun inGroup(label: String) = group.fields.first { it.label == label }

    /** The layout as text: "A [G: x y] B". */
    private fun shape(): String = state.entries.joinToString(" ") { e ->
        when (e) {
            is EditEntry.Single -> e.field.label
            is EditEntry.Group -> "[${e.name}:" + e.fields.joinToString("") { " " + it.label } + "]"
        }
    }

    @Test fun aFieldMovesOutOfAGroup() {
        state.move(inGroup("x"), DropAt.Top(0))
        assertEquals("x A [G: y] B", shape())
        state.move(inGroup("y"), DropAt.Top(3))
        assertEquals("x A [G:] y B", shape())
    }

    @Test fun aFieldMovesIntoAGroupAtAnyPosition() {
        state.move(single("A"), DropAt.InGroup(group, 1))
        assertEquals("[G: x A y] B", shape())
        state.move(single("B"), DropAt.InGroup(group, 0))
        assertEquals("[G: B x A y]", shape())
    }

    @Test fun reorderInsideAGroup() {
        state.move(inGroup("x"), DropAt.InGroup(group, 2))
        assertEquals("A [G: y x] B", shape())
    }

    @Test fun topLevelReorder() {
        state.move(single("A"), DropAt.Top(3))
        assertEquals("[G: x y] B A", shape())
    }

    @Test fun droppingOnAddGroupMakesANewGroup() {
        state.move(inGroup("x"), DropAt.NewGroup)
        val groups = state.entries.filterIsInstance<EditEntry.Group>()
        assertEquals(2, groups.size)
        assertEquals(listOf("x"), groups.last().fields.map { it.label })
        assertEquals(groups.last().key, state.focusTarget?.key) // its name gets focus
    }

    @Test fun aGroupMovesWithItsFields() {
        state.move(group, DropAt.Top(0))
        assertEquals("[G: x y] A B", shape())
        state.move(group, DropAt.Top(3))
        assertEquals("A B [G: x y]", shape())
    }

    @Test fun droppingInPlaceChangesNothing() {
        state.move(single("A"), DropAt.Top(1))
        state.move(inGroup("x"), DropAt.InGroup(group, 1))
        state.move(group, DropAt.Top(2))
        assertEquals("A [G: x y] B", shape())
    }

    @Test fun dropAtFollowsTheRowsInOrder() {
        // Rows 40 tall from 0: A, G, x, y, add-to-G, B; then "+ Add group" at 240..288.
        val ids = state.dropRows(forGroup = false).map { it.id }
        val spans = ids.withIndex().associate { (i, id) -> id to (i * 40f)..(i * 40f + 40f) }
        val addGroup = 240f..288f
        fun at(y: Float, forGroup: Boolean = false) = state.dropAt(y, forGroup, { spans[it] }, addGroup)
        assertEquals(DropAt.Top(0), at(10f)) // top half of A
        assertEquals(DropAt.Top(1), at(30f)) // bottom half of A: before G
        assertEquals(DropAt.InGroup(group, 0), at(70f)) // bottom half of G's name row
        assertEquals(DropAt.InGroup(group, 2), at(170f)) // top half of "+ Add field to G"
        assertEquals(DropAt.Top(2), at(190f)) // bottom half of it: out of the group, before B
        assertEquals(DropAt.Top(3), at(230f)) // bottom half of B: the end
        assertEquals(DropAt.NewGroup, at(260f))
        // A group only lands between top-level entries.
        assertEquals(DropAt.Top(2), at(130f, forGroup = true))
        assertEquals(DropAt.Top(3), at(260f, forGroup = true))
    }
}
