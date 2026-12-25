package com.danjolabs.goyo.feature.tasks

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.danjolabs.goyo.feature.tasks.logic.TaskTab
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import com.danjolabs.goyo.ui.components.Toaster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Done section under a tab's not-done tasks, and the row + opens between the two. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class TaskDoneSectionTest {
    @get:Rule val rule = createComposeRule()
    private val store = canvasStore()

    private fun top(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot().top
    private fun scrollTo(text: String) =
        rule.onAllNodes(hasScrollToIndexAction()).onLast().performScrollToNode(hasText(text))

    @Test fun addRowIsBetweenTheOpenTasksAndTheDoneOnes() {
        rule.setGoyo(store) { TasksScreen() }
        rule.onNode(hasSetTextAction()).assertDoesNotExist()
        rule.onNodeWithContentDescription("New task").performClick()
        rule.onNodeWithContentDescription("New task").assertDoesNotExist()
        val row = rule.onNode(hasSetTextAction()).getUnclippedBoundsInRoot().top
        assertTrue(row > top("Reorganise the photo library"))
        assertTrue(top("Done") > row)
        assertTrue(top("Send the wedding RSVP") > top("Done"))
        rule.onNodeWithText("Nov 30th").assertIsDisplayed()
    }

    @Test fun theNewRowIsInSightWhereverTheListIsScrolled() {
        repeat(20) { store.tasks.setCompleted(store.tasks.add("Done $it", deadline = null).id, true) }
        repeat(20) { store.tasks.add("More $it", deadline = null) }
        rule.setGoyo(store) { TasksScreen() }
        listOf("Fix the bike's back brake", "Done 19", "Send the wedding RSVP").forEach {
            scrollTo(it)
            rule.onNodeWithContentDescription("New task").performClick()
            rule.onNode(hasSetTextAction()).assertIsDisplayed()
            rule.onNodeWithText("Cancel").performClick()
            rule.onNode(hasSetTextAction()).assertDoesNotExist()
        }
    }

    @Test fun theCircleReopensWithUndo() {
        val toaster = Toaster()
        rule.setGoyo(store, toaster = toaster) { TasksScreen() }
        rule.onNodeWithContentDescription("Mark as not done").performClick()
        rule.runOnIdle {
            assertNull(store.tasks.get(sampleId(124))!!.completedAt)
            assertEquals("Reopened “Send the wedding RSVP”", toaster.current!!.text)
            toaster.current!!.onAction!!()
            assertNotNull(store.tasks.get(sampleId(124))!!.completedAt)
        }
    }

    @Test fun longPressSelectsADoneRowAndSelectAllTakesTheWholeTab() {
        rule.setGoyo(store) { TasksScreen() }
        rule.onNodeWithText("Send the wedding RSVP").performTouchInput { longClick() }
        rule.waitForIdle()
        rule.onNodeWithText("1 selected").assertIsDisplayed()
        rule.onNodeWithContentDescription("Select all").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("6 selected").assertIsDisplayed()
    }

    @Test fun completingTheFirstRowDoesNotScrollToTheDoneSection() {
        repeat(20) { store.tasks.add("More $it", deadline = null) }
        rule.setGoyo(store) { TasksScreen() }
        rule.onAllNodesWithContentDescription("Complete").onFirst().performClick()
        rule.waitForIdle()
        assertNotNull(store.tasks.get(sampleId(101))!!.completedAt)
        rule.onNodeWithText("Set up the new NAS").assertIsDisplayed()
    }

    @Test fun aTaskAddedAboveALongDoneSectionIsInSight() {
        store.tasks.items.removeAll { it.completedAt == null && it.deadline == null && !it.archived }
        repeat(20) { store.tasks.setCompleted(store.tasks.add("Done $it", deadline = null).id, true) }
        rule.setGoyo(store) { TasksScreen() }
        rule.onNodeWithContentDescription("New task").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("Water the plants")
        rule.onNodeWithText("Add").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Water the plants").assertIsDisplayed()
    }

    @Test fun completingABacklogTaskPutsItInDue() {
        rule.setGoyo(store) { TasksScreen(initialTab = TaskTab.Backlog) }
        rule.onAllNodesWithContentDescription("Complete").onFirst().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Return the library books").assertDoesNotExist()
        rule.onNodeWithText("Due").performClick()
        rule.waitForIdle()
        scrollTo("Return the library books")
        rule.onNodeWithText("Return the library books").assertIsDisplayed()
    }
}
