package com.danjolabs.goyo.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import com.danjolabs.goyo.feature.tasks.TasksScreen
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What TalkBack hears: headings, chips that say whether they're on, and checkboxes that say whether they're checked. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class AccessibilityTest {
    @get:Rule val rule = createComposeRule()
    private val store = canvasStore()

    @Test fun titlesChipsAndChecks() {
        rule.setGoyo(store) { TasksScreen() }
        rule.onNodeWithText("Tasks").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        rule.onNodeWithText("All").assertIsSelected()
        rule.onAllNodesWithText("Work").onFirst().assertIsNotSelected() // the chip; rows name it too
        rule.onAllNodes(
            SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off),
        ).onFirst().assertExists()
    }
}
