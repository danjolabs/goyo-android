package com.danjolabs.goyo.data

import com.danjolabs.goyo.data.model.Positions
import com.danjolabs.goyo.data.model.sampleId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PositionsTest {
    private fun assertBetween(a: String?, b: String?) {
        val m = Positions.between(a, b)
        assertTrue("$a < $m", a == null || a < m)
        assertTrue("$m < $b", b == null || m < b)
        assertTrue("$m ends in 0", !m.endsWith('0'))
    }

    @Test fun betweenIsStrictlyBetween() {
        assertBetween(null, null)
        assertBetween(null, "V")
        assertBetween("V", null)
        assertBetween("V", "W")
        assertBetween("V", "V1")
        assertBetween("Vz", "W")
        assertBetween(null, "1")
        assertBetween(null, "01")
        assertBetween("zz", null)
    }

    @Test fun appendingStaysShort() {
        val keys = Positions.sequence(500)
        assertEquals(keys.sorted(), keys)
        assertEquals(keys.size, keys.toSet().size)
        assertTrue(keys.last().length <= 9)
    }

    @Test fun randomInsertsKeepOrder() {
        val rnd = Random(7)
        val list = mutableListOf<String>()
        repeat(2000) {
            val i = rnd.nextInt(list.size + 1)
            val p = Positions.at(list, i)!!
            list.add(i, p)
        }
        assertEquals(list.sorted(), list)
        assertEquals(list.size, list.toSet().size)
    }

    @Test fun equalNeighboursNeedFreshPositions() {
        assertNull(Positions.at(listOf("V", "V"), 1))
    }

    @Test fun aTaskMoveRewritesOnlyThatTask() {
        val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
        val before = store.tasks.items.associate { it.id to it.position }
        store.tasks.reorder(sampleId(105), sampleId(101))
        val changed = store.tasks.items.filter { before[it.id] != it.position }.map { it.id }
        assertEquals(listOf(sampleId(105)), changed)
        assertEquals(sampleId(105), store.tasks.items.minBy { it.position }.id)
    }

    @Test fun pinningGoesLastAmongPinnedAndUnpinningFirstAmongTheRest() {
        val memos = GoyoStore.withSamples(GoyoStore.CanvasClock).memos
        memos.togglePin(sampleId(205))
        assertEquals(listOf(201, 202, 205).map(::sampleId), memos.pinned.map { it.id })
        memos.togglePin(sampleId(201))
        assertEquals(sampleId(201), memos.others.first().id)
        assertEquals(listOf(202, 205).map(::sampleId), memos.pinned.map { it.id })
    }

    @Test fun pinnedMemosReorderAmongThemselves() {
        val memos = GoyoStore.withSamples(GoyoStore.CanvasClock).memos
        memos.reorder(sampleId(202), sampleId(201))
        assertEquals(listOf(202, 201).map(::sampleId), memos.pinned.map { it.id })
    }
}
