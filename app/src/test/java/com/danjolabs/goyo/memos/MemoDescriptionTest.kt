package com.danjolabs.goyo.memos

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.danjolabs.goyo.data.model.Memo
import com.danjolabs.goyo.data.model.MemoField
import com.danjolabs.goyo.data.model.MemoLine
import com.danjolabs.goyo.data.model.MemoParser
import com.danjolabs.goyo.data.model.MemoText
import com.danjolabs.goyo.data.model.sampleId
import com.danjolabs.goyo.feature.memos.MemoEditorScreen
import com.danjolabs.goyo.feature.memos.MemoEditorState
import com.danjolabs.goyo.screenshot.PHONE
import com.danjolabs.goyo.screenshot.canvasStore
import com.danjolabs.goyo.screenshot.setGoyo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The description edited as one plain text: `- [ ]` lines, empty lines for gaps, read back on save. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class MemoDescriptionTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val lines = listOf(
        MemoLine.Text("Before transfers"),
        MemoLine.Check("Check the daily limit", true),
        MemoLine.Check("OTP card in the drawer", false),
        MemoLine.Gap,
        MemoLine.Text("Note: call before 5"),
    )
    private val memo = Memo(sampleId(201), "Bank", fields = listOf(MemoField.Pair("Bank", "Shinhan")), description = lines, lastUsed = java.time.ZonedDateTime.parse("2026-12-01T09:00+09:00[Asia/Seoul]"))

    private fun MemoEditorState.edit(text: String, selection: TextRange = TextRange(text.length)) {
        description = TextFieldValue(text, selection)
        descriptionFocused = true
    }

    @Test fun descriptionRoundTrips() {
        val text = MemoText.description(lines)
        assertEquals(
            "Before transfers\n- [x] Check the daily limit\n- [ ] OTP card in the drawer\n\nNote: call before 5",
            text,
        )
        assertEquals(lines, MemoParser.description(text))
        val state = MemoEditorState(memo)
        assertEquals(text, state.description.text)
        assertEquals(memo, state.toMemo())
        assertFalse(state.changed)
    }

    @Test fun aKeyValueLineStaysText() {
        assertEquals(listOf(MemoLine.Text("PIN: 1234")), MemoParser.description("PIN: 1234"))
    }

    @Test fun gapsAreTidiedAndLinesTrimmed() {
        assertEquals(
            listOf(MemoLine.Text("a"), MemoLine.Gap, MemoLine.Check("b", false)),
            MemoParser.description("\n  a  \n\n\n  - [ ]  b \n\n"),
        )
    }

    @Test fun checkToolTogglesTheCaretLine() {
        val state = MemoEditorState(memo.copy(description = emptyList()))
        state.edit("Milk\nEggs", TextRange(7))
        assertFalse(state.checkOn)
        state.toggleCheckLine()
        assertEquals("Milk\n- [ ] Eggs", state.description.text)
        assertEquals(TextRange(13), state.description.selection)
        assertTrue(state.checkOn)
        state.toggleCheckLine()
        assertEquals("Milk\nEggs", state.description.text)
        assertEquals(TextRange(7), state.description.selection)
    }

    @Test fun checkToolTakesATickedLineBackToText() {
        val state = MemoEditorState(memo.copy(description = emptyList()))
        state.edit("- [x] Done")
        state.toggleCheckLine()
        assertEquals("Done", state.description.text)
    }

    @Test fun checkToolOnAnEmptyLineStartsACheckbox() {
        val state = MemoEditorState(memo.copy(description = emptyList()))
        state.edit("")
        state.toggleCheckLine()
        assertEquals("- [ ] ", state.description.text)
        assertEquals(TextRange(6), state.description.selection)
    }

    @Test fun checkToolCoversASelectionSkippingBlankLines() {
        val state = MemoEditorState(memo.copy(description = emptyList()))
        val text = "a\n- [ ] b\n\nc\nd"
        // From inside "a" to the start of "d": "d" isn't taken.
        state.edit(text, TextRange(1, text.indexOf('d')))
        assertFalse(state.checkOn)
        state.toggleCheckLine()
        assertEquals("- [ ] a\n- [ ] b\n\n- [ ] c\nd", state.description.text)
        assertTrue(state.checkOn)
        state.toggleCheckLine()
        assertEquals("a\nb\n\nc\nd", state.description.text)
    }

    @Test fun checkToolDoesNothingOutsideTheDescription() {
        val state = MemoEditorState(memo)
        val before = state.description
        state.toggleCheckLine()
        assertEquals(before, state.description)
    }

    @Test fun pastedLinesStayLinesAndSaveAsCheckboxes() {
        val empty = memo.copy(description = emptyList())
        var saved: Memo? = null
        rule.setGoyo(canvasStore()) { MemoEditorScreen(empty, onCancel = {}, onSave = { saved = it }) }
        val field = rule.onNode(hasSetTextAction() and hasText("Description"))
        field.requestFocus()
        field.performTextInput("Pack\n- [ ] passport\n- [x] charger\n\nCall: mum")
        rule.onNodeWithText("Save").performClick()
        assertEquals(
            listOf(
                MemoLine.Text("Pack"),
                MemoLine.Check("passport", false),
                MemoLine.Check("charger", true),
                MemoLine.Gap,
                MemoLine.Text("Call: mum"),
            ),
            saved!!.description,
        )
    }

    @Test fun checkToolInTheEditorMakesACheckbox() {
        val empty = memo.copy(description = listOf(MemoLine.Text("Milk"), MemoLine.Text("Eggs")))
        var saved: Memo? = null
        rule.setGoyo(canvasStore()) { MemoEditorScreen(empty, onCancel = {}, onSave = { saved = it }) }
        val field = rule.onNode(hasSetTextAction() and hasText("Milk", substring = true))
        field.requestFocus()
        field.performTextInputSelection(TextRange(7))
        rule.onNodeWithContentDescriptionOrLabel("Checklist").performClick()
        rule.onNodeWithText("Save").performClick()
        assertEquals(listOf(MemoLine.Text("Milk"), MemoLine.Check("Eggs", false)), saved!!.description)
    }
}

private fun androidx.compose.ui.test.junit4.ComposeTestRule.onNodeWithContentDescriptionOrLabel(label: String) =
    onNode(
        androidx.compose.ui.test.SemanticsMatcher("clickable labelled $label") { n ->
            n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsActions.OnClick) { null }?.label == label
        },
    )
