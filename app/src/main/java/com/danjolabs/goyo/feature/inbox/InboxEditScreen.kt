package com.danjolabs.goyo.feature.inbox

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.inbox.InboxItem
import com.danjolabs.goyo.lib.INBOX_BODY_MAX_LENGTH
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.LocalAppNavigator
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.ui.components.DiscardChangesDialog
import com.danjolabs.goyo.ui.components.KeyboardBar
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.components.TitleBodyEditor
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/**
 * The edit screen, full screen. [onDone] gets the edited item, or null for Cancel and Back. See [InboxEditor].
 */
@Composable
internal fun InboxEditScreen(item: InboxItem, onDone: (InboxItem?) -> Unit) {
    key(item.id) {
        InboxEditor("Edit", item.title, item.body, onCancel = { onDone(null) }) { title, body ->
            onDone(item.copy(title = title, body = body))
        }
    }
}

/** The edit screen for an item that doesn't exist yet. Saving opens it on the Inbox; [onClose] leaves the screen. */
@Composable
fun InboxCreateScreen(onClose: () -> Unit) {
    val store = LocalGoyoStore.current
    val nav = LocalAppNavigator.current
    InboxEditor("New inbox item", "", "", onCancel = onClose) { title, body ->
        nav.open(Destination.Inbox, OpenRequest.InboxItem(store.inbox.add(title, body).id))
        onClose()
    }
}

/**
 * [heading] alone in the header (no buttons); the title and a body that takes the height left; Cancel and Save in the
 * bar above the keyboard. A title can't be empty, so Save waits for one, and for a change. Back with changes asks
 * "Discard changes?".
 */
@Composable
private fun InboxEditor(
    heading: String,
    initialTitle: String,
    initialBody: String,
    onCancel: () -> Unit,
    onSave: (title: String, body: String) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    var body by rememberSaveable { mutableStateOf(initialBody) }
    val titleFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { titleFocus.requestFocus() }
    val changed = title != initialTitle || body != initialBody
    // Back asks before throwing changes away; Cancel is the explicit way to.
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    BackHandler { if (changed) confirmDiscard = true else onCancel() }
    if (confirmDiscard) {
        DiscardChangesDialog(onDiscard = {
            confirmDiscard = false
            onCancel()
        }, onKeepEditing = { confirmDiscard = false })
    }
    PageScaffold(
        header = {
            // `ihead(heading, "", 12 px spacer)`: the title starts 20 dp in.
            Box(
                Modifier.fillMaxWidth().heightIn(min = GoyoDimens.headerHeight).padding(start = 20.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    heading,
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
                onCancel = onCancel,
                onConfirm = { onSave(title.trim(), body.trimEnd()) },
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
