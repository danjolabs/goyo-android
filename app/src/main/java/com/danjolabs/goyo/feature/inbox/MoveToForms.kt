package com.danjolabs.goyo.feature.inbox

import com.danjolabs.goyo.data.model.AppointmentCategory
import com.danjolabs.goyo.data.model.Persona
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.model.Id
import com.danjolabs.goyo.data.model.InboxItem
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.model.TITLE_MAX_LENGTH
import com.danjolabs.goyo.feature.appointments.AppointmentFormats
import com.danjolabs.goyo.feature.appointments.CategoryDot
import com.danjolabs.goyo.feature.appointments.DateDialog
import com.danjolabs.goyo.feature.appointments.FieldRow
import com.danjolabs.goyo.feature.appointments.personaColor
import com.danjolabs.goyo.feature.tasks.DeadlineDialog
import com.danjolabs.goyo.feature.tasks.TaskLists
import com.danjolabs.goyo.ui.components.ButtonVariant
import com.danjolabs.goyo.ui.components.GoyoButton
import com.danjolabs.goyo.ui.components.GoyoChip
import com.danjolabs.goyo.ui.components.GoyoTextField
import com.danjolabs.goyo.ui.components.PersonaDot
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import java.time.LocalDate

/*
 * Move to forms. The canvas doesn't draw them (handoff §4 leaves the Move to panels open), so they follow the
 * appointments' Edit group dialog: a title field prefilled from the item, chips, and Cancel · Move. Memo uses the
 * memo editor instead (MoveToMemo in InboxScreen). Each form calls [onMove] with the undo for the toast.
 */

/** Move to → Task: the title, a persona (the list's filter, else the default) and an optional deadline day. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MoveToTaskDialog(item: InboxItem, onMove: (undo: () -> Unit) -> Unit, onDismiss: () -> Unit) {
    val store = LocalGoyoStore.current
    val today = store.today()
    var title by rememberSaveable(item.id) { mutableStateOf(item.title) }
    var personaId by rememberSaveable(item.id) {
        mutableStateOf(store.personaFilter?.takeIf { store.tasks.persona(it) != null } ?: store.tasks.defaultPersona.id)
    }
    var deadline by rememberSaveable(item.id) { mutableStateOf<LocalDate?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    MoveDialog(
        title = "Move to Tasks",
        canMove = title.isNotBlank(),
        onMove = { onMove(store.inbox.moveToTask(item.id, title.trim(), personaId, deadline)) },
        onDismiss = onDismiss,
    ) {
        GoyoTextField(title, { title = it }, Modifier.fillMaxWidth(), placeholder = "Title", maxLength = TITLE_MAX_LENGTH)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            store.tasks.personas.forEach { p ->
                GoyoChip(p.name, p.id == personaId, { personaId = p.id }, leading = { PersonaDot(p.color) })
            }
        }
        FieldRow(
            "Due", deadline?.let { TaskLists.deadlineChip(it, today) } ?: "No deadline", muted = deadline == null,
            onClear = deadline?.let { { deadline = null } },
        ) { picking = true }
    }
    if (picking) {
        DeadlineDialog(deadline ?: today, { deadline = it; picking = false }, { picking = false })
    }
}

/**
 * Move to → Appointment (spec §4: a group and a date at triage): a new group's title, its category, and an
 * optional first visit whose note is the item's body. With no categories yet, it asks for a new one's name.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MoveToAppointmentDialog(item: InboxItem, onMove: (undo: () -> Unit) -> Unit, onDismiss: () -> Unit) {
    val store = LocalGoyoStore.current
    val appts = store.appointments
    val today = store.today()
    var title by rememberSaveable(item.id) { mutableStateOf(item.title) }
    var categoryId by rememberSaveable(item.id) {
        mutableStateOf<Id?>(appts.categories.firstOrNull { c -> store.personaFilter == null || c.personaId == store.personaFilter }?.id)
    }
    var newCategory by rememberSaveable(item.id) { mutableStateOf("") }
    var date by rememberSaveable(item.id) { mutableStateOf<LocalDate?>(null) }
    var note by rememberSaveable(item.id) { mutableStateOf(item.body) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val needsCategory = appts.categories.isEmpty()
    MoveDialog(
        title = "Move to Appointments",
        canMove = title.isNotBlank() && (if (needsCategory) newCategory.isNotBlank() else categoryId != null),
        onMove = {
            onMove(
                store.inbox.moveToAppointment(
                    item.id, title.trim(), categoryId.takeUnless { needsCategory }, newCategory.takeIf { needsCategory },
                    date, note.trim(),
                ),
            )
        },
        onDismiss = onDismiss,
    ) {
        GoyoTextField(title, { title = it }, Modifier.fillMaxWidth(), placeholder = "Group title", maxLength = TITLE_MAX_LENGTH)
        if (needsCategory) {
            GoyoTextField(newCategory, { newCategory = it }, Modifier.fillMaxWidth(), placeholder = "New category", maxLength = TITLE_MAX_LENGTH)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                appts.categories.forEach { cat ->
                    GoyoChip(cat.name, cat.id == categoryId, { categoryId = cat.id }, leading = { CategoryDot(personaColor(store, cat)) })
                }
            }
        }
        FieldRow(
            "Visit", date?.let { AppointmentFormats.day(it, today) } ?: "Not scheduled", muted = date == null,
            onClear = date?.let { { date = null } },
        ) { picking = true }
        if (date != null) {
            GoyoTextField(note, { note = it }, Modifier.fillMaxWidth(), placeholder = "Note", singleLine = false)
        } else if (item.body.isNotBlank()) {
            Text("Pick a visit date to keep the note with it.", style = Goyo.type.rowMeta, color = Goyo.colors.mutedForeground)
        }
    }
    if (picking) {
        DateDialog(date ?: today, { date = it; picking = false }, { picking = false })
    }
}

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
        text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { content() } },
        confirmButton = {
            GoyoButton("Move", onMove, Modifier.heightIn(min = GoyoDimens.targetMin), variant = ButtonVariant.Primary, enabled = canMove)
        },
        dismissButton = {
            GoyoButton("Cancel", onDismiss, Modifier.heightIn(min = GoyoDimens.targetMin), variant = ButtonVariant.Ghost)
        },
        containerColor = Goyo.colors.card,
        shape = RoundedCornerShape(GoyoDimens.radiusXl),
    )
}
