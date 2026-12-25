package com.danjolabs.goyo.feature.tasks

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.setGoyo
import com.danjolabs.goyo.testing.shoot
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The selected subtask's Rename and Delete, and completing a subtask in a sequence. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class SubtaskEditTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val store = GoyoStore.empty(GoyoStore.CanvasClock)
    private val task = store.tasks.add("Trip", deadline = null).id
    private val steps = listOf("Book", "Pack", "Leave").map { store.tasks.addSubtask(task, it).id }

    private fun shown() = store.tasks.get(task)!!.tree.map { g -> g.map { it.title } }
    private fun done() = store.tasks.get(task)!!.subtasks.filter { it.done }.map { it.title }
    private fun field() = rule.onNode(hasSetTextAction())

    @Before fun open() {
        store.tasks.setLayout(task, listOf(steps))
        rule.setGoyo(store) { TasksScreen(initialTaskId = task) }
    }

    private fun rename(title: String) {
        rule.onNodeWithText(title).performClick()
        rule.onNodeWithContentDescription("Rename subtask").performClick()
    }

    @Test fun enterSavesTheNewTitle() {
        rule.onNodeWithContentDescription("Rename subtask").assertDoesNotExist()
        rule.onNodeWithText("Pack").performClick()
        rule.shoot("subtask-selected")
        rule.onNodeWithContentDescription("Rename subtask").performClick()
        rule.shoot("subtask-rename")
        // Typed at the end of the old title.
        field().performTextInput(" bags")
        field().performImeAction()
        field().assertDoesNotExist()
        assertEquals(listOf(listOf("Book", "Pack bags", "Leave")), shown())
    }

    @Test fun aTapElsewhereSavesAndDoesNothingElse() {
        rename("Pack")
        field().performTextReplacement("Pack bags")
        rule.onNodeWithText("Leave").performClick()
        field().assertDoesNotExist()
        assertEquals(listOf(listOf("Book", "Pack bags", "Leave")), shown())
        rule.onNodeWithText("Pack bags").assertIsDisplayed()
        rule.onNodeWithContentDescription("Rename subtask").assertIsDisplayed()
    }

    @Test fun theHeaderSavesToo() {
        rename("Pack")
        field().performTextReplacement("Pack bags")
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(listOf(listOf("Book", "Pack bags", "Leave")), shown())
    }

    @Test fun backAndAnEmptyTitleKeepTheOldOne() {
        rename("Pack")
        field().performTextReplacement("Something else")
        rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
        field().assertDoesNotExist()
        rule.onNodeWithContentDescription("Rename subtask").performClick()
        field().performTextReplacement(" ")
        field().performImeAction()
        assertEquals(listOf(listOf("Book", "Pack", "Leave")), shown())
    }

    @Test fun deletingLeavesTheRestInSequenceAndUndoPutsItBack() {
        rule.onNodeWithText("Pack").performClick()
        rule.onNodeWithContentDescription("Delete subtask").performClick()
        assertEquals(listOf(listOf("Book", "Leave")), shown())
        rule.onNodeWithText("Pack").assertDoesNotExist()
        rule.shoot("subtask-deleted")
        store.tasks.renameSubtask(task, steps[0], "Book the train")
        rule.onNodeWithText("Undo").performClick()
        assertEquals(listOf(listOf("Book the train", "Pack", "Leave")), shown())
    }

    @Test fun completingOneCompletesThoseBeforeIt() {
        store.tasks.addSubtask(task, "Alone")
        store.tasks.toggleSubtask(task, steps[1])
        assertEquals(listOf("Book", "Pack"), done())
        store.tasks.toggleSubtask(task, steps[0])
        assertEquals(listOf("Pack"), done())
        val undo = store.tasks.toggleSubtask(task, steps[2])
        assertEquals(listOf("Book", "Pack", "Leave"), done())
        undo()
        assertEquals(listOf("Pack"), done())
    }
}
