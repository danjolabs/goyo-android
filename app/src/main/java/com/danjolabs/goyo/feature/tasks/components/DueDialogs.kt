package com.danjolabs.goyo.feature.tasks.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.danjolabs.goyo.ui.components.ButtonVariant
import com.danjolabs.goyo.ui.components.GoyoButton
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/*
 * The canvas doesn't draw picking a deadline day or a due time. These are the same plain Material 3 pickers as the
 * appointments' visit dialogs, on the theme's card colour with Goyo's buttons.
 */

/** The deadline day: a Material 3 date picker in a dialog, starting at [initial]. Any day can be picked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeadlineDialog(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            DialogButton("OK", ButtonVariant.Primary, enabled = state.selectedDateMillis != null) {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
            }
        },
        dismissButton = { DialogButton("Cancel", ButtonVariant.Ghost, onClick = onDismiss) },
        colors = DatePickerDefaults.colors(containerColor = Goyo.colors.card),
    ) {
        DatePicker(state, showModeToggle = false, colors = DatePickerDefaults.colors(containerColor = Goyo.colors.card))
    }
}

/**
 * The due time: a 24-hour Material 3 time picker in a dialog, starting at [initial] (else 17:00). "No time" picks
 * none, so the task is due any time that day.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DueTimeDialog(initial: LocalTime?, onPick: (LocalTime?) -> Unit, onDismiss: () -> Unit) {
    val start = initial ?: LocalTime.of(17, 0)
    val state = rememberTimePickerState(initialHour = start.hour, initialMinute = start.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Due time", style = Goyo.type.backTitle) },
        text = { TimePicker(state) },
        confirmButton = {
            DialogButton("OK", ButtonVariant.Primary) { onPick(LocalTime.of(state.hour, state.minute)) }
        },
        dismissButton = { DialogButton("No time", ButtonVariant.Ghost) { onPick(null) } },
        containerColor = Goyo.colors.card,
        shape = RoundedCornerShape(GoyoDimens.radiusXl),
    )
}

@Composable
private fun DialogButton(text: String, variant: ButtonVariant, enabled: Boolean = true, onClick: () -> Unit) {
    GoyoButton(text, onClick, Modifier.heightIn(min = GoyoDimens.targetMin), variant = variant, enabled = enabled)
}
