package com.danjolabs.goyo.feature.tasks

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.danjolabs.goyo.data.model.sampleId
import com.danjolabs.goyo.screenshot.PHONE
import com.danjolabs.goyo.screenshot.canvasStore
import com.danjolabs.goyo.screenshot.setGoyo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A task's page: its persona, deadline, description and subtask count, and the edit screen behind its Edit. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class TaskPageTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val store = canvasStore()

    private fun back() = rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
    private fun edit() = rule.onNode(hasContentDescription("Edit") and hasClickAction()).performClick()
    private fun fields() = rule.onAllNodes(hasSetTextAction())

    @Test fun thePageShowsMetaRowsDescriptionAndProgress() {
        rule.setGoyo(store) { TasksScreen(initialTaskId = PASSPORT) } // Renew passport: due in 8 days, 2 of 5 done
        rule.onNode(hasText("Persona") and hasText("Personal") and hasClickAction()).assertExists()
        rule.onNode(hasText("Deadline") and hasText("Fri 11 Dec") and hasText("in 8 days") and hasClickAction()).assertExists()
        rule.onNodeWithText("The old one runs out in March.", substring = true).assertExists()
        rule.onNodeWithText("2 of 5 done").assertExists()
        rule.onNodeWithText("2/5", substring = true).assertDoesNotExist()
    }

    @Test fun anItemMovedFromTheInboxShowsItsBodyAsTheDescription() {
        val body = store.inbox.get(sampleId(1))!!.body
        store.inbox.moveToTask(sampleId(1), "Call the dentist", sampleId(1), null)
        val task = store.tasks.items.last()
        rule.setGoyo(store) { TasksScreen(initialTaskId = task.id) }
        rule.onNodeWithText(body).assertExists()
    }

    @Test fun editSavesTheTitleAndDescription() {
        rule.setGoyo(store) { TasksScreen(initialTaskId = sampleId(101)) } // Fix the bike's back brake: no description
        edit()
        rule.onNodeWithText("Save").assertIsNotEnabled()
        fields()[0].performTextReplacement("Fix both brakes")
        fields()[1].performTextReplacement("Pads are in the garage")
        rule.onNodeWithText("Save").assertIsEnabled().performClick()

        rule.onNode(hasContentDescription("Edit") and hasClickAction()).assertExists()
        rule.onNodeWithText("Fix both brakes").assertExists()
        rule.onNodeWithText("Pads are in the garage").assertExists()
        assertEquals("Pads are in the garage", store.tasks.get(sampleId(101))!!.description)
    }

    @Test fun saveNeedsATitle() {
        rule.setGoyo(store) { TasksScreen(initialTaskId = sampleId(101)) }
        edit()
        fields()[0].performTextReplacement(" ")
        rule.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test fun backWithChangesAsksBeforeDiscarding() {
        rule.setGoyo(store) { TasksScreen(initialTaskId = PASSPORT) }
        edit()
        fields()[1].performTextReplacement("Something else")
        back()
        rule.onNodeWithText("Discard changes?").assertExists()
        rule.onNodeWithText("Discard").performClick()
        rule.onNodeWithText("The old one runs out in March.", substring = true).assertExists()
        assertEquals("Renew passport", store.tasks.get(PASSPORT)!!.title)
    }

    @Test fun backWithoutChangesLeavesTheEditorThenThePage() {
        rule.setGoyo(store) { TasksScreen(initialTaskId = PASSPORT) }
        edit()
        back()
        rule.onNodeWithText("2 of 5 done").assertExists()
        back()
        rule.onNodeWithText("2 of 5 done").assertDoesNotExist()
    }

    private companion object {
        val PASSPORT = sampleId(116)
    }
}
