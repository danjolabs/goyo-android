package com.danjolabs.goyo.feature.appointments

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.danjolabs.goyo.data.appointments.GroupView
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import com.danjolabs.goyo.ui.components.Toaster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class AppointmentsBehaviourTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val store = canvasStore()
    private val toaster = Toaster()

    private fun back() = rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }

    @Test fun openGroupSwitchViewAndBack() {
        rule.setGoyo(store, toaster = toaster) { AppointmentsScreen() }
        rule.onNodeWithText("치과 - AAA 치과").performClick()
        rule.onNodeWithText("병원").assertExists() // one past visit: no usual gap yet
        rule.onNodeWithText("All visits").assertExists()
        rule.onNodeWithContentDescription("More").performClick()
        rule.onNodeWithText("Timeline").performClick()
        assertEquals(GroupView.Timeline, store.appointments.view)
        rule.onNodeWithText("Today · Dec 3rd (Thu)").assertExists()
        back()
        // The view is remembered for every group.
        rule.onNodeWithText("머리 - CCC 헤어").performClick()
        rule.onNodeWithText("Today · Dec 3rd (Thu)").assertExists()
        rule.onNodeWithText("미용 · about every 6 weeks").assertExists()
    }

    @Test fun deleteGroupThenUndo() {
        rule.setGoyo(store, toaster = toaster) { AppointmentsScreen() }
        rule.onNodeWithText("안과 - BBB 안과").performClick()
        rule.onNodeWithContentDescription("More").performClick()
        rule.onNodeWithText("Delete").performClick()
        assertNull(store.appointments.group(sampleId(312)))
        assertEquals("Deleted “안과 - BBB 안과”", toaster.current?.text)
        rule.onNodeWithContentDescription("New").assertExists() // back on the list
        rule.runOnIdle { toaster.current!!.onAction!!.invoke() }
        assertNotNull(store.appointments.group(sampleId(312)))
        rule.onNodeWithText("안과 - BBB 안과").assertExists()
    }

    @Test fun areaFilterShowsOnlyItsCategories() {
        rule.setGoyo(store, toaster = toaster) { AppointmentsScreen() }
        rule.onNodeWithText("Personal").performClick()
        assertEquals(sampleId(1), store.areaFilter)
        rule.onNodeWithText("머리 - CCC 헤어").assertExists()
        rule.onNodeWithText("치과 - AAA 치과").assertDoesNotExist()
        rule.onNodeWithText("Personal").performClick()
        assertNull(store.areaFilter)
        rule.onNodeWithText("치과 - AAA 치과").assertExists()
    }

    @Test fun plusOnCategoryAddsGroup() {
        rule.setGoyo(store, toaster = toaster) { AppointmentsScreen() }
        rule.onNodeWithContentDescription("Add group to 미용").performClick()
        rule.onNodeWithText("Add group").assertDoesNotExist() // the row is editing, with no label
        rule.waitForIdle()
        rule.onNodeWithText("Cancel").assertExists()
        rule.onAllNodesWithEditable().performTextInput("네일 - EEE 네일")
        rule.onNodeWithText("Add").performClick()
        assertEquals("네일 - EEE 네일", store.appointments.groupsIn(sampleId(303)).last().title)
    }

    @Test fun deletingACategoryWithGroupsMovesThemToNoCategory() {
        rule.setGoyo(store, toaster = toaster) { AppointmentsScreen() }
        rule.onNodeWithText("No category").assertDoesNotExist()
        rule.onNodeWithContentDescription("Options for 미용").performClick()
        rule.onNodeWithText("Delete").performClick()
        assertNull(store.appointments.category(sampleId(303)))
        assertEquals("Deleted “미용”; its groups are in No category", toaster.current?.text)
        rule.onNodeWithText("No category").assertExists()
        rule.onNodeWithText("머리 - CCC 헤어").assertExists()
        rule.onNodeWithContentDescription("Options for No category").assertDoesNotExist()
        rule.runOnIdle { toaster.current!!.onAction!!.invoke() }
        rule.onNodeWithText("No category").assertDoesNotExist()
        assertEquals(listOf(sampleId(315)), store.appointments.groupsIn(sampleId(303)).map { it.id })
    }

    @Test fun theCategoryMenuOffersRename() {
        rule.setGoyo(store, toaster = toaster) { AppointmentsScreen() }
        rule.onNodeWithContentDescription("Options for 미용").performClick()
        // Opening its dialog isn't tested: Robolectric can't idle with a text field in a dialog window.
        rule.onNodeWithText("Rename category").assertExists()
        rule.onNodeWithText("Delete").assertExists()
    }

    @Test fun plusOnNoCategoryAddsAGroupInNone() {
        store.appointments.addGroup(null, "약국")
        rule.setGoyo(store, toaster = toaster) { AppointmentsScreen() }
        rule.onNodeWithContentDescription("Add group to No category").performClick()
        rule.waitForIdle()
        rule.onAllNodesWithEditable().performTextInput("한의원")
        rule.onNodeWithText("Add").performClick()
        assertEquals(listOf("약국", "한의원"), store.appointments.groupsIn(null).map { it.title })
    }

    @Test fun longPressAndDragMovesAGroupWithinItsCategory() {
        rule.setGoyo(store, toaster = toaster) { AppointmentsScreen() }
        val from = rule.onNodeWithText("치과 - AAA 치과").fetchSemanticsNode().boundsInRoot.center
        val to = rule.onNodeWithText("피부과 - DDD 피부과").fetchSemanticsNode().boundsInRoot.center
        rule.onNodeWithText("치과 - AAA 치과").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(20) { moveBy(androidx.compose.ui.geometry.Offset(0f, (to.y - from.y) / 20)) }
            up()
        }
        assertEquals(listOf(312, 313, 311).map(::sampleId), store.appointments.groupsIn(sampleId(301)).map { it.id })
        rule.onNodeWithContentDescription("New").assertExists() // the release didn't open the group
    }

    @Test fun longPressLetGoDoesNothing() {
        rule.setGoyo(store, toaster = toaster) { AppointmentsScreen() }
        rule.onNodeWithText("병원").performTouchInput { longClick() }
        rule.onNodeWithText("Rename category").assertDoesNotExist()
        rule.onNodeWithText("치과 - AAA 치과").performTouchInput { longClick() }
        rule.onNodeWithText("All visits").assertDoesNotExist()
        rule.onNodeWithContentDescription("New").assertExists()
        assertEquals(listOf(301, 303).map(::sampleId), store.appointments.categories.map { it.id })
    }

    @Test fun moveDownIsATalkBackActionOnACategory() {
        rule.setGoyo(store, toaster = toaster) { AppointmentsScreen() }
        val withMove = androidx.compose.ui.test.SemanticsMatcher("has Move down") { n ->
            n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsActions.CustomActions) {
                null
            }?.any { it.label == "Move down" } == true
        }
        val node = rule.onNode(
            androidx.compose.ui.test.hasAnyDescendant(androidx.compose.ui.test.hasText("병원")) and withMove,
        ).fetchSemanticsNode()
        rule.runOnIdle {
            node.config[androidx.compose.ui.semantics.SemanticsActions.CustomActions].first {
                it.label == "Move down"
            }.action()
        }
        assertEquals(listOf(303, 301).map(::sampleId), store.appointments.categories.map { it.id })
    }

    private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithEditable() =
        onNode(androidx.compose.ui.test.hasSetTextAction())
}
