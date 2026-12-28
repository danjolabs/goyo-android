package com.danjolabs.goyo.feature.appointments.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.appointments.Appointment
import com.danjolabs.goyo.feature.appointments.logic.endLabel
import com.danjolabs.goyo.feature.appointments.logic.movedEnd
import com.danjolabs.goyo.feature.appointments.logic.pickedEnd
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.TITLE_MAX_LENGTH
import com.danjolabs.goyo.lib.VISIT_NOTE_MAX_LENGTH
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.components.ButtonVariant
import com.danjolabs.goyo.ui.components.GoyoButton
import com.danjolabs.goyo.ui.components.GoyoIconButton
import com.danjolabs.goyo.ui.components.GoyoTextField
import com.danjolabs.goyo.ui.components.LimitedField
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.first

/*
 * The canvas doesn't draw adding or editing a visit, nor editing a group. These are the plainest forms that fit:
 * Material 3 date and time pickers on the theme's neutral scheme, and small dialogs with Goyo's fields and buttons.
 */

/**
 * An empty slot's tap: pick a date (from today on for [Slot.Next], up to today for [Slot.Past]), then a time or
 * "No time". A picked time gets the default end ([Appointment.defaultEnd], an hour later, which may be the next
 * day); the visit's dialog can
 * change it. Dismissing either step adds nothing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickVisitFlow(
    slot: Slot,
    today: LocalDate,
    onDone: (date: LocalDate, time: LocalTime?, end: LocalDateTime?) -> Unit,
    onCancel: () -> Unit,
) {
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
        TimeDialog(initial = null, onPick = {
            onDone(picked, it, it?.let { t -> Appointment.defaultEnd(picked.atTime(t)) })
        }, onDismiss = onCancel)
    }
}

/**
 * Add or edit one visit: its date, an optional start time and end, and a note. An existing visit also has Delete
 * (Undo toast). [initial] carries the group and, for a new visit, today's date.
 *
 * The end sits next to the start and shows only once there is a start. It is a date and a time: its day is the
 * start's unless set otherwise, and is shown only when it differs ("23:00 – 01:00 (Fri 12)"). Setting a start where
 * there was none sets the end an hour later ([Appointment.defaultEnd], which may be the next day); moving the start
 * (its time or its date) moves the end with it, keeping the length; clearing the start clears the end. Picking an
 * end time that isn't after the start on the start's day makes it the next day's ([pickedEnd]: 23:00 – 01:00 is
 * overnight); the end's picker has "Change day" for any other day. An end that isn't after the start shows an error
 * and disables Save.
 */
@Composable
internal fun VisitDialog(
    initial: Appointment,
    isNew: Boolean,
    onSave: (Appointment) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val on = rememberWhenState(initial.id, initial.date, initial.time, initial.validEnd)
    var note by rememberSaveable(initial.id) { mutableStateOf(initial.note) }
    val c = Goyo.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "New visit" else "Visit", style = Goyo.type.backTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(GoyoDimens.spaceXs)) {
                WhenRows(on)
                Spacer(Modifier.padding(top = 4.dp))
                LimitedField(note.length, VISIT_NOTE_MAX_LENGTH) {
                    GoyoTextField(
                        note,
                        { note = it },
                        Modifier.fillMaxWidth().heightIn(min = 88.dp),
                        placeholder = "Note",
                        singleLine = false,
                        maxLength = VISIT_NOTE_MAX_LENGTH,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    )
                }
            }
        },
        confirmButton = {
            DialogButton("Save", ButtonVariant.Primary, enabled = on.valid) {
                onSave(initial.copy(date = on.date, time = on.time, endAt = on.end, note = note.trim()))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceMd)) {
                if (!isNew) DialogButton("Delete", ButtonVariant.Danger, onClick = onDelete)
                DialogButton("Cancel", ButtonVariant.Ghost, onClick = onDismiss)
            }
        },
        containerColor = c.card,
        shape = RoundedCornerShape(GoyoDimens.radiusXl),
    )
    WhenPickers(on)
}

/**
 * When a visit is, while a dialog edits it: its [date], start [time] and [end], and which of them is being picked. The
 * rules for the end are on [VisitDialog].
 */
@Stable
internal class WhenState(
    date: MutableState<LocalDate>,
    time: MutableState<LocalTime?>,
    end: MutableState<LocalDateTime?>,
    picking: MutableState<String?>,
) {
    var date by date
    var time by time
    var end by end
    var picking by picking
    val start: LocalDateTime? get() = time?.let(date::atTime)
    val valid: Boolean get() = Appointment.isValidEnd(start, end)
}

@Composable
internal fun rememberWhenState(key: Id?, date: LocalDate, time: LocalTime?, end: LocalDateTime?): WhenState {
    val dateState = rememberSaveable(key) { mutableStateOf(date) }
    val timeState = rememberSaveable(key) { mutableStateOf(time) }
    val endState = rememberSaveable(key) { mutableStateOf(end) }
    val picking = rememberSaveable(key) { mutableStateOf<String?>(null) }
    return remember(dateState, timeState, endState, picking) { WhenState(dateState, timeState, endState, picking) }
}

/** The Date and Time rows; what they open is in [WhenPickers]. */
@Composable
private fun WhenRows(state: WhenState) {
    FieldRow("Date", Formats.fullWeekdayDate(state.date)) { state.picking = "date" }
    TimeRow(
        start = state.time,
        end = state.end?.let { endLabel(state.date, it) },
        error = !state.valid,
        onPickStart = { state.picking = "time" },
        onPickEnd = { state.picking = "end" },
        onClear = {
            state.time = null
            state.end = null
        },
    )
    if (!state.valid) {
        Text("The end must be after the start.", style = Goyo.type.caption, color = Goyo.colors.destructive)
    }
}

/** The dialogs that change [state]; they go next to the dialog with the rows, not in it. */
@Composable
private fun WhenPickers(state: WhenState) {
    val date = state.date
    val time = state.time
    val end = state.end
    val start = state.start
    when (state.picking) {
        "date" -> DateDialog(
            date,
            onPick = { picked ->
                state.end = movedEnd(start, end, time?.let(picked::atTime))
                state.date = picked
                state.picking = null
            },
            onDismiss = { state.picking = null },
        )

        "time" -> TimeDialog(
            time,
            onPick = { picked ->
                state.end = movedEnd(start, end, picked?.let(date::atTime))
                state.time = picked
                state.picking = null
            },
            onDismiss = { state.picking = null },
        )

        "end" -> TimeDialog(
            end?.toLocalTime(),
            onPick = { picked ->
                state.end = if (picked == null || start == null) {
                    null
                } else {
                    pickedEnd(
                        start,
                        end?.toLocalDate() ?: date,
                        picked,
                    )
                }
                state.picking = null
            },
            onDismiss = { state.picking = null },
            title = "End",
            noneLabel = "No end",
            fallback = start?.let(Appointment::defaultEnd)?.toLocalTime() ?: LocalTime.of(11, 0),
            extra = "Change day" to { state.picking = "endDay" },
        )

        "endDay" -> DateDialog(
            end?.toLocalDate() ?: date,
            onPick = { picked ->
                val at = end?.toLocalTime() ?: start?.let(Appointment::defaultEnd)?.toLocalTime() ?: LocalTime.of(11, 0)
                state.end = picked.atTime(at)
                state.picking = null
            },
            onDismiss = { state.picking = null },
            selectable = { !it.isBefore(date) },
        )
    }
}

/**
 * A first appointment in one step: a title, a date and a time. [onAdd] gets what the group and its visit need; the
 * times are as in [VisitDialog].
 */
@Composable
internal fun NewAppointmentDialog(
    onAdd: (title: String, date: LocalDate, time: LocalTime?, end: LocalDateTime?) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    val on = rememberWhenState(null, LocalGoyoStore.current.today(), null, null)
    val titleFocus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New appointment", style = Goyo.type.backTitle) },
        text = {
            // In the dialog's own content, which is composed after what is around it. The keyboard only comes up for a
            // window that has focus.
            val window = LocalWindowInfo.current
            LaunchedEffect(Unit) {
                snapshotFlow { window.isWindowFocused }.first { it }
                titleFocus.requestFocus()
            }
            NewAppointmentFields(title, { title = it }, on, Modifier.focusRequester(titleFocus))
        },
        confirmButton = {
            DialogButton("Add", ButtonVariant.Primary, enabled = title.isNotBlank() && on.valid) {
                onAdd(title.trim(), on.date, on.time, on.end)
            }
        },
        dismissButton = { DialogButton("Cancel", ButtonVariant.Ghost, onClick = onDismiss) },
        containerColor = Goyo.colors.card,
        shape = RoundedCornerShape(GoyoDimens.radiusXl),
    )
    WhenPickers(on)
}

@Composable
internal fun NewAppointmentFields(
    title: String,
    onTitle: (String) -> Unit,
    state: WhenState,
    titleModifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GoyoDimens.spaceXs)) {
        GoyoTextField(
            title,
            onTitle,
            titleModifier.fillMaxWidth(),
            placeholder = "Title",
            maxLength = TITLE_MAX_LENGTH,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        WhenRows(state)
    }
}

/** The label column of [FieldRow] and [TimeRow], whose values start on the same line. */
private val labelWidth @Composable get() = 56.dp * minOf(Goyo.textScale, 1.4f)

/** Around each time, so its tap target is wider than its text. */
private val TIME_PADDING = 4.dp

/**
 * "Time  15:00 – 16:00  ✕": the start and, once there is one, the end ([endLabel]) next to it, each opening its own
 * picker. With no end it reads "No end", muted. The ✕ clears both. [error] marks the end red.
 */
@Composable
private fun TimeRow(
    start: LocalTime?,
    end: String?,
    error: Boolean,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit,
    onClear: () -> Unit,
) {
    val c = Goyo.colors
    Row(Modifier.fillMaxWidth().heightIn(min = GoyoDimens.targetMin), verticalAlignment = Alignment.CenterVertically) {
        Text("Time", Modifier.width(labelWidth - TIME_PADDING), style = Goyo.type.label, color = c.mutedForeground)
        FlowRow(Modifier.weight(1f), itemVerticalAlignment = Alignment.CenterVertically) {
            TimeValue(
                start?.format(HM) ?: "No time",
                muted = start == null,
                label = "Start time",
                onClick = onPickStart,
            )
            if (start != null) {
                Text(
                    "–",
                    Modifier.padding(horizontal = TIME_PADDING),
                    style = Goyo.type.control,
                    color = c.mutedForeground,
                )
                TimeValue(
                    end ?: "No end",
                    muted = end == null,
                    label = "End",
                    onClick = onPickEnd,
                    color = if (error) c.destructive else null,
                )
            }
        }
        if (start != null) GoyoIconButton(GoyoIcons.Close, "Clear Time", onClear, emphasis = false)
    }
}

/** One tappable time in [TimeRow]. */
@Composable
private fun TimeValue(text: String, muted: Boolean, label: String, onClick: () -> Unit, color: Color? = null) {
    val c = Goyo.colors
    Text(
        text,
        Modifier
            .heightIn(min = GoyoDimens.targetMin)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .wrapContentHeight()
            .padding(horizontal = TIME_PADDING),
        style = Goyo.type.controlFigures,
        color = color ?: if (muted) c.mutedForeground else c.foreground,
    )
}

/** A label · value row that opens a picker; [onClear] adds an ✕. */
@Composable
internal fun FieldRow(
    label: String,
    value: String,
    muted: Boolean = false,
    onClear: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val c = Goyo.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = GoyoDimens.targetMin).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.width(labelWidth), style = Goyo.type.label, color = c.mutedForeground)
        Text(
            value,
            Modifier.weight(1f),
            style = Goyo.type.control,
            color = if (muted) c.mutedForeground else c.foreground,
        )
        if (onClear != null) GoyoIconButton(GoyoIcons.Close, "Clear $label", onClear, emphasis = false)
    }
}

@Composable
internal fun DialogButton(text: String, variant: ButtonVariant, enabled: Boolean = true, onClick: () -> Unit) {
    GoyoButton(text, onClick, Modifier.heightIn(min = GoyoDimens.targetMin), variant = variant, enabled = enabled)
}

internal val HM = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
internal val WEEKDAY_DAY = DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH)
