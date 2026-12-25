package com.danjolabs.goyo.feature.tasks

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.tasks.Task
import com.danjolabs.goyo.lib.TASK_DESCRIPTION_MAX_LENGTH
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.LocalAppNavigator
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.DiscardChangesDialog
import com.danjolabs.goyo.ui.components.KeyboardBar
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.components.TitleBodyEditor

/**
 * The task's edit screen, full screen, for its title and description ([TaskEditor]). Area, deadline and subtasks are
 * changed on the page itself.
 */
@Composable
internal fun TaskEditScreen(task: Task, onCancel: () -> Unit, onSave: (title: String, description: String) -> Unit) {
    key(task.id) { TaskEditor("Edit", task.title, task.note, onCancel, onSave) }
}

/**
 * The edit screen for a task that doesn't exist yet. Saving opens its page, where it gets its deadline and subtasks;
 * [onClose] leaves the screen.
 */
@Composable
fun TaskCreateScreen(onClose: () -> Unit) {
    val store = LocalGoyoStore.current
    val nav = LocalAppNavigator.current
    val titleFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { titleFocus.requestFocus() }
    TaskEditor("New task", "", "", onCancel = onClose, onSave = { title, description ->
        // Into the area the lists are filtered to, as with +, so that it is in view there.
        val task = store.tasks.add(title.trim(), description.trimEnd(), deadline = null, areaId = store.areaFilter)
        nav.open(Destination.Tasks, OpenRequest.Task(task.id))
        onClose()
    }, titleFocus = titleFocus)
}

/**
 * ← [heading], the title, and the description as plain text taking the height left; Cancel and Save above the
 * keyboard. Save waits for a change and a title that isn't blank. ← and Back with changes ask "Discard changes?"; the
 * draft survives rotation.
 */
@Composable
private fun TaskEditor(
    heading: String,
    initialTitle: String,
    initialDescription: String,
    onCancel: () -> Unit,
    onSave: (title: String, description: String) -> Unit,
    titleFocus: FocusRequester? = null,
) {
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    var description by rememberSaveable { mutableStateOf(initialDescription) }
    val changed = title != initialTitle || description != initialDescription
    // ← and Back ask before throwing changes away; Cancel is the explicit way to.
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val leave = { if (changed) confirmDiscard = true else onCancel() }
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
                onConfirm = { onSave(title, description) },
                confirmLabel = "Save",
                confirmEnabled = changed && title.isNotBlank(),
            )
        },
        toastOffset = 88.dp,
    ) {
        TitleBodyEditor(
            title = title,
            onTitleChange = { title = it },
            body = description,
            onBodyChange = { description = it },
            bodyMaxLength = TASK_DESCRIPTION_MAX_LENGTH,
            modifier = Modifier.weight(1f),
            bodyPlaceholder = "Description",
            titleFocus = titleFocus,
        )
    }
}
