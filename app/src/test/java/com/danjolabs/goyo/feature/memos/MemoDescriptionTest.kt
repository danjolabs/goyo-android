package com.danjolabs.goyo.feature.memos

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
import com.danjolabs.goyo.data.memos.Memo
import com.danjolabs.goyo.data.memos.MemoField
import com.danjolabs.goyo.data.memos.MemoLine
import com.danjolabs.goyo.data.memos.MemoParser
import com.danjolabs.goyo.data.memos.MemoText
import com.danjolabs.goyo.feature.memos.logic.MemoEditorState
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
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
    private val memo = Memo(
        sampleId(201),
        "Bank",
        fields = listOf(MemoField.Pair("Bank", "Shinhan")),
        description = lines,
        createdAt = java.time.ZonedDateTime.parse("2026-12-01T09:00+09:00[Asia/Seoul]"),
        lastUsedAt = java.time.ZonedDateTime.parse("2026-12-01T09:00+09:00[Asia/Seoul]"),
    )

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

    @Test fun anIndentedCheckboxIsOneLevelDown() {
        assertEquals(
            listOf(
                MemoLine.Check("Pack", false),
                MemoLine.Check("Charger", true, depth = 1),
                MemoLine.Check("Adapter", false, depth = 1),
                MemoLine.Check("One space stays at the top", false),
                MemoLine.Check("Deeper is still one level", false, depth = 1),
            ),
            MemoParser.description(
                "- [ ] Pack\n  - [x] Charger\n\t- [ ] Adapter\n - [ ] One space stays at the top\n      - [ ] Deeper is still one level",
            ),
        )
        // With no checkbox above, an indented one stays at the top level.
        assertEquals(
            listOf(MemoLine.Text("Pack"), MemoLine.Check("Charger", false)),
            MemoParser.description("Pack\n  - [ ] Charger"),
        )
        val nested = listOf(MemoLine.Check("Pack", false), MemoLine.Check("Charger", true, depth = 1))
        assertEquals("- [ ] Pack\n  - [x] Charger", MemoText.description(nested))
        assertEquals(nested, MemoParser.description(MemoText.description(nested)))
        assertEquals(nested, MemoParser.parse(MemoText.format(emptyList(), nested)).description)
    }

    private fun MemoEditorState.enter() {
        val at = description.selection.start
        onDescriptionChange(
            TextFieldValue(
                description.text.substring(0, at) + "\n" + description.text.substring(at),
                TextRange(at + 1),
            ),
        )
    }

    @Test fun enterOnACheckboxLineStartsAnotherBox() {
        val state = MemoEditorState(memo)
        state.edit("- [x] Charger")
        state.enter()
        assertEquals(TextFieldValue("- [x] Charger\n- [ ] ", TextRange(20)), state.description)
        state.edit("- [ ] Pack\n  - [ ] Charger")
        state.enter()
        assertEquals("- [ ] Pack\n  - [ ] Charger\n  - [ ] ", state.description.text)
    }

    @Test fun enterInTheMiddleOfACheckboxLineSplitsItIntoTwoBoxes() {
        val state = MemoEditorState(memo)
        state.edit("- [ ] Charger Adapter", TextRange(13))
        state.enter()
        assertEquals(TextFieldValue("- [ ] Charger\n- [ ]  Adapter", TextRange(20)), state.description)
    }

    @Test fun enterOnAnEmptyBoxStepsOutOfTheList() {
        val state = MemoEditorState(memo)
        state.edit("- [ ] Pack\n  - [ ] ")
        state.enter()
        assertEquals(TextFieldValue("- [ ] Pack\n- [ ] ", TextRange(17)), state.description)
        state.enter()
        assertEquals(TextFieldValue("- [ ] Pack\n", TextRange(11)), state.description)
        state.enter()
        assertEquals("- [ ] Pack\n\n", state.description.text)
    }

    @Test fun enterOnTextOrInsideTheMarkerIsPlainTyping() {
        val state = MemoEditorState(memo)
        state.edit("Note")
        state.enter()
        assertEquals("Note\n", state.description.text)
        state.edit("- [ ] Pack", TextRange(2))
        state.enter()
        assertEquals("- \n[ ] Pack", state.description.text)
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
        rule.setGoyo(canvasStore()) { MemoEditScreen(empty, onCancel = {}, onSave = { saved = it }) }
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
        rule.setGoyo(canvasStore()) { MemoEditScreen(empty, onCancel = {}, onSave = { saved = it }) }
        val field = rule.onNode(hasSetTextAction() and hasText("Milk", substring = true))
        field.requestFocus()
        field.performTextInputSelection(TextRange(7))
        rule.onNodeWithContentDescriptionOrLabel("Checklist").performClick()
        rule.onNodeWithText("Save").performClick()
        assertEquals(listOf(MemoLine.Text("Milk"), MemoLine.Check("Eggs", false)), saved!!.description)
    }
}

private fun androidx.compose.ui.test.junit4.ComposeTestRule.onNodeWithContentDescriptionOrLabel(label: String) = onNode(
    androidx.compose.ui.test.SemanticsMatcher("clickable labelled $label") { n ->
        n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsActions.OnClick) { null }?.label == label
    },
)
