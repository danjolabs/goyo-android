package com.danjolabs.goyo.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.feature.inbox.manyStore
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import com.danjolabs.goyo.testing.shoot
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The + button on Inbox, Appointments and Memos: its row is in sight at any scroll position, and adds. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class NewButtonTest {
    @get:Rule val rule = createComposeRule()

    private fun add(store: GoyoStore, on: Destination, text: String, shot: String, fromTop: Boolean = false) {
        rule.setGoyo(store) { GoyoApp(store, start = on) }
        rule.onNode(hasSetTextAction()).assertDoesNotExist()
        if (fromTop) rule.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        rule.onNodeWithContentDescription("New").performClick()
        rule.onNode(hasSetTextAction()).assertIsDisplayed()
        rule.shoot(shot)
        rule.onNode(hasSetTextAction()).performTextInput(text)
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitForIdle()
        rule.onNodeWithText(text).assertIsDisplayed()
    }

    @Test fun inbox() {
        val store = canvasStore()
        add(store, Destination.Inbox, "Milk", "new-inbox")
        assertEquals("Milk", store.inbox.items.last().title)
    }

    @Test fun longInboxFromTheTop() {
        val store = manyStore(30)
        add(store, Destination.Inbox, "Milk", "new-inbox-long", fromTop = true)
        assertEquals("Milk", store.inbox.items.last().title)
    }

    @Test fun memos() {
        val store = canvasStore()
        add(store, Destination.Memos, "Shoe size", "new-memo")
        assertEquals("Shoe size", store.memos.items.last().title)
    }

    @Test fun longMemosFromTheTop() {
        val store = manyStore(4)
        repeat(15) { store.memos.addFromText("Memo ${it + 1}", "Line ${it + 1}") }
        add(store, Destination.Memos, "Shoe size", "new-memo-long", fromTop = true)
    }

    @Test fun appointments() {
        val store = canvasStore()
        add(store, Destination.Appointments, "세차", "new-category")
        assertEquals("세차", store.appointments.categories.last().name)
    }

    @Test fun firstCategory() {
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        add(store, Destination.Appointments, "세차", "new-category-first")
    }
}
