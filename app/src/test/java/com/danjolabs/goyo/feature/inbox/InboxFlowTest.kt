package com.danjolabs.goyo.feature.inbox

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.danjolabs.goyo.app.GoyoApp
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The list → item page → edit screen loop. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class InboxFlowTest {
    @get:Rule val rule = createComposeRule()

    private val store = canvasStore()

    private fun open(title: String = "Wi-Fi password at the studio") {
        rule.setGoyo(store) { GoyoApp(store, start = Destination.Inbox) }
        rule.onNodeWithText(title).performClick()
    }

    @Test fun tapOpensThePageAtThatItem() {
        open()
        // Oldest first: Groceries, Wi-Fi, Busan, dentist.
        rule.onNodeWithText("2 of 4").assertExists()
        rule.onNodeWithText("Captured Mon, 14:02").assertExists()
        rule.onNodeWithContentDescription("Next").performClick()
        rule.onNodeWithText("3 of 4").assertExists()
        rule.onNodeWithContentDescription("Next").performClick()
        rule.onNodeWithText("4 of 4").assertExists()
        rule.onNodeWithContentDescription("Next").assertIsNotEnabled()
    }

    @Test fun deleteShowsTheNextItemThenThePreviousThenCloses() {
        open("Busan trip in spring? Check the cherry blossom forecast first")
        rule.onNodeWithContentDescription("Delete").performClick()
        rule.onNodeWithText("3 of 3").assertExists()
        rule.onNodeWithText("Call the dentist about Friday").assertExists()
        rule.onNodeWithText("Deleted “Busan trip in spring? Check the cherry blossom forecast first”").assertExists()
        rule.onNodeWithContentDescription("Delete").performClick() // the last one: previous shows
        rule.onNodeWithText("2 of 2").assertExists()
        // Moved away from under the page (the Move to form does this; Robolectric can't idle with a text field in
        // a dialog window, so the store moves it): the previous item shows.
        rule.runOnIdle {
            val last = store.inbox.items.last()
            store.inbox.moveToTask(last.id, last.title, store.areas.default.id, null)
        }
        rule.onNodeWithText("1 of 1").assertExists()
        rule.onNodeWithContentDescription("Delete").performClick()
        // Empty: back on the list.
        rule.onNodeWithContentDescription("New").assertExists()
        assertEquals(0, store.inbox.count)
    }

    @Test fun moveMenuTargets() {
        open()
        rule.onNodeWithContentDescription("Move to…").performClick()
        rule.onNodeWithText("Memo").performClick()
        // The memo editor opens on the item; Save moves it.
        rule.onNodeWithText("Save").performClick()
        rule.onNodeWithText("Moved to Memos").assertExists()
        assertEquals("Wi-Fi password at the studio", store.memos.items.last().title)
        rule.onNodeWithText("Undo").performClick()
        assertEquals(4, store.inbox.count)
    }

    @Test fun editFromThePageSavesAndReturnsToThePage() {
        open()
        rule.onNodeWithContentDescription("Edit").performClick()
        rule.onNodeWithText("Edit").assertExists()
        rule.onAllNodes(hasSetTextAction())[0].performTextReplacement("Studio Wi-Fi")
        rule.onNodeWithText("Save").performClick()
        rule.onNodeWithText("2 of 4").assertExists()
        rule.onNodeWithText("Studio Wi-Fi").assertExists()
        assertEquals("Studio Wi-Fi", store.inbox.get(sampleId(3))!!.title)
    }

    @Test fun backFromThePageReturnsToTheList() {
        open()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithContentDescription("New").assertExists()
    }

    @Test fun rowMenuEditOpensTheEditScreenAndCancelReturnsToTheList() {
        rule.setGoyo(store) { GoyoApp(store, start = Destination.Inbox) }
        rule.onNodeWithText("Groceries").assertExists()
        rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("More"))[3].performClick()
        rule.onNodeWithText("Edit").performClick()
        rule.onNodeWithText("Cancel").performClick()
        rule.onNodeWithContentDescription("New").assertExists()
    }
}
