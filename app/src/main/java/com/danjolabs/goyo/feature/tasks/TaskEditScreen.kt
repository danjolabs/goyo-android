package com.danjolabs.goyo.feature.tasks

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.tasks.Task
import com.danjolabs.goyo.lib.TASK_DESCRIPTION_MAX_LENGTH
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.DiscardChangesDialog
import com.danjolabs.goyo.ui.components.KeyboardBar
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.components.TitleBodyEditor

/**
 * The task's edit screen, full screen: ← Edit, the title, and the description as plain text taking the height left;
 * Cancel and Save above the keyboard. Save waits for a change and a title that isn't blank. ← and Back with changes
 * ask "Discard changes?"; the draft survives rotation. Area, deadline and subtasks are changed on the page itself.
 */
@Composable
internal fun TaskEditScreen(task: Task, onCancel: () -> Unit, onSave: (title: String, description: String) -> Unit) {
    var title by rememberSaveable(task.id) { mutableStateOf(task.title) }
    var description by rememberSaveable(task.id) { mutableStateOf(task.note) }
    val changed = title != task.title || description != task.note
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
        header = { BackHeader(leave, title = "Edit") },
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
        )
    }
}
