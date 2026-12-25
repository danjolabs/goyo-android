package com.danjolabs.goyo.feature.tasks

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The state tabs follow a sideways swipe of the list. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class TaskTabSwipeTest {
    @get:Rule val rule = createComposeRule()

    @Test fun swipeMovesBetweenTabs() {
        rule.setGoyo(canvasStore()) { TasksScreen() }
        rule.onNodeWithText("Add task").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        rule.onNodeWithText("Due").assertIsSelected()
        rule.onNodeWithText("Add task due today").assertIsDisplayed()
        rule.onNodeWithText("Add task due today").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        rule.onNodeWithText("Backlog").assertIsSelected()
        rule.onNodeWithText("Return the library books").performTouchInput { swipeRight() }
        rule.waitForIdle()
        rule.onNodeWithText("Due").assertIsSelected()
        rule.onNodeWithText("Add task due today").performTouchInput { swipeRight() }
        rule.waitForIdle()
        rule.onNodeWithText("Open").assertIsSelected()
    }
}
