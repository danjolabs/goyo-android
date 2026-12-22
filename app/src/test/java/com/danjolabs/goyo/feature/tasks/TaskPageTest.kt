package com.danjolabs.goyo.feature.tasks

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.danjolabs.goyo.data.model.sampleId
import com.danjolabs.goyo.screenshot.PHONE
import com.danjolabs.goyo.screenshot.canvasStore
import com.danjolabs.goyo.screenshot.setGoyo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A task's page: its persona, deadline, description and subtask count. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class TaskPageTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val store = canvasStore()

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

    private companion object {
        val PASSPORT = sampleId(116)
    }
}
