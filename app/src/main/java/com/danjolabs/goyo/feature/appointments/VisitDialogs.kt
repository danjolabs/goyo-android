package com.danjolabs.goyo.feature.appointments

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.Appointment
import com.danjolabs.goyo.data.AppointmentGroup
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.TITLE_MAX_LENGTH
import com.danjolabs.goyo.ui.components.ButtonVariant
import com.danjolabs.goyo.ui.components.GoyoButton
import com.danjolabs.goyo.ui.components.GoyoChip
import com.danjolabs.goyo.ui.components.GoyoIconButton
import com.danjolabs.goyo.ui.components.GoyoTextField
import com.danjolabs.goyo.ui.icons.Lucide
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * The canvas doesn't draw adding or editing a visit, nor editing a group. These are the plainest forms that fit:
 * Material 3 date and time pickers on the theme's neutral scheme, and small dialogs with Goyo's fields and buttons.
 */

/**
 * An empty slot's tap: pick a date (from today on for [Slot.Next], up to today for [Slot.Past]), then a time or
 * "No time". Dismissing either step adds nothing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickVisitFlow(slot: Slot, today: LocalDate, onDone: (LocalDate, LocalTime?) -> Unit, onCancel: () -> Unit) {
    var date by remember { mutableStateOf<LocalDate?>(null) }
    val picked = date
    if (picked == null) {
        DateDialog(
            initial = today,
            selectable = { if (slot == Slot.Next) !it.isBefore(today) else !it.isAfter(today) },
            onPick = { date = it },
            onDismiss = onCancel,
        )
    } else {
        TimeDialog(initial = null, onPick = { onDone(picked, it) }, onDismiss = onCancel)
    }
}

/** A Material 3 date picker in a dialog. [selectable] limits the days that can be picked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateDialog(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit, selectable: (LocalDate) -> Boolean = { true }) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.toUtcMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = selectable(utcTimeMillis.toLocalDate())
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            DialogButton("OK", ButtonVariant.Primary, enabled = state.selectedDateMillis != null) {
                state.selectedDateMillis?.let { onPick(it.toLocalDate()) }
            }
        },
        dismissButton = { DialogButton("Cancel", ButtonVariant.Ghost, onClick = onDismiss) },
        colors = DatePickerDefaults.colors(containerColor = Goyo.colors.card),
    ) {
        DatePicker(state, showModeToggle = false, colors = DatePickerDefaults.colors(containerColor = Goyo.colors.card))
    }
}

/** A 24-hour Material 3 time picker in a dialog, with "No time" for a date-only visit. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeDialog(initial: LocalTime?, onPick: (LocalTime?) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initialHour = initial?.hour ?: 10, initialMinute = initial?.minute ?: 0, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Time", style = Goyo.type.backTitle) },
        text = { TimePicker(state) },
        confirmButton = { DialogButton("OK", ButtonVariant.Primary) { onPick(LocalTime.of(state.hour, state.minute)) } },
        dismissButton = { DialogButton("No time", ButtonVariant.Ghost) { onPick(null) } },
        containerColor = Goyo.colors.card,
        shape = RoundedCornerShape(GoyoDimens.radiusXl),
    )
}

/**
 * Add or edit one visit: its date, an optional time and a note. An existing visit also has Delete (Undo toast).
 * [initial] carries the group and, for a new visit, today's date.
 */
@Composable
internal fun VisitDialog(
    initial: Appointment,
    isNew: Boolean,
    onSave: (Appointment) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var date by remember { mutableStateOf(initial.date) }
    var time by remember { mutableStateOf(initial.time) }
    var note by remember { mutableStateOf(initial.note) }
    var picking by remember { mutableStateOf<String?>(null) }
    val c = Goyo.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "New visit" else "Visit", style = Goyo.type.backTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FieldRow("Date", date.format(LONG_DATE)) { picking = "date" }
                FieldRow("Time", time?.format(HM) ?: "No time", muted = time == null, onClear = time?.let { { time = null } }) { picking = "time" }
                Spacer(Modifier.padding(top = 4.dp))
                GoyoTextField(
                    note, { note = it }, Modifier.fillMaxWidth().heightIn(min = 88.dp),
                    placeholder = "Note", singleLine = false,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
            }
        },
        confirmButton = { DialogButton("Save", ButtonVariant.Primary) { onSave(initial.copy(date = date, time = time, note = note.trim())) } },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isNew) DialogButton("Delete", ButtonVariant.Danger, onClick = onDelete)
                DialogButton("Cancel", ButtonVariant.Ghost, onClick = onDismiss)
            }
        },
        containerColor = c.card,
        shape = RoundedCornerShape(GoyoDimens.radiusXl),
    )
    when (picking) {
        "date" -> DateDialog(date, onPick = { date = it; picking = null }, onDismiss = { picking = null })
        "time" -> TimeDialog(time, onPick = { time = it; picking = null }, onDismiss = { picking = null })
    }
}

/** A label · value row that opens a picker; [onClear] adds an ✕. */
@Composable
private fun FieldRow(label: String, value: String, muted: Boolean = false, onClear: (() -> Unit)? = null, onClick: () -> Unit) {
    val c = Goyo.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = GoyoDimens.targetMin).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.width(56.dp), style = Goyo.type.label, color = c.mutedForeground)
        Text(value, Modifier.weight(1f), style = Goyo.type.control, color = if (muted) c.mutedForeground else c.foreground)
        if (onClear != null) GoyoIconButton(Lucide.X, "Clear $label", onClear, emphasis = false)
    }
}

/** Edit group (⋯): its title and its category. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditGroupDialog(group: AppointmentGroup, onSave: (String, Long) -> Unit, onDismiss: () -> Unit) {
    val store = LocalGoyoStore.current
    var title by remember { mutableStateOf(group.title) }
    var categoryId by remember { mutableStateOf(group.categoryId) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit group", style = Goyo.type.backTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GoyoTextField(title, { title = it }, Modifier.fillMaxWidth(), placeholder = "Title", maxLength = TITLE_MAX_LENGTH)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    store.appointments.categories.forEach { cat ->
                        GoyoChip(cat.name, cat.id == categoryId, { categoryId = cat.id }, leading = { CategoryDot(personaColor(store, cat)) })
                    }
                }
            }
        },
        confirmButton = {
            DialogButton("Save", ButtonVariant.Primary, enabled = title.isNotBlank()) { onSave(title.trim(), categoryId) }
        },
        dismissButton = { DialogButton("Cancel", ButtonVariant.Ghost, onClick = onDismiss) },
        containerColor = Goyo.colors.card,
        shape = RoundedCornerShape(GoyoDimens.radiusXl),
    )
}

@Composable
private fun DialogButton(text: String, variant: ButtonVariant, enabled: Boolean = true, onClick: () -> Unit) {
    GoyoButton(text, onClick, Modifier.heightIn(min = GoyoDimens.targetMin), variant = variant, enabled = enabled)
}

private val LONG_DATE = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH)
private val HM = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

/** Material's date picker works in UTC midnight millis. */
private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
