package com.danjolabs.goyo.feature.inbox

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.app.GoyoApp
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.samples.seed
import com.danjolabs.goyo.data.samples.seedMany
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.PHONE_DARK
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import com.danjolabs.goyo.testing.shoot
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A store whose inbox holds [total] items, for "12 of 37". */
fun manyStore(total: Int): GoyoStore = GoyoStore(GoyoStore.CanvasClock).apply {
    tasks.seed()
    memos.seed()
    inbox.seedMany(total)
}

/** Captures every window (menus are popups), to app/build/screenshots/<name>.png. */
@OptIn(ExperimentalRoborazziApi::class)
fun ComposeContentTestRule.shootScreen(name: String) {
    waitForIdle()
    captureScreenRoboImage("build/screenshots/$name.png")
}

/** Inbox frames on the canvas, one test per frame id. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class InboxScreenshots {
    @get:Rule val rule = createComposeRule()

    private fun list(store: GoyoStore = canvasStore()) = rule.setGoyo(store) {
        GoyoApp(store, start = Destination.Inbox)
    }

    /** Drags row [row] by [dx] dp and holds it there, as the canvas's swipe frames do. */
    private fun holdSwipe(row: String, dx: Float) {
        rule.onNodeWithText(row).performTouchInput {
            down(center)
            val step = dx.dp.toPx() / 8
            repeat(9) { moveBy(Offset(step, 0f)) } // one extra step covers the touch slop
        }
        rule.mainClock.advanceTimeBy(500)
    }

    @Test fun `02-mobile-list-a`() {
        list()
        rule.shoot("02-mobile-list-a")
    }

    @Test fun `02-mobile-list-b`() {
        list()
        rule.onAllNodesWithContentDescription("More")[1].performClick()
        rule.shootScreen("02-mobile-list-b")
    }

    @Test fun `02-mobile-list-c`() {
        list()
        holdSwipe("Busan trip in spring? Check the cherry blossom forecast first", 128f)
        rule.shoot("02-mobile-list-c")
    }

    @Test fun `02-mobile-list-d`() {
        list()
        holdSwipe("Wi-Fi password at the studio", -128f)
        rule.shoot("02-mobile-list-d")
    }

    @Test fun `02-mobile-list-e`() {
        list()
        rule.onAllNodesWithContentDescription("More")[2].performClick()
        rule.onNodeWithText("Delete").performClick()
        rule.shoot("02-mobile-list-e")
    }

    @Test fun `02-mobile-list-f`() {
        list()
        rule.onNodeWithContentDescription("New").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("Ask Minji about the fish market")
        rule.shoot("02-mobile-list-f")
    }

    @Test fun `02-mobile-item-page-a`() {
        rule.setGoyo { InboxScreen(initialPageId = sampleId(1)) }
        rule.shoot("02-mobile-item-page-a")
    }

    @Test fun `02-mobile-item-page-b`() {
        rule.setGoyo { InboxScreen(initialPageId = sampleId(1)) }
        rule.onNodeWithText("Call the dentist about Friday").performTouchInput {
            down(center)
            val step = -150.dp.toPx() / 8
            repeat(9) { moveBy(Offset(step, 0f)) }
        }
        rule.mainClock.advanceTimeBy(500)
        rule.shoot("02-mobile-item-page-b")
    }

    @Test fun `02-mobile-item-page-c`() {
        val store = manyStore(37)
        rule.setGoyo(store) { InboxScreen(initialPageId = sampleId(12)) }
        rule.shoot("02-mobile-item-page-c")
    }

    @Test fun `02-mobile-item-page-d`() {
        val store = manyStore(37)
        rule.setGoyo(store) { InboxScreen(initialPageId = sampleId(37)) }
        rule.shoot("02-mobile-item-page-d")
    }

    @Test fun `02-mobile-item-page-e`() {
        rule.setGoyo { InboxScreen(initialEditId = sampleId(1)) }
        rule.shoot("02-mobile-item-page-e")
    }

    @Test fun `item-page-move-menu`() {
        rule.setGoyo { InboxScreen(initialPageId = sampleId(1)) }
        rule.onAllNodesWithContentDescription("Move to…")[0].performClick()
        rule.shootScreen("02-mobile-item-page-move-menu")
    }

    @Test
    @Config(qualifiers = PHONE_DARK)
    fun `item-page-dark`() {
        rule.setGoyo(dark = true) { InboxScreen(initialPageId = sampleId(1)) }
        rule.shoot("02-mobile-item-page-a-dark")
    }
}
