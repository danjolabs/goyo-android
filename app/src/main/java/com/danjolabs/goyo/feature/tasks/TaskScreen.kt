package com.danjolabs.goyo.feature.tasks

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.tasks.TaskState
import com.danjolabs.goyo.feature.tasks.components.TaskMeta
import com.danjolabs.goyo.feature.tasks.components.TreeBody
import com.danjolabs.goyo.feature.tasks.logic.Sequences
import com.danjolabs.goyo.feature.tasks.logic.TaskFormats
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.ui.components.AddRow
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.GoyoIconButton
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuDivider
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.InlineAddKeyboardBar
import com.danjolabs.goyo.ui.components.InlineAddState
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.components.finishAddOnTapOutside
import com.danjolabs.goyo.ui.components.rememberInlineAddState
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo

/**
 * A task's page, full screen with no bottom nav: ← title · Edit · ⋯, then the task's area and deadline as rows
 * (each opens its menu), the description (selectable for copying), and the subtasks under a "Subtasks" label that
 * counts the done ones. Subtasks are plain rows with ↓ arrows between the members of a sequence, "+ Add subtask",
 * and long-press drag to reorder or sequence (see [Sequences]). A tap on one edits its title in the row, where it can
 * also be deleted. Edit opens [TaskEditScreen] for the title and
 * description.
 */
@Composable
fun TaskScreen(taskId: Id, onBack: () -> Unit) {
    val store = LocalGoyoStore.current
    val task = store.tasks.get(taskId) ?: return
    val toaster = LocalToaster.current
    val today = store.today()
    var renaming by rememberSaveable { mutableStateOf<Id?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf<String?>(null) }
    val add = rememberInlineAddState { store.tasks.addSubtask(taskId, it) }
    val rename = rememberInlineAddState(onBack = InlineAddState::cancel) { title ->
        renaming?.let { store.tasks.renameSubtask(taskId, it, title) }
    }

    if (editing) {
        TaskEditScreen(
            task,
            onCancel = { editing = false },
            onSave = { title, description ->
                store.tasks.edit(taskId, title, description)
                editing = false
            },
        )
        return
    }

    PageScaffold(
        header = {
            BackHeader(
                onBack = {
                    rename.finish()
                    onBack()
                },
                title = task.title,
            ) {
                GoyoIconButton(GoyoIcons.Edit, "Edit", {
                    rename.finish()
                    menu = null
                    editing = true
                })
                Box {
                    GoyoIconButton(GoyoIcons.More, "More", {
                        rename.finish()
                        menu = "more"
                    }, selected = menu == "more")
                    GoyoMenu(menu == "more", { menu = null }) {
                        val done = task.state(today) == TaskState.Done
                        GoyoMenuItem(if (done) "Reopen" else "Complete", {
                            menu = null
                            toaster.show(
                                if (done) "Reopened “${task.title}”" else "Completed “${task.title}”",
                                store.tasks.setCompleted(taskId, !done),
                            )
                        }, icon = if (done) GoyoIcons.Reopen else GoyoIcons.Done)
                        if (task.archived) {
                            GoyoMenuItem("Restore", {
                                menu = null
                                toaster.show("Restored “${task.title}”", store.tasks.restore(taskId))
                            }, icon = GoyoIcons.Restore)
                        } else {
                            GoyoMenuItem("Archive", {
                                menu = null
                                toaster.show("Archived “${task.title}”", store.tasks.archive(taskId))
                            }, icon = GoyoIcons.Archive)
                        }
                        GoyoMenuDivider()
                        GoyoMenuItem("Delete", {
                            menu = null
                            val undo = store.tasks.delete(taskId)
                            toaster.deleted("Deleted “${task.title}”", onUndo = undo)
                            onBack()
                        }, icon = GoyoIcons.Delete, danger = true)
                    }
                }
            }
        },
        bottomBar = { if (add.editing) InlineAddKeyboardBar(add) },
    ) {
        // A tap anywhere below the header, outside the row being typed in, finishes adding or renaming.
        Column(Modifier.weight(1f).fillMaxWidth().finishAddOnTapOutside(add, rename)) {
            TreeBody(
                task,
                renaming.takeIf { rename.editing },
                rename,
                onRename = {
                    rename.finish()
                    renaming = it.id
                    rename.text = it.title
                    rename.start()
                },
                top = {
                    TaskMeta(task, menu, { menu = it })
                    TaskDescription(task.note)
                    SubtasksLabel(task.doneCount, task.subtasks.size)
                },
            ) { AddRow("Add subtask", add) }
        }
    }
}

/** The description as plain text, selectable for copying; nothing when there is none. */
@Composable
private fun TaskDescription(description: String) {
    if (description.isBlank()) return
    SelectionContainer {
        Text(
            description,
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            style = Goyo.type.label.copy(lineHeight = 21.7.sp),
            color = Goyo.colors.foreground,
        )
    }
    Hairline()
}

/** "Subtasks", and how many are done ("1 of 4 done") once there are any. */
@Composable
private fun SubtasksLabel(done: Int, total: Int) {
    val c = Goyo.colors
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Subtasks",
            Modifier.weight(1f).semantics {
                heading()
            },
            style = Goyo.type.section,
            color = c.mutedForeground,
        )
        if (total > 0) Text(TaskFormats.progress(done, total), style = Goyo.type.rowTime, color = c.mutedForeground)
    }
}
