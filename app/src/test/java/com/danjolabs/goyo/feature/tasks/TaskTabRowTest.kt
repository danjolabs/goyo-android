package com.danjolabs.goyo.feature.tasks

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.danjolabs.goyo.navigation.AppNavigator
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.LocalAppNavigator
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.screenshot.PHONE
import com.danjolabs.goyo.screenshot.setGoyo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The tab row's Archived icon. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class TaskTabRowTest {
    @get:Rule val rule = createComposeRule()

    @Test fun archivedIconShowsTheArchivedList() {
        rule.setGoyo { TasksScreen() }
        rule.onNodeWithContentDescription("Archived").assertIsNotSelected().performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Archived").assertIsSelected()
        rule.onNodeWithText("Open").assertIsNotSelected()
        rule.onNodeWithText("Kitchen renovation quotes").assertIsDisplayed()
    }

    @Test fun swipingPastDoneReachesArchived() {
        rule.setGoyo { TasksScreen(initialTab = TaskTab.Done) }
        rule.onNodeWithText("Buy bus card").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Archived").assertIsSelected()
    }

    @Test fun archivedRequestLandsOnArchived() {
        val nav = AppNavigator(Destination.Tasks).apply { request = OpenRequest.ArchivedTasks }
        rule.setGoyo { CompositionLocalProvider(LocalAppNavigator provides nav) { TasksScreen() } }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Archived").assertIsSelected()
        rule.onNodeWithText("Kitchen renovation quotes").assertIsDisplayed()
    }
}
