package com.danjolabs.goyo.ui

import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.ui.components.Toaster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Deletes add up in one toast while its Undo is there. */
class ToasterTest {
    private val toaster = Toaster()
    private val store = canvasStore()
    private fun titles(store: GoyoStore) = store.inbox.items.map { it.title }

    private fun deleteFirst(n: Int = 1) {
        val ids = store.inbox.items.take(n).map { it.id }
        toaster.deleted("Deleted $n", n, store.inbox.deleteAll(ids))
    }

    @Test fun undoBringsBackAllOfThem() {
        val before = titles(store)
        deleteFirst()
        assertEquals("Deleted 1", toaster.current!!.text)
        deleteFirst(2)
        assertEquals("3 deleted", toaster.current!!.text)
        assertEquals(before.drop(3), titles(store))
        toaster.current!!.onAction!!()
        assertEquals(before, titles(store))
    }

    @Test fun onlyDeletesAddUp() {
        deleteFirst()
        toaster.show("Exported")
        assertEquals("Exported", toaster.current!!.text)
        deleteFirst()
        assertEquals("Deleted 1", toaster.current!!.text)
    }

    @Test fun aToastThatWentIsNotCounted() {
        val before = titles(store)
        deleteFirst()
        toaster.dismiss()
        assertNull(toaster.current)
        deleteFirst()
        assertEquals("Deleted 1", toaster.current!!.text)
        toaster.current!!.onAction!!()
        assertEquals(before.drop(1), titles(store))
    }
}
