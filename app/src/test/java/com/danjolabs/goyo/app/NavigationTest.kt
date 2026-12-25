package com.danjolabs.goyo.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.danjolabs.goyo.feature.search.logic.Search
import com.danjolabs.goyo.feature.search.logic.SearchStore
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The top bar's ☰ and search, the drawer's items, and multi-select Delete with one Undo. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class NavigationTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val store = canvasStore()

    private fun app(start: Destination) = rule.setGoyo(store) { GoyoApp(store, start) }

    @Test fun searchFindsInTheScreenStoreFirstThenEverywhere() {
        app(Destination.Memos)
        rule.onNodeWithContentDescription("Search").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("passport")
        rule.onNodeWithText("Packing list").assertExists()
        rule.onNodeWithText("Renew passport").assertDoesNotExist()
        rule.onNodeWithText("Search everywhere for “passport”").performClick()
        rule.onNodeWithText("Renew passport").performClick()
        // The task's tree opens in Tasks.
        rule.onNodeWithText("Take a passport photo").assertExists()
    }

    @Test fun searchModel() {
        assertEquals(listOf("Bank account"), Search.find(store, "shinhan", SearchStore.Memos).map { it.title })
        assertTrue(Search.find(store, "  ", SearchStore.Memos).isEmpty())
        // A subtask match shows the subtask under the task.
        assertEquals("Pay the fee", Search.find(store, "fee", SearchStore.Tasks).single().body)
        // Everywhere keeps the spec's store order: Memos, Plans, Tasks, Inbox.
        store.tasks.addFromText("Call the dentist back")
        assertEquals(listOf(SearchStore.Tasks, SearchStore.Inbox), Search.everywhere(store, "dentist").map { it.first })
    }

    @Test fun drawerAreaFiltersTasksAndTrashOpens() {
        app(Destination.Tasks)
        rule.onNodeWithContentDescription("Open menu").performClick()
        rule.onAllNodesWithText("Work").onLast().performClick() // the drawer draws over the chips
        assertEquals(sampleId(2), store.areaFilter)
        rule.onNodeWithText("Fix the bike's back brake").assertDoesNotExist()
        rule.onNodeWithText("Clean up the shared drive").assertExists()
        rule.onNodeWithContentDescription("Open menu").performClick()
        rule.onAllNodesWithText("All").onLast().performClick()
        assertNull(store.areaFilter)
        rule.onNodeWithContentDescription("Open menu").performClick()
        rule.onNodeWithText("Trash").performClick()
        rule.onNodeWithText("Nothing in the trash").assertExists()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Clean up the shared drive").assertExists()
    }

    @Test fun whereYouAreSurvivesRecreation() {
        val restoration = androidx.compose.ui.test.junit4.StateRestorationTester(rule)
        restoration.setContent {
            com.danjolabs.goyo.ui.theme.GoyoTheme { com.danjolabs.goyo.app.GoyoApp(store, Destination.Memos) }
        }
        rule.onNodeWithContentDescription("Open menu").performClick()
        rule.onNodeWithText("Settings").performClick()
        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("Export JSON").assertExists()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Packing list").assertExists() // still Memos, not Today
    }

    @Test fun settingsFromTheDrawerFoot() {
        app(Destination.Inbox)
        rule.onNodeWithContentDescription("Open menu").performClick()
        rule.onNodeWithText("Settings").performClick()
        rule.onNodeWithText("Export JSON").assertExists()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithContentDescription("New").assertExists()
    }

    @Test fun multiSelectDeleteHasOneUndo() {
        app(Destination.Tasks)
        rule.onNodeWithText("Set up the new NAS").performTouchInput { longClick() }
        rule.onNodeWithText("1 selected").assertExists()
        rule.onNodeWithText("Plan Minji's birthday").performClick()
        rule.onNodeWithText("2 selected").assertExists()
        rule.onNodeWithContentDescription("New task").assertDoesNotExist()
        rule.onNodeWithText("Delete").performClick()
        rule.onNodeWithText("Deleted 2 tasks and 10 subtasks").assertExists()
        assertNull(store.tasks.get(sampleId(102)))
        rule.onNodeWithText("Undo").performClick()
        assertEquals(listOf(101, 102, 103).map(::sampleId), store.tasks.items.take(3).map { it.id })
    }

    @Test fun selectingAndLeavingWithClose() {
        app(Destination.Memos)
        rule.onNodeWithText("Gift ideas").performTouchInput { longClick() }
        rule.onNodeWithText("1 selected").assertExists()
        rule.onNodeWithContentDescription("Leave selection").performClick()
        rule.onNodeWithContentDescription("New").assertExists()
    }
}
