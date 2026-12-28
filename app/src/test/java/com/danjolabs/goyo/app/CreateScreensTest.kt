package com.danjolabs.goyo.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.NewItem
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import com.danjolabs.goyo.testing.shoot
import com.danjolabs.goyo.ui.theme.GoyoTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The create screens a long press on + opens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class CreateScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val store = canvasStore()

    private fun fields() = rule.onAllNodes(hasSetTextAction())
    private fun back() = rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }

    private fun choose(kind: NewItem) {
        rule.onNodeWithContentDescription("New").performTouchInput { longClick() }
        rule.onNode(hasText(kind.label) and hasClickAction()).performClick()
    }

    private fun create(kind: NewItem, heading: String) {
        rule.setGoyo(store) { GoyoApp(store, start = Destination.Appointments) }
        choose(kind)
        rule.onNodeWithText(heading).assertIsDisplayed()
        rule.onNodeWithText("Save").assertIsNotEnabled()
        fields()[0].assertIsFocused()
        rule.shoot("create-${kind.name.lowercase()}")
        fields()[0].performTextInput("Water the plants")
        rule.onNodeWithText("Save").assertIsEnabled().performClick()
        rule.onNodeWithText(heading).assertDoesNotExist()
        rule.onNodeWithText("Water the plants").assertIsDisplayed()
    }

    @Test fun inboxItem() {
        create(NewItem.InboxItem, "New inbox item")
        assertEquals("Water the plants", store.inbox.items.last().title)
    }

    @Test fun task() {
        create(NewItem.Task, "New task")
        assertEquals("Water the plants", store.tasks.items.last().title)
        rule.onNodeWithText("Add subtask").assertIsDisplayed()
    }

    @Test fun memo() {
        create(NewItem.Memo, "New memo")
        assertEquals("Water the plants", store.memos.others.last().title)
    }

    @Test fun aTaskGoesToTheAreaTheListsAreFilteredTo() {
        val area = store.areas.items.last()
        store.areaFilter = area.id
        create(NewItem.Task, "New task")
        assertEquals(area.id, store.tasks.items.last().areaId)
    }

    @Test fun aTaskGetsAnAreaADeadlineAndATime() {
        val area = store.areas.items.last()
        rule.setGoyo(store) { GoyoApp(store, start = Destination.Memos) }
        choose(NewItem.Task)
        fields()[0].performTextInput("Water the plants")
        rule.onNodeWithText("Area").performClick()
        rule.onNodeWithText(area.name).performClick()
        rule.onNodeWithText("Deadline").performClick()
        rule.onNodeWithText("Tomorrow").performClick()
        rule.shoot("create-task-filled")
        rule.onNodeWithText("Save").performClick()
        val task = store.tasks.items.last()
        assertEquals(area.id, task.areaId)
        assertEquals(store.today().plusDays(1), task.deadline)
    }

    @Test fun aPickedDeadlineIsAskedAboutAndSurvivesRotation() {
        val tester = StateRestorationTester(rule)
        tester.setContent { GoyoTheme { GoyoApp(store, start = Destination.Memos) } }
        choose(NewItem.Task)
        rule.onNodeWithText("Deadline").performClick()
        rule.onNodeWithText("Tomorrow").performClick()
        tester.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("Tomorrow").assertIsDisplayed()
        back()
        rule.onNodeWithText("Discard changes?").assertIsDisplayed()
    }

    @Test fun backLeavesAnEmptyOneAndAsksAboutATypedOne() {
        val tasks = store.tasks.items.size
        rule.setGoyo(store) { GoyoApp(store, start = Destination.Memos) }
        choose(NewItem.Task)
        back()
        rule.onNodeWithText("Gift ideas").assertIsDisplayed()
        rule.onNodeWithText(NewItem.Task.label).assertDoesNotExist()
        choose(NewItem.Task)
        fields()[0].performTextInput("Water the plants")
        back()
        rule.onNodeWithText("Discard changes?").assertIsDisplayed()
        rule.onNodeWithText("Discard").performClick()
        rule.onNodeWithText("Gift ideas").assertIsDisplayed()
        assertEquals(tasks, store.tasks.items.size)
        choose(NewItem.Task)
        rule.onNodeWithText("Water the plants").assertDoesNotExist()
    }

    @Test fun theDraftSurvivesRotation() {
        val tester = StateRestorationTester(rule)
        tester.setContent { GoyoTheme { GoyoApp(store, start = Destination.Memos) } }
        choose(NewItem.Memo)
        fields()[0].performTextInput("Water the plants")
        tester.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("New memo").assertIsDisplayed()
        rule.onNodeWithText("Water the plants").assertIsDisplayed()
    }
}
