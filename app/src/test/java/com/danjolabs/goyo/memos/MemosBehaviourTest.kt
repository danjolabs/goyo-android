package com.danjolabs.goyo.memos

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.danjolabs.goyo.data.MemoLine
import com.danjolabs.goyo.screenshot.PHONE
import com.danjolabs.goyo.screenshot.canvasStore
import com.danjolabs.goyo.screenshot.setGoyo
import com.danjolabs.goyo.feature.memos.MemosScreen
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

    @Test fun backLeavesEditorThenPage() {
        rule.setGoyo(store, toaster = toaster) { MemosScreen() }
        rule.onNodeWithText("Gift ideas").performClick()
        rule.onNodeWithText("Copy all").assertExists()
        rule.onNodeWithText("Edit").performClick()
        rule.onNodeWithText("Add group").assertExists()
        back()
        rule.onNodeWithText("Copy all").assertExists()
        back()
        rule.onNodeWithText("Search memos").assertExists()
    }

    @Test fun searchFilters() {
        rule.setGoyo(store) { MemosScreen() }
        rule.onNodeWithText("Search memos").performTextInput("shinhan")
        rule.onNodeWithText("Bank account").assertExists()
        rule.onAllNodesWithText("Packing list").assertCountEquals(0)
    }

    @Test fun deleteFromMenuThenUndo() {
        rule.setGoyo(store, toaster = toaster) { MemosScreen() }
        // Open the ⋮ of the "Gift ideas" row (the 5th row).
        rule.onAllNodesWithContentDescriptionCompat("More")[4].performClick()
        rule.onNodeWithText("Delete").performClick()
        assertNull(store.memos.get(205))
        assertEquals("Deleted “Gift ideas”", toaster.current?.text)
        rule.runOnIdle { toaster.current!!.onAction!!.invoke() }
        assertNotNull(store.memos.get(205))
    }

    @Test fun tickOnPageAndEditorSaves() {
        rule.setGoyo(store) { MemosScreen() }
        rule.onNodeWithText("Bank account").performClick()
        rule.onNodeWithText("OTP card in the drawer").performClick()
        assertEquals(MemoLine.Check("OTP card in the drawer", true), store.memos.get(201)!!.description[2])
        rule.onNodeWithText("Edit").performClick()
        rule.onNodeWithText("Add field").performClick()
        rule.onNode(androidx.compose.ui.test.hasSetTextAction() and androidx.compose.ui.test.isFocused()).performTextInput("PIN")
        rule.onNodeWithText("Save").performClick()
        rule.onNodeWithText("Copy all").assertExists()
        assertEquals(4, store.memos.get(201)!!.fields.size)
    }

    @Test fun ungroupKeepsFields() {
        rule.setGoyo(store) { MemosScreen() }
        rule.onNodeWithText("부산 정보").performClick()
        rule.onNodeWithText("Edit").performClick()
        rule.onNodeWithContentDescription("Ungroup 계좌 번호").performClick()
        rule.onNodeWithText("Save").performClick()
        assertEquals(3, store.memos.get(206)!!.fields.size)
    }
}

private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithContentDescriptionCompat(d: String) =
    onAllNodes(androidx.compose.ui.test.hasContentDescription(d) and androidx.compose.ui.test.hasClickAction())
