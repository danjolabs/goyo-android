package com.danjolabs.goyo.feature.tasks

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import com.danjolabs.goyo.ui.components.Toaster
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The task page's Deadline row sets, changes and clears the deadline day and the due time. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class TaskDueEditTest {
    @get:Rule val rule = createComposeRule()
    private val store = canvasStore()
    private val toaster = Toaster()

    private fun deadline(value: String) = rule.onNode(hasText("Deadline") and hasText(value) and hasClickAction())

    @Test fun setDateAndTimeThenClearTheDate() {
        rule.setGoyo(store, toaster = toaster) {
            TasksScreen(initialTaskId = sampleId(101))
        } // Fix the bike's back brake: no deadline
        deadline("No deadline").performClick()
        rule.onNodeWithText("Pick a date…").performClick()
        rule.onNodeWithText("December 15", substring = true).performClick()
        rule.onNodeWithText("OK").performClick()
        deadline("Dec 15th (Tue)").assertExists()

        deadline("Dec 15th (Tue)").performClick()
        rule.onNodeWithText("Due time…").performClick()
        rule.onNodeWithText("OK").performClick() // the picker starts at 17:00
        deadline("Dec 15th (Tue) · 17:00").assertExists()
        assertEquals("Due by 17:00", toaster.current?.text)
        assertEquals(LocalTime.of(17, 0), store.tasks.get(sampleId(101))!!.dueTime)

        deadline("Dec 15th (Tue) · 17:00").performClick()
        rule.onNode(hasText("No deadline") and !hasText("Deadline")).performClick()
        deadline("No deadline").assertExists()
        assertNull(store.tasks.get(sampleId(101))!!.deadline)
        assertNull(store.tasks.get(sampleId(101))!!.dueTime)
        deadline("No deadline").performClick()
        rule.onNodeWithText("Due time…").assertDoesNotExist()
    }

    @Test fun noTimeClearsOnlyTheTime() {
        rule.setGoyo(store, toaster = toaster) {
            TasksScreen(initialTaskId = sampleId(113))
        } // Send invoice to Acme: today 17:00
        deadline("Dec 3rd (Thu) · 17:00").performClick()
        rule.onNodeWithText("Due time…").performClick()
        rule.onNodeWithText("No time").performClick()
        deadline("Dec 3rd (Thu)").assertExists()
        assertEquals("Due time cleared", toaster.current?.text)
        assertNull(store.tasks.get(sampleId(113))!!.dueTime)
        rule.runOnIdle { toaster.current!!.onAction!!.invoke() }
        deadline("Dec 3rd (Thu) · 17:00").assertExists()
    }
}
