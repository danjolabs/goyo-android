package com.danjolabs.goyo.feature.tasks

import com.danjolabs.goyo.data.model.sampleId
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.danjolabs.goyo.screenshot.PHONE
import com.danjolabs.goyo.screenshot.canvasStore
import com.danjolabs.goyo.screenshot.setGoyo
import com.danjolabs.goyo.ui.components.Toaster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalTime

/** The task page's Deadline row sets, changes and clears the deadline day and the due time. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class TaskDueEditTest {
    @get:Rule val rule = createComposeRule()
    private val store = canvasStore()
    private val toaster = Toaster()

    private fun deadline(value: String) = rule.onNode(hasText("Deadline") and hasText(value) and hasClickAction())

    @Test fun setDateAndTimeThenClearTheDate() {
        rule.setGoyo(store, toaster = toaster) { TasksScreen(initialTaskId = sampleId(101)) } // Fix the bike's back brake: no deadline
        deadline("No deadline").performClick()
        rule.onNodeWithText("Pick a date…").performClick()
        rule.onNodeWithText("December 15", substring = true).performClick()
        rule.onNodeWithText("OK").performClick()
        deadline("Tue 15 Dec").assertExists()

        deadline("Tue 15 Dec").performClick()
        rule.onNodeWithText("Due time…").performClick()
        rule.onNodeWithText("OK").performClick() // the picker starts at 17:00
        deadline("Tue 15 Dec · 17:00").assertExists()
        assertEquals("Due by 17:00", toaster.current?.text)
        assertEquals(LocalTime.of(17, 0), store.tasks.get(sampleId(101))!!.dueTime)

        deadline("Tue 15 Dec · 17:00").performClick()
        rule.onNode(hasText("No deadline") and !hasText("Deadline")).performClick()
        deadline("No deadline").assertExists()
        assertNull(store.tasks.get(sampleId(101))!!.deadline)
        assertNull(store.tasks.get(sampleId(101))!!.dueTime)
        deadline("No deadline").performClick()
        rule.onNodeWithText("Due time…").assertDoesNotExist()
    }

    @Test fun noTimeClearsOnlyTheTime() {
        rule.setGoyo(store, toaster = toaster) { TasksScreen(initialTaskId = sampleId(113)) } // Send invoice to Acme: today 17:00
        deadline("Thu 3 Dec · 17:00").performClick()
        rule.onNodeWithText("Due time…").performClick()
        rule.onNodeWithText("No time").performClick()
        deadline("Thu 3 Dec").assertExists()
        assertEquals("Due time cleared", toaster.current?.text)
        assertNull(store.tasks.get(sampleId(113))!!.dueTime)
        rule.runOnIdle { toaster.current!!.onAction!!.invoke() }
        deadline("Thu 3 Dec · 17:00").assertExists()
    }
}
