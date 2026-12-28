package com.danjolabs.goyo.feature.inbox

import com.danjolabs.goyo.app.GoyoApp
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.WindowsWithoutRule
import com.danjolabs.goyo.testing.canvasStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The item page → Move to → Memo → Undo. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class MoveToMemoTest {
    @Test fun theFormMovesTheItemAndUndoBringsItBack() {
        val store = canvasStore()
        val windows = WindowsWithoutRule(store) { GoyoApp(store, start = Destination.Inbox) }
        windows.click("Wi-Fi password at the studio")
        windows.click("Move to…")
        windows.click("Memo")
        // The form opens on the item; Move is off without a title and parses the text.
        windows.type("Wi-Fi password at the studio", " ")
        assertFalse(windows.enabled("Move"))
        windows.type(" ", "Studio Wi-Fi")
        windows.type(store.inbox.get(sampleId(3))!!.body, "Network: studio-5G\nAsk for the guest one")
        windows.click("Move")
        val memo = store.memos.items.last()
        assertEquals("Studio Wi-Fi", memo.title)
        assertEquals(1, memo.fields.size)
        assertEquals(3, store.inbox.count)
        assertTrue(windows.shows("Moved to Memos"))
        windows.click("Undo")
        assertEquals(4, store.inbox.count)
        assertFalse(store.memos.items.any { it.id == memo.id })
    }
}
