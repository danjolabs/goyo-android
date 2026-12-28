package com.danjolabs.goyo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.lib.TITLE_MAX_LENGTH
import com.danjolabs.goyo.lib.limitEdit
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/**
 * State of a list's "+ Add …" row, or of a row whose title is edited in place ([InlineEditField]). Tapping the row starts editing; Enter (or Add in the [KeyboardBar]) adds the
 * text and opens the next empty row; Cancel stops. A tap
 * outside the row ([finishAddOnTapOutside]) adds the text if there is any and stops.
 */
@Stable
class InlineAddState(internal val maxLength: Int = TITLE_MAX_LENGTH, private val onAdd: (String) -> Unit) {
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

    /** Leaves editing: adds the text if there is any (as [commit]), else just stops (as [cancel]). */
    fun finish() {
        commit()
        cancel()
    }

    /** Where the editing row is, in root coordinates, so a tap elsewhere can [finish] ([finishAddOnTapOutside]). */
    internal var bounds: Rect? = null
}

/**
 * While one of [states] edits, a tap in this element outside its add row [finishes][InlineAddState.finish] it:
 * with text the text is added, without it editing just stops, and either way the keyboard goes. That tap does
 * nothing else (it doesn't also open the row under it); a scroll or drag passes through as usual.
 */
fun Modifier.finishAddOnTapOutside(vararg states: InlineAddState): Modifier = composed {
    val focusManager = LocalFocusManager.current
    val origin = remember { mutableStateOf(Offset.Zero) }
    val editing = states.firstOrNull { it.editing }
    onGloballyPositioned { origin.value = it.positionInRoot() }
        .pointerInput(editing) {
            val state = editing ?: return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (state.bounds?.contains(down.position + origin.value) != false) return@awaitEachGesture
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                        ?: return@awaitEachGesture
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        return@awaitEachGesture // a scroll, not a tap
                    }
                    if (!change.pressed) {
                        change.consume()
                        state.finish()
                        focusManager.clearFocus()
                        return@awaitEachGesture
                    }
                }
            }
        }
}

@Composable
fun rememberInlineAddState(
    maxLength: Int = TITLE_MAX_LENGTH,
    onBack: (InlineAddState) -> Unit = InlineAddState::finish,
    onAdd: (String) -> Unit,
): InlineAddState {
    val latest = androidx.compose.runtime.rememberUpdatedState(onAdd)
    // The row and its text survive rotation; Back while editing is [onBack]'s instead of leaving.
    val state = rememberSaveable(
        saver = androidx.compose.runtime.saveable.listSaver(
            save = { listOf(it.editing, it.text) },
            restore = { v ->
                InlineAddState(maxLength) { t -> latest.value(t) }.apply {
                    if (v[0] as Boolean) start()
                    text = v[1] as String
                }
            },
        ),
    ) { InlineAddState(maxLength) { latest.value(it) } }
    androidx.activity.compose.BackHandler(state.editing) { onBack(state) }
    return state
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
        ActionRow(GoyoIcons.Add, label, state::start, modifier)
        return
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = GoyoDimens.targetMin)
            .background(c.accent)
            .drawBehind { drawRect(c.foreground, size = Size(3.dp.toPx(), size.height)) }
            .onGloballyPositioned { state.bounds = it.boundsInRoot() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(16.dp))
        GoyoIcon(GoyoIcons.Add, null, size = 16.dp, tint = c.foreground)
        Spacer(Modifier.width(10.dp))
        GoyoTextField(
            value = state.text,
            onValueChange = { state.text = it },
            modifier = Modifier.weight(1f).focusRequester(focus),
            placeholder = placeholder,
            bordered = false,
            maxLength = state.maxLength,
            contentPadding = PaddingValues(end = GoyoDimens.gutter, top = 12.dp, bottom = 12.dp),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { state.commit() }),
        )
    }
}

/** A row's title edited in place: Enter saves it with [InlineAddState.finish], as a tap elsewhere does ([finishAddOnTapOutside]). */
@Composable
fun InlineEditField(state: InlineAddState, label: String, modifier: Modifier = Modifier) {
    val c = Goyo.colors
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    var field by remember { mutableStateOf(TextFieldValue(state.text, TextRange(state.text.length))) }
    BasicTextField(
        value = field,
        onValueChange = {
            val text = limitEdit(field.text, it.text, state.maxLength)
            field = if (text == it.text) it else it.copy(text = text)
            state.text = text
        },
        modifier = modifier.focusRequester(focus).semantics { contentDescription = label },
        textStyle = Goyo.type.control.copy(color = c.foreground),
        singleLine = true,
        cursorBrush = SolidColor(c.foreground),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { state.finish() }),
    )
}

/** `.maddrow` as a plain button ("+ Add visit", "Search everywhere"): muted icon and label, 48 tall. */
@Composable
fun ActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    val c = Goyo.colors
    Row(
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = GoyoDimens.targetMin)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = GoyoDimens.gutter),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GoyoIcon(icon, null, size = 16.dp, tint = c.mutedForeground)
        Text(label, style = Goyo.type.label, color = c.mutedForeground, maxLines = maxLines)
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
            GoyoButton(
                "Cancel",
                onCancel,
                Modifier.heightIn(min = GoyoDimens.targetMin),
                variant = ButtonVariant.Outline,
            )
            GoyoButton(
                confirmLabel,
                onConfirm,
                Modifier.heightIn(min = GoyoDimens.targetMin),
                variant = ButtonVariant.Primary,
                enabled = confirmEnabled,
            )
        }
    }
}

/** A [KeyboardBar] wired to an [InlineAddState]: Cancel stops adding and hides the keyboard; Add commits. */
@Composable
fun InlineAddKeyboardBar(state: InlineAddState) {
    val focusManager = LocalFocusManager.current
    KeyboardBar(
        onCancel = {
            state.cancel()
            focusManager.clearFocus()
        },
        onConfirm = state::commit,
        confirmEnabled = state.text.isNotBlank(),
    )
}

/**
 * The edit screen's fields (`.mitem.fill`): a title input, then a body input that takes all the height left,
 * with [between] in between.
 * Used by the inbox's edit screen; pair it with [PageScaffold] and a [KeyboardBar] (Cancel · Save).
 */
@Composable
fun TitleBodyEditor(
    title: String,
    onTitleChange: (String) -> Unit,
    body: String,
    onBodyChange: (String) -> Unit,
    bodyMaxLength: Int,
    modifier: Modifier = Modifier,
    titlePlaceholder: String = "Title",
    bodyPlaceholder: String = "Note",
    bodyFocus: FocusRequester? = null,
    titleFocus: FocusRequester? = null,
    between: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(
            start = GoyoDimens.gutter,
            end = GoyoDimens.gutter,
            top = 4.dp,
            bottom = GoyoDimens.pageEnd,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GoyoTextField(
            title,
            onTitleChange,
            Modifier.fillMaxWidth().then(if (titleFocus != null) Modifier.focusRequester(titleFocus) else Modifier),
            placeholder = titlePlaceholder,
            maxLength = TITLE_MAX_LENGTH,
            textStyle = Goyo.type.detailTitle.copy(
                fontSize = androidx.compose.ui.unit.TextUnit(19f, androidx.compose.ui.unit.TextUnitType.Sp),
            ),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        )
        between?.invoke()
        LimitedField(body.length, bodyMaxLength, Modifier.weight(1f)) {
            GoyoTextField(
                body, onBodyChange,
                Modifier.fillMaxWidth().weight(
                    1f,
                ).then(if (bodyFocus != null) Modifier.focusRequester(bodyFocus) else Modifier),
                placeholder = bodyPlaceholder,
                textStyle = Goyo.type.control.copy(
                    lineHeight = androidx.compose.ui.unit.TextUnit(22.5f, androidx.compose.ui.unit.TextUnitType.Sp),
                ),
                singleLine = false,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                fillHeight = true,
                maxLength = bodyMaxLength,
            )
        }
    }
}

/**
 * A list with a "+ Add …" row after its items ([AddRow] labelled [label], adding with [state]) that keeps that row
 * in reach, like CSS `position: sticky; bottom: 0`: while the row's place is below the visible part, it is
 * drawn pinned to the list's bottom edge instead, just above the bottom nav, so a long list needn't be scrolled to
 * its end. [content] is the list's own items; the add row comes after them. [afterAddRow] puts further items under
 * the add row, [itemsAfterAddRow] of them; scrolled down to those, the add row is above and isn't pinned.
 * [showAddRow] false leaves it out (multi-select). [animateAddRow] slides the row with [LazyItemScope.animateItem] as
 * rows above it come and go.
 * [bottomPadding] lets the end of the list scroll clear of a floating button. [empty], given while the list has no
 * items, takes the place of the list and the add row.
 * [restingRow] false shows the row only while [state] edits, for a screen that starts adding from elsewhere; [label]
 * is then the field's placeholder.
 *
 * While [state] edits, the row stays where editing started, so its text field (and the keyboard) isn't torn down
 * when the list moves under it.
 */
@Composable
fun AddRowList(
    label: String,
    state: InlineAddState,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    showAddRow: Boolean = true,
    animateAddRow: Boolean = false,
    restingRow: Boolean = true,
    bottomPadding: Dp = 0.dp,
    itemsAfterAddRow: Int = 0,
    afterAddRow: LazyListScope.() -> Unit = {},
    empty: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val withAddRow = showAddRow && empty == null && (restingRow || state.editing)
    val placeholder = if (restingRow) "" else label
    val density = LocalDensity.current
    val rowMin = with(density) { maxOf(GoyoDimens.targetMin, Goyo.type.control.lineHeight.toDp() + 24.dp) }
    val rowHeight = with(density) { rowMin.roundToPx() }
    val itemsAfter by rememberUpdatedState(itemsAfterAddRow)
    val outOfReach by remember(listState, restingRow, rowHeight) {
        derivedStateOf {
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            val item = visible.firstOrNull { it.key == ADD_ROW_KEY }
            if (item != null) {
                item.offset + item.size > info.viewportEndOffset
            } else if (restingRow) {
                val addRowIndex = info.totalItemsCount - 1 - itemsAfter
                visible.isNotEmpty() && visible.last().index < addRowIndex
            } else {
                // The row isn't in the list yet: is there room for it where it will come?
                val addRowIndex = info.totalItemsCount - itemsAfter
                val before = visible.firstOrNull { it.index == addRowIndex - 1 }
                when {
                    before != null -> before.offset + before.size + rowHeight > info.viewportEndOffset
                    addRowIndex == 0 -> listState.firstVisibleItemIndex > 0
                    else -> visible.isNotEmpty()
                }
            }
        }
    }
    val atEditStart = remember(state.editing) { outOfReach }
    val pinned = withAddRow && if (state.editing) atEditStart else outOfReach
    Box(modifier.finishAddOnTapOutside(state)) {
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = bottomPadding)) {
            content()
            if (withAddRow) {
                item(key = ADD_ROW_KEY, contentType = "add") {
                    // While pinned the row is drawn at the list's bottom edge, so the item keeps only its space.
                    val m = if (animateAddRow) Modifier.animateItem() else Modifier
                    if (pinned) {
                        Spacer(m.fillMaxWidth().height(rowMin))
                    } else {
                        AddRow(label, state, m, placeholder)
                    }
                }
            }
            afterAddRow()
        }
        empty?.invoke()
        if (pinned) {
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Goyo.colors.background)) {
                Hairline()
                AddRow(label, state, placeholder = placeholder)
            }
        }
    }
}

/** The [AddRowList]'s add row item key. */
private const val ADD_ROW_KEY = "add-row"
