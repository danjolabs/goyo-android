package com.danjolabs.goyo.feature.tasks

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.danjolabs.goyo.lib.TASK_DESCRIPTION_MAX_LENGTH
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class TaskEditLimitTest {
    @get:Rule val rule = createComposeRule()

    private val task = canvasStore().tasks.items.first()
    private var saved: String? = null

    private fun edit(description: String) = rule.setGoyo {
        TaskEditScreen(task.copy(note = description), onSave = { _, d -> saved = d }, onCancel = {})
    }

    @Test fun aDescriptionStopsAtTheLimitAndSaysSo() {
        edit("Notes")
        rule.onNode(
            hasSetTextAction() and androidx.compose.ui.test.hasText("Notes"),
        ).performTextReplacement("x".repeat(1_500))
        rule.onNodeWithText("That's the most that fits: 1,000 characters").assertExists()
        rule.onNodeWithText("Save").performClick()
        assertEquals(TASK_DESCRIPTION_MAX_LENGTH, saved!!.length)
    }

    @Test fun aDescriptionThatWasTooLongIsKeptWhole() {
        edit("y".repeat(1_500))
        rule.onNodeWithText("1,500 characters, and 1,000 fit").assertExists()
        rule.onNode(
            hasSetTextAction() and androidx.compose.ui.test.hasText("y".repeat(1_500)),
        ).performTextReplacement("y".repeat(1_400))
        rule.onNodeWithText("Save").performClick()
        assertEquals(1_400, saved!!.length)
    }
}
