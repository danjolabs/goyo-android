package com.danjolabs.goyo.feature.memos

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.danjolabs.goyo.data.memos.MemoLine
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
class MemosBehaviourTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val store = canvasStore()
    private val toaster = Toaster()

    private fun back() = rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }

    /** The memo page: Edit in its header, and not the editor. */
    private fun assertOnPage() {
        rule.onNodeWithContentDescriptionCompat("Edit").assertExists()
        rule.onNodeWithText("Add group").assertDoesNotExist()
    }

    @Test fun thePageMenuHoldsSharePinAndDelete() {
        rule.setGoyo(store, toaster = toaster) { MemosScreen() }
        rule.onNodeWithText("Gift ideas").performClick()
        rule.onNodeWithText("Copy all").assertDoesNotExist()
        rule.onNodeWithText("Pin").assertDoesNotExist()
        rule.onNodeWithContentDescriptionCompat("More").performClick()
        rule.onNodeWithText("Delete").assertExists()
        rule.onNodeWithText("Pin").performClick()
        assertEquals(true, store.memos.get(sampleId(205))!!.pinned)
        rule.onNodeWithContentDescriptionCompat("More").performClick()
        rule.onNodeWithText("Unpin").assertExists()
        rule.onNodeWithText("Share").performClick()
        val chooser = org.robolectric.Shadows.shadowOf(rule.activity).nextStartedActivity
        assertEquals(android.content.Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<android.content.Intent>(android.content.Intent.EXTRA_INTENT)!!
        assertEquals("Gift ideas", send.getStringExtra(android.content.Intent.EXTRA_SUBJECT))
        assertEquals(true, send.getStringExtra(android.content.Intent.EXTRA_TEXT)!!.startsWith("Gift ideas\n\n"))
    }

    @Test fun theListMenuHasNoCopyAll() {
        rule.setGoyo(store, toaster = toaster) { MemosScreen() }
        rule.onAllNodesWithContentDescriptionCompat("More")[4].performClick()
        rule.onNodeWithText("Edit").assertExists()
        rule.onNodeWithText("Copy all").assertDoesNotExist()
    }

    @Test fun backLeavesEditorThenPage() {
        rule.setGoyo(store, toaster = toaster) { MemosScreen() }
        rule.onNodeWithText("Gift ideas").performClick()
        assertOnPage()
        rule.onNodeWithContentDescriptionCompat("Edit").performClick()
        rule.onNodeWithText("Add group").assertExists()
        back()
        assertOnPage()
        back()
        rule.onNodeWithContentDescription("New").assertExists()
    }

    @Test fun saveWaitsForAChangeAndBackAsksBeforeDiscarding() {
        rule.setGoyo(store, toaster = toaster) { MemosScreen() }
        rule.onNodeWithText("Gift ideas").performClick()
        rule.onNodeWithContentDescriptionCompat("Edit").performClick()
        rule.onNodeWithText("Save").assertIsNotEnabled()
        rule.onNodeWithText("Gift ideas").performTextInput("New ")
        rule.onNodeWithText("Save").assertIsEnabled()
        back()
        rule.onNodeWithText("Discard changes?").assertExists()
        rule.onNodeWithText("Discard").performClick()
        assertOnPage() // back on the page, unsaved
        assertEquals("Gift ideas", store.memos.get(sampleId(205))!!.title)
    }

    @Test fun theDraftSurvivesRecreation() {
        val restoration = androidx.compose.ui.test.junit4.StateRestorationTester(rule)
        restoration.setContent {
            com.danjolabs.goyo.ui.theme.GoyoTheme {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.danjolabs.goyo.data.LocalGoyoStore provides store,
                ) {
                    MemosScreen()
                }
            }
        }
        rule.onNodeWithText("Gift ideas").performClick()
        rule.onNodeWithContentDescriptionCompat("Edit").performClick()
        rule.onNodeWithText("Gift ideas").performTextInput("New ")
        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("New Gift ideas").assertExists()
        rule.onNodeWithText("Save").assertIsEnabled()
    }

    @Test fun moveDownIsATalkBackAction() {
        rule.setGoyo(store, toaster = toaster) { MemosScreen() }
        val row = androidx.compose.ui.test.hasText(
            "Wi-Fi passwords",
        ) or androidx.compose.ui.test.hasAnyDescendant(androidx.compose.ui.test.hasText("Wi-Fi passwords"))
        val withMove = androidx.compose.ui.test.SemanticsMatcher("has Move down") { n ->
            n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsActions.CustomActions) {
                null
            }?.any { it.label == "Move down" } == true
        }
        val node = rule.onNode(row and withMove).fetchSemanticsNode()
        rule.runOnIdle {
            node.config[androidx.compose.ui.semantics.SemanticsActions.CustomActions].first {
                it.label == "Move down"
            }.action()
        }
        assertEquals(listOf(204, 203, 205, 206).map(::sampleId), store.memos.others.map { it.id })
    }

    /** Long-presses [title]'s row and drags it until its middle is over [over]'s, then lets go. */
    private fun drag(title: String, over: String) {
        val from = rule.onNodeWithText(title).fetchSemanticsNode().boundsInRoot.center
        val to = rule.onNodeWithText(over).fetchSemanticsNode().boundsInRoot.center
        rule.onNodeWithText(title).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(20) { moveBy(androidx.compose.ui.geometry.Offset(0f, (to.y - from.y) / 20)) }
            up()
        }
    }

    @Test fun dragReordersWithinThePinnedOrTheRestButNotAcross() {
        rule.setGoyo(store, toaster = toaster) { MemosScreen() }
        drag("Home address", over = "Wi-Fi passwords")
        assertEquals(listOf(201, 202).map(::sampleId), store.memos.pinned.map { it.id })
        assertEquals(listOf(203, 204, 205, 206).map(::sampleId), store.memos.others.map { it.id })
        drag("Wi-Fi passwords", over = "Gift ideas")
        assertEquals(listOf(204, 205, 203, 206).map(::sampleId), store.memos.others.map { it.id })
        rule.onNodeWithText("1 selected").assertDoesNotExist() // a drag is not a long-press let go
    }

    @Test fun deleteFromMenuThenUndo() {
        rule.setGoyo(store, toaster = toaster) { MemosScreen() }
        // Open the ⋮ of the "Gift ideas" row (the 5th row).
        rule.onAllNodesWithContentDescriptionCompat("More")[4].performClick()
        rule.onNodeWithText("Delete").performClick()
        assertNull(store.memos.get(sampleId(205)))
        assertEquals("Deleted “Gift ideas”", toaster.current?.text)
        rule.runOnIdle { toaster.current!!.onAction!!.invoke() }
        assertNotNull(store.memos.get(sampleId(205)))
    }

    @Test fun tickOnPageAndEditorSaves() {
        rule.setGoyo(store) { MemosScreen() }
        rule.onNodeWithText("Bank account").performClick()
        rule.onNodeWithText("OTP card in the drawer").performClick()
        assertEquals(MemoLine.Check("OTP card in the drawer", true), store.memos.get(sampleId(201))!!.description[2])
        rule.onNodeWithContentDescriptionCompat("Edit").performClick()
        rule.onNodeWithText("Add field").performClick()
        rule.onNode(
            androidx.compose.ui.test.hasSetTextAction() and androidx.compose.ui.test.isFocused(),
        ).performTextInput("PIN")
        rule.onNodeWithText("Save").performClick()
        assertOnPage()
        assertEquals(4, store.memos.get(sampleId(201))!!.fields.size)
    }

    @Test fun ungroupKeepsFields() {
        rule.setGoyo(store) { MemosScreen() }
        rule.onNodeWithText("부산 정보").performClick()
        rule.onNodeWithContentDescriptionCompat("Edit").performClick()
        rule.onNodeWithContentDescription("Ungroup 계좌 번호").performClick()
        rule.onNodeWithText("Save").performClick()
        assertEquals(3, store.memos.get(sampleId(206))!!.fields.size)
    }
}

private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithContentDescriptionCompat(d: String) =
    onAllNodes(androidx.compose.ui.test.hasContentDescription(d) and androidx.compose.ui.test.hasClickAction())

private fun androidx.compose.ui.test.junit4.ComposeTestRule.onNodeWithContentDescriptionCompat(d: String) =
    onNode(androidx.compose.ui.test.hasContentDescription(d) and androidx.compose.ui.test.hasClickAction())
