package com.danjolabs.goyo.feature.inbox

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.inbox.InboxItem
import com.danjolabs.goyo.lib.INBOX_BODY_MAX_LENGTH
import com.danjolabs.goyo.ui.components.DiscardChangesDialog
import com.danjolabs.goyo.ui.components.KeyboardBar
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.components.TitleBodyEditor
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/**
 * The edit screen, full screen. "Edit" alone in the header (no buttons); the title and a
 * body that takes the height left; Cancel and Save in the bar above the keyboard. [onDone] gets the edited item,
 * or null for Cancel and Back. A title can't be empty, so Save waits for one, and for a change. Back with
 * changes asks "Discard changes?".
 */
@Composable
internal fun InboxEditScreen(item: InboxItem, onDone: (InboxItem?) -> Unit) {
    var title by rememberSaveable(item.id) { mutableStateOf(item.title) }
    var body by rememberSaveable(item.id) { mutableStateOf(item.body) }
    val titleFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { titleFocus.requestFocus() }
    val changed = title != item.title || body != item.body
    // Back asks before throwing changes away; Cancel is the explicit way to.
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    BackHandler { if (changed) confirmDiscard = true else onDone(null) }
    if (confirmDiscard) {
        DiscardChangesDialog(onDiscard = {
            confirmDiscard = false
            onDone(null)
        }, onKeepEditing = { confirmDiscard = false })
    }
    PageScaffold(
        header = {
            // `ihead("Edit", "", 12 px spacer)`: the title starts 20 dp in.
            Box(
                Modifier.fillMaxWidth().height(GoyoDimens.headerHeight).padding(start = 20.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    "Edit",
                    Modifier.semantics {
                        heading()
                    },
                    style = Goyo.type.backTitle,
                    color = Goyo.colors.foreground,
                )
            }
        },
        bottomBar = {
            KeyboardBar(
                onCancel = { onDone(null) },
                onConfirm = { onDone(item.copy(title = title.trim(), body = body.trimEnd())) },
                confirmLabel = "Save",
                confirmEnabled = changed && title.isNotBlank(),
            )
        },
        toastOffset = 88.dp,
    ) {
        TitleBodyEditor(
            title = title,
            onTitleChange = { title = it },
            body = body,
            onBodyChange = { body = it },
            bodyMaxLength = INBOX_BODY_MAX_LENGTH,
            modifier = Modifier.weight(1f),
            titleFocus = titleFocus,
        )
    }
}
