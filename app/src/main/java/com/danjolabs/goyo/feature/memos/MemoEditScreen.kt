package com.danjolabs.goyo.feature.memos

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.memos.Memo
import com.danjolabs.goyo.feature.memos.components.FieldsCard
import com.danjolabs.goyo.feature.memos.components.MemoType
import com.danjolabs.goyo.feature.memos.logic.MemoEditorState
import com.danjolabs.goyo.lib.MEMO_TEXT_MAX_LENGTH
import com.danjolabs.goyo.lib.TITLE_MAX_LENGTH
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.LocalAppNavigator
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.DiscardChangesDialog
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoTextField
import com.danjolabs.goyo.ui.components.KeyboardBar
import com.danjolabs.goyo.ui.components.LimitedField
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.components.jsonSaver
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/**
 * The memo editor for a memo that doesn't exist yet. Saving opens its page; [onClose] leaves the screen.
 */
@Composable
fun MemoCreateScreen(onClose: () -> Unit) {
    val store = LocalGoyoStore.current
    val nav = LocalAppNavigator.current
    val draft = rememberSaveable(saver = jsonSaver(Memo.serializer())) { store.memos.draft("", "") }
    val titleFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { titleFocus.requestFocus() }
    MemoEditScreen(
        memo = draft,
        onCancel = onClose,
        onSave = {
            nav.open(Destination.Memos, OpenRequest.Memo(store.memos.add(it).id))
            onClose()
        },
        heading = "New memo",
        titleFocus = titleFocus,
    )
}

/**
 * The memo editor: ← [heading], the title, the fields card, and the
 * description edited as plain text. Cancel and Save sit above the keyboard with the ☑ tool on the left. Save
 * waits for a change; ← and Back with changes ask "Discard changes?"; the draft survives rotation.
 */
@Composable
internal fun MemoEditScreen(
    memo: Memo,
    onCancel: () -> Unit,
    onSave: (Memo) -> Unit,
    /** A memo that isn't saved yet (Move to → Memo): Save works without a change. */
    isNew: Boolean = false,
    heading: String = "Edit",
    titleFocus: FocusRequester? = null,
    state: MemoEditorState = rememberSaveable(memo.id, saver = MemoEditorState.Saver) { MemoEditorState(memo) },
) {
    // ← and Back ask before throwing changes away; Cancel is the explicit way to.
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val leave = { if (state.changed) confirmDiscard = true else onCancel() }
    BackHandler(onBack = leave)
    if (confirmDiscard) {
        DiscardChangesDialog(onDiscard = {
            confirmDiscard = false
            onCancel()
        }, onKeepEditing = { confirmDiscard = false })
    }
    PageScaffold(
        header = { BackHeader(leave, title = heading) },
        bottomBar = {
            KeyboardBar(
                onCancel = onCancel,
                onConfirm = { onSave(state.toMemo()) },
                confirmLabel = "Save",
                confirmEnabled = isNew || state.changed,
                leading = { ChecklistTool(state.checkOn, state::toggleCheckLine) },
            )
        },
        toastOffset = 88.dp,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val viewport = maxHeight
            var descTop by remember { mutableFloatStateOf(0f) }
            val density = LocalDensity.current
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = GoyoDimens.pageEnd),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GoyoTextField(
                    state.title,
                    { state.title = it },
                    Modifier
                        .fillMaxWidth()
                        .padding(start = GoyoDimens.gutter, end = GoyoDimens.gutter, top = 4.dp)
                        .then(if (titleFocus != null) Modifier.focusRequester(titleFocus) else Modifier),
                    placeholder = "Title",
                    maxLength = TITLE_MAX_LENGTH,
                    textStyle = Goyo.type.detailTitle.copy(fontSize = 19.sp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                val noteMargin = Modifier.padding(horizontal = GoyoDimens.gutter)
                LimitedField(state.fieldsLength, MEMO_TEXT_MAX_LENGTH, noteModifier = noteMargin) { FieldsCard(state) }
                val min = with(density) { (viewport - descTop.toDp() - GoyoDimens.pageEnd) }.coerceAtLeast(96.dp)
                LimitedField(
                    state.description.text.length,
                    MEMO_TEXT_MAX_LENGTH,
                    Modifier.onGloballyPositioned { descTop = it.positionInParent().y },
                    noteMargin,
                ) { DescriptionEditor(state, Modifier.heightIn(min = min)) }
            }
        }
    }
}

/** `.kbar .tool`: the ☑ that turns the current line into a checkbox line and back; shaded while it is one. */
@Composable
private fun ChecklistTool(on: Boolean, onClick: () -> Unit) {
    val c = Goyo.colors
    Box(
        Modifier
            .size(GoyoDimens.targetMin)
            .clip(RoundedCornerShape(GoyoDimens.radius))
            .background(if (on) c.muted else c.background)
            .clickable(role = Role.Switch, onClickLabel = "Checklist", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { GoyoIcon(GoyoIcons.Tasks, "Checklist", tint = c.foreground) }
}

/**
 * `.dedit`: the description as plain text in a box with a 1.5 px foreground border. A checkbox line reads
 * `- [ ] …` / `- [x] …` and a gap is an empty line; the memo page shows them as checkboxes and space.
 */
@Composable
private fun DescriptionEditor(state: MemoEditorState, modifier: Modifier) {
    val c = Goyo.colors
    val shape = RoundedCornerShape(GoyoDimens.radiusLg)
    val requester = remember { FocusRequester() }
    val style = MemoType.desc.copy(color = c.foreground)
    Box(
        modifier
            .padding(horizontal = GoyoDimens.gutter)
            .fillMaxWidth()
            .border(1.5.dp, c.foreground, shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                state.description = state.description.copy(selection = TextRange(state.description.text.length))
                requester.requestFocus()
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        BasicTextField(
            value = state.description,
            onValueChange = state::onDescriptionChange,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(requester)
                .onFocusChanged { state.descriptionFocused = it.isFocused },
            textStyle = style,
            cursorBrush = SolidColor(c.foreground),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            decorationBox = { inner ->
                Box {
                    if (state.description.text.isEmpty()) {
                        Text(
                            "Description",
                            style = style.copy(color = c.mutedForeground),
                        )
                    }
                    inner()
                }
            },
        )
    }
}
