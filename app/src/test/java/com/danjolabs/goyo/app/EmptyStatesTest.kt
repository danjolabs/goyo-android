package com.danjolabs.goyo.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.setGoyo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A first run: every list says it's empty instead of showing only "+ Add …". */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class EmptyStatesTest {
    @get:Rule val rule = createComposeRule()
    private val store = GoyoStore.empty(GoyoStore.CanvasClock)

    @Test fun inbox() = shows(Destination.Inbox, "Nothing to triage")

    @Test fun memos() = shows(Destination.Memos, "No memos yet")

    @Test fun appointments() = shows(Destination.Appointments, "No appointments yet")

    /** Tasks and Appointments have bars over the list, and Inbox and Memos don't. */
    @Test fun `the message is at the same height on every page`() {
        var page by mutableStateOf(Destination.Inbox)
        rule.setGoyo(store) { key(page) { GoyoApp(store, page) } }
        val tops = listOf(
            Destination.Inbox to "Nothing to triage",
            Destination.Tasks to "No tasks in Open",
            Destination.Appointments to "No appointments yet",
            Destination.Memos to "No memos yet",
        ).map { (d, text) ->
            page = d
            rule.waitForIdle()
            rule.onNodeWithText(text).getUnclippedBoundsInRoot().top.value
        }
        tops.forEach { assertEquals("$tops", tops.first(), it, 1f) }
    }

    @Test fun `the add button under the message starts the first item`() {
        shows(Destination.Inbox, "Nothing to triage")
        val message = rule.onNodeWithText("Nothing to triage").getUnclippedBoundsInRoot()
        assertTrue(rule.onNodeWithText("Add item").getUnclippedBoundsInRoot().top >= message.bottom)
        rule.onNodeWithText("Add item").performClick()
        rule.onNodeWithText("Nothing to triage").assertDoesNotExist()
        rule.onNode(hasSetTextAction()).performTextInput("Milk")
        rule.onNode(hasSetTextAction()).performImeAction()
        assertEquals(listOf("Milk"), store.inbox.items.map { it.title })
    }

    private fun shows(d: Destination, text: String) {
        rule.setGoyo(store) { GoyoApp(store, d) }
        rule.onNodeWithText(text).assertExists()
    }
}
