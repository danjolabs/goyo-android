package com.danjolabs.goyo.feature.memos

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.feature.memos.logic.DropAt
import com.danjolabs.goyo.feature.memos.logic.EditDrag
import com.danjolabs.goyo.feature.memos.logic.EditEntry
import com.danjolabs.goyo.feature.memos.logic.MemoEditorState
import com.danjolabs.goyo.lib.sampleId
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

/** One capture per canvas frame of the Memos board (`04-mobile-*`). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class MemoScreenshots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val store = canvasStore()
    private val bank get() = store.memos.get(sampleId(201))!!
    private val ko get() = store.memos.get(sampleId(206))!!

    @Test fun listA() {
        rule.setGoyo(store) { MemosScreen() }
        rule.shoot("04-mobile-list-a")
    }

    @Test
    @Config(qualifiers = PHONE_DARK)
    fun listADark() {
        rule.setGoyo(store, dark = true) { MemosScreen() }
        rule.shoot("04-mobile-list-a-dark")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun listB() {
        rule.setGoyo(store) { MemoList(onOpen = {}, onEdit = {}, initialMenuFor = sampleId(201)) }
        rule.waitForIdle()
        captureScreenRoboImage("build/screenshots/04-mobile-list-b.png")
    }

    @Test fun memoPageA() {
        rule.mainClock.autoAdvance = false
        rule.setGoyo(store) {
            MemoScreen(bank, onBack = {}, onEdit = {}, onDeleted = {}, initialCopied = "110-123-456789")
        }
        rule.mainClock.advanceTimeBy(100)
        rule.shoot("04-mobile-memo-page-a")
    }

    @Test fun memoPageB() {
        rule.setGoyo(store) { MemoScreen(ko, onBack = {}, onEdit = {}, onDeleted = {}) }
        rule.shoot("04-mobile-memo-page-b")
    }

    @Test fun memoPageC() {
        rule.setGoyo(store) { MemoEditScreen(ko, onCancel = {}, onSave = {}) }
        rule.shoot("04-mobile-memo-page-c")
    }

    @Test fun memoPageD() {
        val state = MemoEditorState(bank)
        rule.setGoyo(store) { MemoEditScreen(bank, onCancel = {}, onSave = {}, state = state) }
        rule.onNode(hasSetTextAction() and hasText("Before transfers", substring = true)).requestFocus()
        // The caret at the end of the third line, "- [ ] OTP card in the drawer", so ☑ is on.
        rule.runOnIdle {
            state.description = state.description.copy(selection = TextRange(state.description.text.length))
        }
        rule.shoot("04-mobile-memo-page-d")
    }

    @Test fun memoPageE() {
        val memo = bank.copy(description = emptyList())
        val state = MemoEditorState(memo)
        rule.setGoyo(store) { MemoEditScreen(memo, onCancel = {}, onSave = {}, state = state) }
        rule.runOnIdle {
            state.addGroup()
            (state.entries.last() as EditEntry.Group).name = "Card"
        }
        rule.shoot("04-mobile-memo-page-e")
    }

    @Test fun memoPageF() {
        val state = MemoEditorState(ko)
        val group = state.entries.filterIsInstance<EditEntry.Group>().single()
        // 주소 dragged into the group, landing after its last field.
        val field = (state.entries.first() as EditEntry.Single).field
        state.drag = EditDrag(field, 300f, DropAt.InGroup(group, group.fields.size))
        rule.setGoyo(store) { MemoEditScreen(ko, onCancel = {}, onSave = {}, state = state) }
        rule.shoot("04-mobile-memo-page-f")
    }

    @Test fun memoPageG() {
        // Holder dragged over "+ Add group": dropping makes a new group with it.
        val state = MemoEditorState(bank)
        val holder = state.entries.filterIsInstance<EditEntry.Single>().first { it.field.label == "Holder" }.field
        rule.setGoyo(store) { MemoEditScreen(bank, onCancel = {}, onSave = {}, state = state) }
        // The finger over "+ Add group", in the fields card's coordinates (the card starts at the Bank row's top).
        val card = rule.onNodeWithText("Bank").getUnclippedBoundsInRoot().top
        val add = rule.onNodeWithText("Add group").getUnclippedBoundsInRoot()
        val y = ((add.top + add.bottom) / 2 - card + 12.dp).value * rule.density.density
        rule.runOnIdle { state.drag = EditDrag(holder, y, DropAt.NewGroup) }
        rule.shoot("04-mobile-memo-page-g")
    }
}
