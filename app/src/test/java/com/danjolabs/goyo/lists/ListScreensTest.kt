package com.danjolabs.goyo.lists

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import com.danjolabs.goyo.app.GoyoApp
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.screenshot.PHONE
import com.danjolabs.goyo.screenshot.canvasStore
import com.danjolabs.goyo.screenshot.setGoyo
import com.danjolabs.goyo.ui.components.NewItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The swipe Inbox and Memos share, and the New button on the list screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class ListScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val store = canvasStore()

    private fun app(start: Destination) = rule.setGoyo(store) { GoyoApp(store, start) }

    private fun memoId(title: String) = store.memos.items.single { it.title == title }.id

    @Test fun memoSwipeLeftDeletesWithUndo() {
        app(Destination.Memos)
        val id = memoId("Gift ideas")
        rule.onNodeWithText("Gift ideas").performTouchInput { swipeLeft() }
        rule.onNodeWithText("Deleted “Gift ideas”").assertExists()
        assertNull(store.memos.get(id))
        rule.onNodeWithText("Undo").performClick()
        assertEquals("Gift ideas", store.memos.get(id)?.title)
    }

    @Test fun memoSwipeRightEdits() {
        app(Destination.Memos)
        rule.onNodeWithText("Gift ideas").performTouchInput { swipeRight() }
        rule.onNodeWithText("Save").assertExists()
        rule.onNodeWithText("Add memo").assertDoesNotExist()
    }

    @Test fun memoSwipeIsOffWhileSelecting() {
        app(Destination.Memos)
        rule.onNodeWithText("Gift ideas").performTouchInput { longClick() }
        rule.onNodeWithText("1 selected").assertExists()
        rule.onNodeWithText("Gift ideas").performTouchInput { swipeLeft() }
        rule.onNodeWithText("Deleted “Gift ideas”").assertDoesNotExist()
        rule.onNodeWithText("1 selected").assertExists()
    }

    @Test fun inboxSwipeLeftDeletes() {
        app(Destination.Inbox)
        rule.onNodeWithText("Wi-Fi password at the studio").performTouchInput { swipeLeft() }
        rule.onNodeWithText("Undo").assertExists()
        assertEquals(3, store.inbox.count)
    }

    @Test fun fanOnInbox() = fansOutAndFolds(Destination.Inbox)
    @Test fun fanOnTasks() = fansOutAndFolds(Destination.Tasks)
    @Test fun fanOnAppointments() = fansOutAndFolds(Destination.Appointments)
    @Test fun fanOnMemos() = fansOutAndFolds(Destination.Memos)

    /** A long press fans out the four New buttons; Back folds them. */
    private fun fansOutAndFolds(start: Destination) {
        app(start)
        NewItem.entries.forEach { rule.onNodeWithContentDescription(it.label).assertDoesNotExist() }
        rule.onNodeWithContentDescription("New").performTouchInput { longClick() }
        NewItem.entries.forEach { rule.onNodeWithContentDescription(it.label).assertIsDisplayed() }
        // The fan's buttons do nothing yet; the fan stays.
        rule.onNodeWithContentDescription("New task").performClick()
        rule.onNodeWithContentDescription("New memo").assertIsDisplayed()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        NewItem.entries.forEach { rule.onNodeWithContentDescription(it.label).assertDoesNotExist() }
        rule.onNodeWithContentDescription("New").assertIsDisplayed()
    }

    @Test fun newButtonHidesWhileSelecting() {
        app(Destination.Inbox)
        rule.onNodeWithContentDescription("New").assertIsDisplayed()
        rule.onNodeWithText("Wi-Fi password at the studio").performTouchInput { longClick() }
        rule.onNodeWithText("1 selected").assertExists()
        rule.onNodeWithContentDescription("New").assertDoesNotExist()
    }

    @Test fun theLastRowScrollsClearOfTheNewButton() {
        app(Destination.Memos)
        val last = (store.memos.pinned + store.memos.others).last().title
        rule.onNode(hasScrollAction()).performScrollToNode(hasText(last))
        rule.onNode(hasScrollAction()).performTouchInput { swipeUp() }
        val row = rule.onNodeWithText(last).getUnclippedBoundsInRoot()
        val fab = rule.onNodeWithContentDescription("New").getUnclippedBoundsInRoot()
        assertTrue("${row.bottom} > ${fab.top}", row.bottom <= fab.top)
    }

    @Test fun newButtonHidesWhileTypingInTheAddRow() {
        app(Destination.Memos)
        rule.onNodeWithText("Add memo").performClick()
        rule.onNodeWithContentDescription("New").assertDoesNotExist()
    }
}
