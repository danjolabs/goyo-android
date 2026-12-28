package com.danjolabs.goyo.feature.inbox.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.inbox.InboxItem
import com.danjolabs.goyo.feature.appointments.components.CategoryDot
import com.danjolabs.goyo.feature.appointments.components.DateDialog
import com.danjolabs.goyo.feature.appointments.components.FieldRow
import com.danjolabs.goyo.feature.appointments.components.areaColor
import com.danjolabs.goyo.feature.inbox.InboxScreen
import com.danjolabs.goyo.feature.tasks.components.DeadlineDialog
import com.danjolabs.goyo.lib.MEMO_TEXT_MAX_LENGTH
import com.danjolabs.goyo.lib.TASK_DESCRIPTION_MAX_LENGTH
import com.danjolabs.goyo.lib.TITLE_MAX_LENGTH
import com.danjolabs.goyo.lib.VISIT_NOTE_MAX_LENGTH
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.components.AreaDot
import com.danjolabs.goyo.ui.components.ButtonVariant
import com.danjolabs.goyo.ui.components.ChipFlow
import com.danjolabs.goyo.ui.components.GoyoButton
import com.danjolabs.goyo.ui.components.GoyoChip
import com.danjolabs.goyo.ui.components.GoyoTextField
import com.danjolabs.goyo.ui.components.LimitedField
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import java.time.LocalDate

/*
 * Move to forms. The canvas doesn't draw them (handoff §4 leaves the Move to panels open), so they follow the
 * appointments' Edit group dialog: a title field prefilled from the item, chips, and Cancel · Move. Each form calls
 * [onMove] with the undo for the toast.
 */

/** Move to → Task: the title, an area, the default one at first, and an optional deadline day. */
@Composable
internal fun MoveToTaskDialog(item: InboxItem, onMove: (undo: () -> Unit) -> Unit, onDismiss: () -> Unit) {
    val store = LocalGoyoStore.current
    val today = store.today()
    var title by rememberSaveable(item.id) { mutableStateOf(item.title) }
    var areaId by rememberSaveable(item.id) {
        mutableStateOf(store.areas.default.id)
    }
    var deadline by rememberSaveable(item.id) { mutableStateOf<LocalDate?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    MoveDialog(
        title = "Move to Tasks",
        canMove = title.isNotBlank() && item.body.length <= TASK_DESCRIPTION_MAX_LENGTH,
        onMove = { onMove(store.inbox.moveToTask(item.id, title.trim(), areaId, deadline)) },
        onDismiss = onDismiss,
    ) {
        GoyoTextField(title, {
            title = it
        }, Modifier.fillMaxWidth(), placeholder = "Title", maxLength = TITLE_MAX_LENGTH)
        ChipFlow {
            store.areas.items.forEach { p ->
                GoyoChip(p.name, p.id == areaId, { areaId = p.id }, leading = { AreaDot(p.color) })
            }
        }
        FieldRow(
            "Due",
            deadline?.let { Formats.weekdayDate(it, today) } ?: "No deadline",
            muted = deadline == null,
            onClear = deadline?.let { { deadline = null } },
        ) { picking = true }
        if (item.body.length > TASK_DESCRIPTION_MAX_LENGTH) {
            Text(
                "The text is %,d characters, and a task holds %,d. Shorten it first, or move it to Memos."
                    .format(item.body.length, TASK_DESCRIPTION_MAX_LENGTH),
                style = Goyo.type.caption,
                color = Goyo.colors.destructive,
            )
        }
    }
    if (picking) {
        DeadlineDialog(deadline ?: today, {
            deadline = it
            picking = false
        }, { picking = false })
    }
}

/**
 * Move to → Appointment (a group and a date at triage): a new group's title, its category, and an
 * optional first visit whose note is the item's body. With no categories yet, it asks for a new one's name.
 */
@Composable
internal fun MoveToAppointmentDialog(item: InboxItem, onMove: (undo: () -> Unit) -> Unit, onDismiss: () -> Unit) {
    val store = LocalGoyoStore.current
    val appts = store.appointments
    val today = store.today()
    var title by rememberSaveable(item.id) { mutableStateOf(item.title) }
    var categoryId by rememberSaveable(item.id) {
        val default = store.areas.default.id
        mutableStateOf((appts.categories.firstOrNull { it.areaId == default } ?: appts.categories.firstOrNull())?.id)
    }
    var newCategory by rememberSaveable(item.id) { mutableStateOf("") }
    var date by rememberSaveable(item.id) { mutableStateOf<LocalDate?>(null) }
    var note by rememberSaveable(item.id) { mutableStateOf(item.body) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val needsCategory = appts.categories.isEmpty()
    MoveDialog(
        title = "Move to Appointments",
        canMove = title.isNotBlank() && (if (needsCategory) newCategory.isNotBlank() else categoryId != null) &&
            (date == null || note.trim().length <= VISIT_NOTE_MAX_LENGTH),
        onMove = {
            onMove(
                store.inbox.moveToAppointment(
                    item.id,
                    title.trim(),
                    categoryId.takeUnless {
                        needsCategory
                    },
                    newCategory.takeIf { needsCategory },
                    date,
                    note.trim(),
                ),
            )
        },
        onDismiss = onDismiss,
    ) {
        GoyoTextField(title, {
            title = it
        }, Modifier.fillMaxWidth(), placeholder = "Group title", maxLength = TITLE_MAX_LENGTH)
        if (needsCategory) {
            GoyoTextField(newCategory, {
                newCategory = it
            }, Modifier.fillMaxWidth(), placeholder = "New category", maxLength = TITLE_MAX_LENGTH)
        } else {
            ChipFlow {
                appts.categories.forEach { cat ->
                    GoyoChip(cat.name, cat.id == categoryId, {
                        categoryId = cat.id
                    }, leading = { CategoryDot(areaColor(store, cat)) })
                }
            }
        }
        FieldRow(
            "Visit",
            date?.let { Formats.weekdayDate(it, today) } ?: "Not scheduled",
            muted = date == null,
            onClear = date?.let { { date = null } },
        ) { picking = true }
        if (date != null) {
            LimitedField(note.length, VISIT_NOTE_MAX_LENGTH) {
                GoyoTextField(note, {
                    note = it
                }, Modifier.fillMaxWidth(), placeholder = "Note", singleLine = false, maxLength = VISIT_NOTE_MAX_LENGTH)
            }
        } else if (item.body.isNotBlank()) {
            Text(
                "Pick a visit date to keep the note with it.",
                style = Goyo.type.rowMeta,
                color = Goyo.colors.mutedForeground,
            )
        }
    }
    if (picking) {
        DateDialog(date ?: today, {
            date = it
            picking = false
        }, { picking = false })
    }
}

/** Move to → Memo: the title and the item's text, which is parsed into fields and a description on Move. */
@Composable
internal fun MoveToMemoDialog(item: InboxItem, onMove: (undo: () -> Unit) -> Unit, onDismiss: () -> Unit) {
    val store = LocalGoyoStore.current
    var title by rememberSaveable(item.id) { mutableStateOf(item.title) }
    var text by rememberSaveable(item.id) { mutableStateOf(item.body) }
    MoveDialog(
        title = "Move to Memos",
        canMove = title.isNotBlank() && text.length <= MEMO_TEXT_MAX_LENGTH,
        onMove = { onMove(store.inbox.moveToMemo(item.id, store.memos.draft(title.trim(), text))) },
        onDismiss = onDismiss,
    ) {
        // Large text above a keyboard leaves less room than even a short text field needs, so the form scrolls too.
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(vertical = FOCUS_RING),
            verticalArrangement = Arrangement.spacedBy(GoyoDimens.spaceLg),
        ) {
            GoyoTextField(title, {
                title = it
            }, Modifier.fillMaxWidth(), placeholder = "Title", maxLength = TITLE_MAX_LENGTH)
            LimitedField(text.length, MEMO_TEXT_MAX_LENGTH) {
                GoyoTextField(
                    text,
                    { text = it },
                    Modifier.fillMaxWidth().heightIn(min = 88.dp, max = 160.dp),
                    placeholder = "Text",
                    singleLine = false,
                    maxLength = MEMO_TEXT_MAX_LENGTH,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
            }
            Text(
                "A line like “Network: studio-5G” becomes a field.",
                style = Goyo.type.rowMeta,
                color = Goyo.colors.mutedForeground,
            )
        }
    }
}

/** Room for a focused field's ring, which the scrolling form would cut off at its top and bottom. */
private val FOCUS_RING = 3.dp

/** The Move to dialogs' frame, in the app's dialog style: [content] stacked, then Cancel · Move. */
@Composable
private fun MoveDialog(
    title: String,
    canMove: Boolean,
    onMove: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = Goyo.type.backTitle) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(GoyoDimens.spaceLg)) { content() } },
        confirmButton = {
            GoyoButton(
                "Move",
                onMove,
                Modifier.heightIn(min = GoyoDimens.targetMin),
                variant = ButtonVariant.Primary,
                enabled = canMove,
            )
        },
        dismissButton = {
            GoyoButton(
                "Cancel",
                onDismiss,
                Modifier.heightIn(min = GoyoDimens.targetMin),
                variant = ButtonVariant.Ghost,
            )
        },
        containerColor = Goyo.colors.card,
        shape = RoundedCornerShape(GoyoDimens.radiusXl),
    )
}
