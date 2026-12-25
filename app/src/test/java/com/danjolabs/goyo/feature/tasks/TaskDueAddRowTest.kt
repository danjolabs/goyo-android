package com.danjolabs.goyo.feature.tasks

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.danjolabs.goyo.feature.tasks.logic.TaskTab
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Due's + opens a row after the not-done tasks, and adds a task due today. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class TaskDueAddRowTest {
    @get:Rule val rule = createComposeRule()
    private val store = canvasStore()

    @Test fun addRowComesAfterTheLastDay() {
        rule.setGoyo(store) { TasksScreen(initialTab = TaskTab.Due) }
        rule.onNodeWithContentDescription("New task due today").performClick()
        val add = rule.onNode(hasSetTextAction()).getUnclippedBoundsInRoot()
        val lastToday = rule.onNodeWithText("Quarterly report draft").getUnclippedBoundsInRoot()
        val tomorrow = rule.onNodeWithText("Book the car service").getUnclippedBoundsInRoot()
        assertTrue(add.top > lastToday.bottom)
        assertTrue(add.top > tomorrow.bottom)
    }

    @Test fun addsATaskDueToday() {
        rule.setGoyo(store) { TasksScreen(initialTab = TaskTab.Due) }
        rule.onNodeWithContentDescription("New task due today").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("Water the plants")
        rule.onNodeWithText("Add").performClick()
        val t = store.tasks.items.last()
        assertEquals("Water the plants", t.title)
        assertEquals(store.today(), t.deadline)
    }
}
