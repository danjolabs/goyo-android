package com.danjolabs.goyo.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.feature.appointments.AppointmentsScreen
import com.danjolabs.goyo.feature.inbox.InboxScreen
import com.danjolabs.goyo.feature.today.TodayScreen
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Buttons drawn smaller than 48 dp next to another one, whose touches Compose can't widen by itself. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class TouchTargetTest {
    @get:Rule val rule = createComposeRule()
    private val store = canvasStore()

    private fun button(name: String): SemanticsNodeInteraction = rule.onNodeWithContentDescription(name)

    /** Taps [x], [y] dp from the top left of what [name] takes touches over. */
    private fun tapIn(name: String, x: Float, y: Float) {
        val at = button(name).getUnclippedBoundsInRoot()
        rule.onRoot().performTouchInput { click(Offset((at.left + x.dp).toPx(), (at.top + y.dp).toPx())) }
    }

    @Test fun theMoveMenuHalfOfTheItemBar() {
        rule.setGoyo(store) { InboxScreen(initialPageId = store.inbox.items.first().id) }
        button("Move to Task").assertWidthIsAtLeast(48.dp)
        button("Move to…").assertWidthIsAtLeast(48.dp)
    }

    @Test fun aCategorysButtonsReachPastWhatIsDrawn() {
        rule.setGoyo(store) { AppointmentsScreen() }
        val name = store.appointments.categories.first().name
        val add = button("Add group to $name").assertWidthIsAtLeast(48.dp).getUnclippedBoundsInRoot()
        val menu = button("Options for $name").assertWidthIsAtLeast(48.dp).getUnclippedBoundsInRoot()
        assertEquals("the buttons touch", add.right, menu.left)
        tapIn("Options for $name", 1f, 1f)
        rule.onNodeWithText("Rename category").assertExists()
    }

    @Test fun aCategorysAddButtonAtItsEdge() {
        rule.setGoyo(store) { AppointmentsScreen() }
        val name = store.appointments.categories.first().name
        tapIn("Add group to $name", 1f, 1f)
        rule.onNodeWithText("Rename category").assertDoesNotExist()
        rule.onNodeWithText("Cancel").assertExists()
    }

    @Test fun aDayTakesTouchesAboveIt() {
        rule.setGoyo(store) { TodayScreen() }
        tapIn("Dec 1st (Tue)", 20f, -1.5f)
        rule.onNodeWithText("December 1st").assertExists()
    }
}
