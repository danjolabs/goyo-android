package com.danjolabs.goyo.feature.tasks

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.danjolabs.goyo.feature.tasks.logic.TaskTab
import com.danjolabs.goyo.navigation.AppNavigator
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.LocalAppNavigator
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.setGoyo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The tab row's Archived icon, and long press on each tab. */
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

    @Test fun textTabsAreOpenDueAndBacklog() {
        rule.setGoyo { TasksScreen() }
        val lefts = listOf("Open", "Due", "Backlog").map { rule.onNodeWithText(it).getUnclippedBoundsInRoot().left }
        assertEquals(lefts.sorted(), lefts)
        rule.onNodeWithText("Backlog").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Backlog").assertIsSelected()
        rule.onNodeWithText("3 days late").assertIsDisplayed()
        rule.onNodeWithContentDescription("New task", substring = true).assertDoesNotExist()
    }

    @Test fun swipingPastBacklogReachesArchived() {
        rule.setGoyo { TasksScreen(initialTab = TaskTab.Backlog) }
        rule.onNodeWithText("Return the library books").performTouchInput { swipeLeft() }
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

    @Test fun longPressSelectsOnOpen() {
        rule.setGoyo { TasksScreen() }
        rule.onNodeWithText("Fix the bike's back brake").performTouchInput { longClick() }
        rule.waitForIdle()
        rule.onNodeWithText("1 selected").assertIsDisplayed()
    }

    @Test fun longPressSelectsOnDue() {
        rule.setGoyo { TasksScreen(initialTab = TaskTab.Due) }
        rule.onNodeWithText("Send invoice to Acme").performTouchInput { longClick() }
        rule.waitForIdle()
        rule.onNodeWithText("1 selected").assertIsDisplayed()
    }

    @Test fun longPressSelectsOnArchived() {
        rule.setGoyo { TasksScreen(initialTab = TaskTab.Archived) }
        rule.onNodeWithText("Kitchen renovation quotes").performTouchInput { longClick() }
        rule.waitForIdle()
        rule.onNodeWithText("1 selected").assertIsDisplayed()
    }
}
