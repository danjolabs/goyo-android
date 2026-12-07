package com.danjolabs.goyo.today

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import com.danjolabs.goyo.screenshot.PHONE
import com.danjolabs.goyo.screenshot.setGoyo
import com.danjolabs.goyo.ui.GoyoApp
import com.danjolabs.goyo.ui.components.Destination
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Picking a day, ↶, the carousel toggle, the month pull-down, and opening a task or an inbox item. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class TodayBehaviourTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val store = TodayScreenshots.todayStore()

    private fun app() = rule.setGoyo(store) { GoyoApp(store, Destination.Today) }

    @Test fun pickingADaySwitchesTheScreenAndBackToTodayReturns() {
        app()
        rule.onNodeWithText("December 3rd").assertExists()
        rule.onNodeWithContentDescription("Back to today").assertDoesNotExist()
        rule.onNodeWithContentDescription("Fri 4 Dec").performClick()
        rule.onNodeWithText("December 4th").assertExists()
        rule.onNodeWithContentDescription("Fri 4 Dec").assertIsSelected()
        rule.onNodeWithContentDescription("Tasks, 3").assertExists() // Call the bank, Book the car service, Pick up dry cleaning
        rule.onNodeWithText("Overdue").assertDoesNotExist()
        rule.onNodeWithContentDescription("Back to today").performClick()
        rule.onNodeWithText("December 3rd").assertExists()
        rule.onNodeWithText("Overdue").assertExists()
        rule.onNodeWithContentDescription("Back to today").assertDoesNotExist()
    }

    @Test fun theToggleHidesAndShowsTheCarousel() {
        app()
        rule.onNodeWithText("Overdue").assertExists()
        rule.onNodeWithContentDescription("Hide Tasks · Inbox").performClick()
        rule.onNodeWithText("Overdue").assertDoesNotExist()
        rule.onNodeWithContentDescription("Show Tasks · Inbox").performClick()
        rule.onNodeWithText("Overdue").assertExists()
    }

    @Test fun pullingDownOpensTheMonthAndPickingADayClosesIt() {
        app()
        rule.onNodeWithContentDescription("Thu 17 Dec").assertDoesNotExist()
        rule.onNodeWithContentDescription("Pull down for the month").performTouchInput { swipeDown(startY = top, endY = top + 600f) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Push up for the week").assertExists()
        rule.onNodeWithContentDescription("Thu 17 Dec").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("December 17th").assertExists()
        rule.onNodeWithContentDescription("Pull down for the month").assertExists()
        rule.onNodeWithContentDescription("Thu 3 Dec, today").assertDoesNotExist()
    }

    @Test fun pushingUpClosesTheMonth() {
        app()
        rule.onNodeWithContentDescription("Pull down for the month").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Push up for the week").performTouchInput { swipeUp(startY = bottom, endY = bottom - 600f) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Pull down for the month").assertExists()
    }

    @Test fun tappingATaskOpensItsTree() {
        app()
        rule.onNodeWithText("Return the library books").performClick()
        rule.waitForIdle()
        // Tasks is open on the tree: the list's add row is gone and the task's title shows as the page.
        rule.onNodeWithText("Add task").assertDoesNotExist()
        rule.onNodeWithText("Return the library books").assertExists()
    }

    @Test fun swipingToInboxAndTappingAnItemOpensItsPage() {
        app()
        rule.onNodeWithText("Return the library books").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Inbox, 4").assertIsSelected()
        rule.onNodeWithText("Groceries").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Eggs, tofu, green onion, rice").assertExists()
    }
}
