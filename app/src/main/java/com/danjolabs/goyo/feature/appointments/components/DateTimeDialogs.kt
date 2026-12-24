package com.danjolabs.goyo.feature.appointments.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.ui.components.ButtonVariant
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** A Material 3 date picker in a dialog. [selectable] limits the days that can be picked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateDialog(
    initial: LocalDate,
    onPick: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
    selectable: (LocalDate) -> Boolean = { true },
) {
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

/**
 * A 24-hour Material 3 time picker in a dialog, starting at [initial] (else [fallback]), with [noneLabel] ("No time"
 * for a date-only visit, "No end" for one without an end) to pick none, and an optional [extra] button (the end's
 * "Change day").
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeDialog(
    initial: LocalTime?,
    onPick: (LocalTime?) -> Unit,
    onDismiss: () -> Unit,
    title: String = "Time",
    noneLabel: String = "No time",
    fallback: LocalTime = LocalTime.of(10, 0),
    extra: Pair<String, () -> Unit>? = null,
) {
    val start = initial ?: fallback
    val state = rememberTimePickerState(initialHour = start.hour, initialMinute = start.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = Goyo.type.backTitle) },
        text = { TimePicker(state) },
        confirmButton = {
            DialogButton("OK", ButtonVariant.Primary) { onPick(LocalTime.of(state.hour, state.minute)) }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                extra?.let { (label, onClick) -> DialogButton(label, ButtonVariant.Ghost, onClick = onClick) }
                DialogButton(noneLabel, ButtonVariant.Ghost) { onPick(null) }
            }
        },
        containerColor = Goyo.colors.card,
        shape = RoundedCornerShape(GoyoDimens.radiusXl),
    )
}

/** Material's date picker works in UTC midnight millis. */
private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
internal fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
