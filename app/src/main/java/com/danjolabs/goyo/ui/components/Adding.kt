package com.danjolabs.goyo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.ui.icons.Lucide
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/**
 * State of a list's "+ Add …" row. Tapping the row starts editing; Enter (or Add in the [KeyboardBar]) adds the
 * text and opens the next empty row; Cancel stops (design README, "add rows instead of a capture button").
 */
@Stable
class InlineAddState(private val onAdd: (String) -> Unit) {
    var editing by mutableStateOf(false)
        private set
    var text by mutableStateOf("")

    fun start() {
        editing = true
    }

    /** Adds the current text if it isn't blank, then clears it and keeps editing. */
    fun commit() {
        val t = text.trim()
        if (t.isNotEmpty()) onAdd(t)
        text = ""
    }

    fun cancel() {
        text = ""
        editing = false
    }
}

@Composable
fun rememberInlineAddState(onAdd: (String) -> Unit): InlineAddState {
    val latest = androidx.compose.runtime.rememberUpdatedState(onAdd)
    return remember { InlineAddState { latest.value(it) } }
}

/**
 * `.maddrow`: muted + and label, 48 tall, at the end of a list. While [state] is editing it becomes the new row:
 * accent fill, a 3 px foreground bar on the left, and a text field with the caret (`.maddrow.editing`).
 * Show a [KeyboardBar] (Cancel · Add) while it edits; [DestinationScaffold] takes it as `keyboardBar`.
 */
@Composable
fun AddRow(label: String, state: InlineAddState, modifier: Modifier = Modifier, placeholder: String = "") {
    val c = Goyo.colors
    if (!state.editing) {
        Row(
            modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = GoyoDimens.targetMin)
                .clickable(role = Role.Button, onClick = state::start)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GoyoIcon(Lucide.Plus, null, size = 16.dp, tint = c.mutedForeground)
            Text(label, style = Goyo.type.label, color = c.mutedForeground)
        }
        return
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        modifier.fillMaxWidth().defaultMinSize(minHeight = GoyoDimens.targetMin).background(c.accent),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(3.dp).height(GoyoDimens.targetMin).background(c.foreground))
        Spacer(Modifier.width(13.dp))
        GoyoIcon(Lucide.Plus, null, size = 16.dp, tint = c.foreground)
        Spacer(Modifier.width(10.dp))
        GoyoTextField(
            value = state.text,
            onValueChange = { state.text = it },
            modifier = Modifier.weight(1f).focusRequester(focus),
            placeholder = placeholder,
            bordered = false,
            maxLength = com.danjolabs.goyo.data.TITLE_MAX_LENGTH,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(end = 16.dp, top = 12.dp, bottom = 12.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { state.commit() }),
        )
    }
}

/**
 * `.kbar`: the bar right above the keyboard. [leading] holds tools (the memo editor's ☑); Cancel and the
 * confirm button sit together on the right, in thumb reach.
 */
@Composable
fun KeyboardBar(
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    confirmLabel: String = "Add",
    confirmEnabled: Boolean = true,
    leading: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier.fillMaxWidth().background(Goyo.colors.background)) {
        Hairline()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            leading()
            Spacer(Modifier.weight(1f))
            // `.btn.tgt`: the bar's buttons are 48 tall.
            GoyoButton("Cancel", onCancel, Modifier.heightIn(min = GoyoDimens.targetMin), variant = ButtonVariant.Outline)
            GoyoButton(
                confirmLabel, onConfirm, Modifier.heightIn(min = GoyoDimens.targetMin),
                variant = ButtonVariant.Primary, enabled = confirmEnabled,
            )
        }
    }
}

/** A [KeyboardBar] wired to an [InlineAddState]: Cancel stops adding and hides the keyboard; Add commits. */
@Composable
fun InlineAddKeyboardBar(state: InlineAddState) {
    val focusManager = LocalFocusManager.current
    KeyboardBar(
        onCancel = { state.cancel(); focusManager.clearFocus() },
        onConfirm = state::commit,
        confirmEnabled = state.text.isNotBlank(),
    )
}

/**
 * The edit screen's fields (`.mitem.fill`): a title input, then a body input that takes all the height left.
 * Used by the inbox's edit screen; pair it with [PageScaffold] and a [KeyboardBar] (Cancel · Save).
 */
@Composable
fun TitleBodyEditor(
    title: String,
    onTitleChange: (String) -> Unit,
    body: String,
    onBodyChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    titlePlaceholder: String = "Title",
    bodyPlaceholder: String = "Note",
    bodyFocus: FocusRequester? = null,
    titleFocus: FocusRequester? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GoyoTextField(
            title, onTitleChange,
            Modifier.fillMaxWidth().then(if (titleFocus != null) Modifier.focusRequester(titleFocus) else Modifier),
            placeholder = titlePlaceholder,
            maxLength = com.danjolabs.goyo.data.TITLE_MAX_LENGTH,
            textStyle = Goyo.type.detailTitle.copy(fontSize = androidx.compose.ui.unit.TextUnit(19f, androidx.compose.ui.unit.TextUnitType.Sp)),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
        )
        GoyoTextField(
            body, onBodyChange,
            Modifier.fillMaxWidth().weight(1f).then(if (bodyFocus != null) Modifier.focusRequester(bodyFocus) else Modifier),
            placeholder = bodyPlaceholder,
            textStyle = Goyo.type.control.copy(lineHeight = androidx.compose.ui.unit.TextUnit(22.5f, androidx.compose.ui.unit.TextUnitType.Sp)),
            singleLine = false,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            fillHeight = true,
        )
    }
}

/**
 * Keeps a list's "+ Add …" row in reach, like CSS `position: sticky; bottom: 0`. The row sits in the list right
 * after its rows ([addRowItem]); while that spot is below the visible part of the list, [StickyAddList] draws the
 * row pinned to the list's bottom edge instead, just above the bottom nav, so a long list needn't be scrolled
 * to its end. [addKey] is the add row's item key and [addIndex] its index in the list; a null [addKey] means the
 * list has no add row (multi-select).
 *
 * While [state] edits, the row stays where editing started, so its text field (and the keyboard) isn't torn down
 * when the list moves under it.
 */
@Composable
fun StickyAddList(
    listState: LazyListState,
    addKey: Any?,
    addIndex: Int,
    state: InlineAddState,
    modifier: Modifier = Modifier,
    addRow: @Composable (Modifier) -> Unit,
    list: @Composable (pinned: Boolean) -> Unit,
) {
    val below by remember(listState, addKey, addIndex) {
        derivedStateOf {
            if (addKey == null) return@derivedStateOf false
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            val item = visible.firstOrNull { it.key == addKey }
            when {
                item != null -> item.offset + item.size > info.viewportEndOffset
                visible.isEmpty() -> false
                else -> addIndex > visible.last().index
            }
        }
    }
    val atEditStart = remember(state.editing) { below }
    val pinned = addKey != null && if (state.editing) atEditStart else below
    Box(modifier) {
        list(pinned)
        if (pinned) {
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Goyo.colors.background)) {
                Hairline()
                addRow(Modifier)
            }
        }
    }
}

/**
 * The add row's own item in a [StickyAddList]. While [pinned] the row is drawn at the list's bottom edge, so the
 * item keeps only its space.
 */
fun LazyListScope.addRowItem(key: Any, pinned: Boolean, modifier: @Composable LazyItemScope.() -> Modifier = { Modifier }, row: @Composable (Modifier) -> Unit) {
    item(key = key, contentType = "add") {
        if (pinned) Spacer(modifier().fillMaxWidth().height(GoyoDimens.targetMin)) else row(modifier())
    }
}
