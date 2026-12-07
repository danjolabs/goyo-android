package com.danjolabs.goyo.shell

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import com.danjolabs.goyo.inbox.manyStore
import com.danjolabs.goyo.screenshot.PHONE
import com.danjolabs.goyo.screenshot.setGoyo
import com.danjolabs.goyo.screenshot.shoot
import com.danjolabs.goyo.ui.GoyoApp
import com.danjolabs.goyo.ui.components.Destination
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** "+ Add …" follows a short list and sticks above the nav when the list is longer than the screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class StickyAddRowTest {
    @get:Rule val rule = createComposeRule()

    @Test fun inboxAddRowSticksWhenScrolledUp() {
        val store = manyStore(30)
        rule.setGoyo(store) { GoyoApp(store, start = Destination.Inbox) }
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        rule.onNodeWithText("Add item").assertIsDisplayed()
        rule.shoot("sticky-add-inbox")
    }

    @Test fun memoAddRowSticksOnALongList() {
        val store = manyStore(4)
        repeat(15) { store.memos.addFromText("Memo ${it + 1}", "Line ${it + 1}") }
        rule.setGoyo(store) { GoyoApp(store, start = Destination.Memos) }
        rule.onNodeWithText("Add memo").assertIsDisplayed()
        rule.shoot("sticky-add-memos")
    }
}
