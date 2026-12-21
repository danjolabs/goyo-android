package com.danjolabs.goyo.feature.tasks

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.danjolabs.goyo.data.model.sampleId
import com.danjolabs.goyo.screenshot.PHONE
import com.danjolabs.goyo.screenshot.canvasStore
import com.danjolabs.goyo.screenshot.setGoyo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The tree screen has a single view: its subtasks, with no Tree/Gantt switch. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class TaskTreeViewsTest {
    @get:Rule val rule = createComposeRule()

    @Test fun treeIsTheOnlyView() {
        rule.setGoyo(canvasStore()) { TasksScreen(initialTaskId = sampleId(101)) }
        rule.onNodeWithText("Add subtask").assertExists()
        rule.onNodeWithText("Tree").assertDoesNotExist()
        rule.onNodeWithText("Gantt", substring = true).assertDoesNotExist()
    }
}
