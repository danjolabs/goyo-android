package com.danjolabs.goyo.app

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.danjolabs.goyo.feature.search.SearchScreen
import com.danjolabs.goyo.feature.settings.SettingsScreen
import com.danjolabs.goyo.feature.tasks.TasksScreen
import com.danjolabs.goyo.navigation.AppNavigator
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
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

    @Test fun sectionLabelsAreHeadings() {
        rule.setGoyo(store) { SettingsScreen(onBack = {}) }
        rule.onNodeWithText("Appearance").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test fun theMenuIsAPaneAndHidesTheScreenBehindIt() {
        store.memos.items.take(3).forEach { store.memos.delete(it.id) }
        touchExploration(true)
        rule.setGoyo(store) { GoyoApp(store, Destination.Memos) }
        rule.onNodeWithContentDescription("Open menu").performClick()
        rule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Menu")).assertExists()
        rule.onNodeWithContentDescription("Trash, 3 items").assertIsFocused()
        rule.onNodeWithText("3", useUnmergedTree = true).assertExists()
        rule.onNodeWithContentDescription("Open menu").assertDoesNotExist()
        rule.onNodeWithContentDescription("Close menu").performClick()
        rule.onNodeWithContentDescription("Open menu").assertExists()
    }

    @Test fun theMenuTakesNoFocusUnderTouch() {
        rule.setGoyo(store) {
            GoyoApp(store, Destination.Memos, AppNavigator(Destination.Memos).apply { drawerOpen = true })
        }
        rule.onNodeWithText("Trash").assertIsNotFocused()
    }

    @Test fun oneItemInTheTrash() {
        store.memos.delete(store.memos.items.first().id)
        rule.setGoyo(store) {
            GoyoApp(store, Destination.Memos, AppNavigator(Destination.Memos).apply { drawerOpen = true })
        }
        rule.onNodeWithContentDescription("Trash, 1 item").assertExists()
    }

    @Test fun themeSaysItsChoiceAndOpensAList() {
        rule.setGoyo(store) { SettingsScreen(onBack = {}) }
        rule.onNodeWithText("Theme")
            .assert(hasText("System"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList))
            .performClick()
        val choice = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        rule.onNode(hasText("System") and choice).assertIsSelected()
        rule.onNode(hasText("Dark") and choice).assertIsNotSelected()
    }

    @Test fun searchSaysHowManyResultsThereAre() {
        rule.setGoyo(store) { SearchScreen(Destination.Memos, onClose = {}) }
        val status = rule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        status.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        rule.onNode(hasSetTextAction()).performTextInput("passport")
        status.assertContentDescriptionEquals("1 result")
        // Compose keeps what another node covers from screen readers, although a test still finds it.
        val node = status.fetchSemanticsNode()
        val heard = (node.root as ViewRootForTest).view.accessibilityNodeProvider.createAccessibilityNodeInfo(node.id)
        assertEquals("1 result", heard?.contentDescription)
        rule.onNode(hasSetTextAction()).performTextInput("qqq")
        status.assertContentDescriptionEquals("No results")
        rule.onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test fun aButtonsNameIsNotAlsoItsHint() {
        var page by mutableStateOf(Destination.Inbox)
        rule.setGoyo(store) { key(page) { GoyoApp(store, page) } }
        Destination.entries.forEach {
            page = it
            rule.onAllNodes(readsItsNameTwice).assertCountEquals(0)
        }
    }

    private val readsItsNameTwice = SemanticsMatcher("has its content description as its click label") { node ->
        val hint = node.config.getOrNull(SemanticsActions.OnClick)?.label
        hint != null && hint in node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }
    }

    private fun touchExploration(on: Boolean) {
        val manager = ApplicationProvider.getApplicationContext<Context>()
            .getSystemService(AccessibilityManager::class.java)
        shadowOf(manager).setTouchExplorationEnabled(on)
    }
}
