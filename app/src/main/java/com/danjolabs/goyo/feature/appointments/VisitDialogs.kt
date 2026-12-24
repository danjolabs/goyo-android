package com.danjolabs.goyo.feature.appointments

import com.danjolabs.goyo.data.model.VISIT_NOTE_MAX_LENGTH
import com.danjolabs.goyo.ui.components.LimitNote
import com.danjolabs.goyo.data.model.AppointmentCategory
import androidx.compose.runtime.saveable.rememberSaveable
import com.danjolabs.goyo.data.model.Id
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
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.model.Appointment
import com.danjolabs.goyo.data.model.AppointmentGroup
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.model.TITLE_MAX_LENGTH
import com.danjolabs.goyo.ui.components.ButtonVariant
import com.danjolabs.goyo.ui.components.GoyoButton
import com.danjolabs.goyo.ui.components.GoyoChip
import com.danjolabs.goyo.ui.components.GoyoIconButton
import com.danjolabs.goyo.ui.components.GoyoTextField
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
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
        TimeDialog(initial = null, onPick = { onDone(picked, it, it?.let { t -> Appointment.defaultEnd(picked.atTime(t)) }) }, onDismiss = onCancel)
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
        confirmButton = { DialogButton("OK", ButtonVariant.Primary) { onPick(LocalTime.of(state.hour, state.minute)) } },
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
    var date by rememberSaveable(initial.id) { mutableStateOf(initial.date) }
    var time by rememberSaveable(initial.id) { mutableStateOf(initial.time) }
    var end by rememberSaveable(initial.id) { mutableStateOf(initial.validEnd) }
    val start = time?.let(date::atTime)
    val endValid = Appointment.isValidEnd(start, end)
    var note by rememberSaveable(initial.id) { mutableStateOf(initial.note) }
    var picking by rememberSaveable(initial.id) { mutableStateOf<String?>(null) }
    val c = Goyo.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "New visit" else "Visit", style = Goyo.type.backTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FieldRow("Date", date.format(LONG_DATE)) { picking = "date" }
                TimeRow(
                    start = time,
                    end = end?.let { endLabel(date, it) },
                    error = !endValid,
                    onPickStart = { picking = "time" },
                    onPickEnd = { picking = "end" },
                    onClear = { time = null; end = null },
                )
                if (!endValid) {
                    Text("The end must be after the start.", style = Goyo.type.caption, color = c.destructive)
                }
                Spacer(Modifier.padding(top = 4.dp))
                GoyoTextField(
                    note, { note = it }, Modifier.fillMaxWidth().heightIn(min = 88.dp),
                    placeholder = "Note", singleLine = false, maxLength = VISIT_NOTE_MAX_LENGTH,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                LimitNote(note.length, VISIT_NOTE_MAX_LENGTH)
            }
        },
        confirmButton = {
            DialogButton("Save", ButtonVariant.Primary, enabled = endValid) {
                onSave(initial.copy(date = date, time = time, endAt = end, note = note.trim()))
            }
        },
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
        "date" -> DateDialog(
            date,
            onPick = { picked ->
                end = movedEnd(start, end, time?.let(picked::atTime))
                date = picked
                picking = null
            },
            onDismiss = { picking = null },
        )
        "time" -> TimeDialog(
            time,
            onPick = { picked ->
                end = movedEnd(start, end, picked?.let(date::atTime))
                time = picked
                picking = null
            },
            onDismiss = { picking = null },
        )
        "end" -> TimeDialog(
            end?.toLocalTime(),
            onPick = { picked ->
                end = if (picked == null || start == null) null else pickedEnd(start, end?.toLocalDate() ?: date, picked)
                picking = null
            },
            onDismiss = { picking = null },
            title = "End",
            noneLabel = "No end",
            fallback = start?.let(Appointment::defaultEnd)?.toLocalTime() ?: LocalTime.of(11, 0),
            extra = "Change day" to { picking = "endDay" },
        )
        "endDay" -> DateDialog(
            end?.toLocalDate() ?: date,
            onPick = { picked ->
                val at = end?.toLocalTime() ?: start?.let(Appointment::defaultEnd)?.toLocalTime() ?: LocalTime.of(11, 0)
                end = picked.atTime(at)
                picking = null
            },
            onDismiss = { picking = null },
            selectable = { !it.isBefore(date) },
        )
    }
}

/**
 * The end after the start moves from [oldStart] to [newStart] (a new time or a new date): none without a start;
 * the default end for a first start; else the same length later, which may cross midnight. An end that wasn't after
 * the old start stays.
 */
internal fun movedEnd(oldStart: LocalDateTime?, oldEnd: LocalDateTime?, newStart: LocalDateTime?): LocalDateTime? {
    if (newStart == null) return null
    if (oldStart == null) return Appointment.defaultEnd(newStart)
    if (oldEnd == null || !oldEnd.isAfter(oldStart)) return oldEnd
    return newStart.plus(Duration.between(oldStart, oldEnd))
}

/**
 * The end when [time] is picked for it, on [day] (the end's current day, else the start's). On the start's day, a
 * time that isn't after the start means the next day (23:00 – 01:00 runs overnight).
 */
internal fun pickedEnd(start: LocalDateTime, day: LocalDate, time: LocalTime): LocalDateTime {
    val end = day.atTime(time)
    return if (day == start.toLocalDate() && !end.isAfter(start)) end.plusDays(1) else end
}

/** The end as the time row shows it: "01:00", with its day when that isn't [startDay]'s ("01:00 (Fri 12)"). */
internal fun endLabel(startDay: LocalDate, end: LocalDateTime): String =
    end.format(HM) + if (end.toLocalDate() != startDay) " (" + end.format(WEEKDAY_DAY) + ")" else ""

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
        Text("Time", Modifier.width(56.dp), style = Goyo.type.label, color = c.mutedForeground)
        TimeValue(start?.format(HM) ?: "No time", muted = start == null, label = "Start time", onClick = onPickStart)
        if (start != null) {
            Text("–", Modifier.padding(horizontal = 4.dp), style = Goyo.type.control, color = c.mutedForeground)
            TimeValue(
                end ?: "No end", muted = end == null, label = "End", onClick = onPickEnd,
                color = if (error) c.destructive else null,
            )
        }
        Spacer(Modifier.weight(1f))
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
            .padding(horizontal = 4.dp),
        style = Goyo.type.control.copy(fontFeatureSettings = "tnum"),
        color = color ?: if (muted) c.mutedForeground else c.foreground,
    )
}

/** A label · value row that opens a picker; [onClear] adds an ✕. */
@Composable
internal fun FieldRow(label: String, value: String, muted: Boolean = false, onClear: (() -> Unit)? = null, onClick: () -> Unit) {
    val c = Goyo.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = GoyoDimens.targetMin).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.width(56.dp), style = Goyo.type.label, color = c.mutedForeground)
        Text(value, Modifier.weight(1f), style = Goyo.type.control, color = if (muted) c.mutedForeground else c.foreground)
        if (onClear != null) GoyoIconButton(GoyoIcons.Close, "Clear $label", onClear, emphasis = false)
    }
}

/** Edit group (⋯): its title and its category, or none. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditGroupDialog(group: AppointmentGroup, onSave: (String, Id?) -> Unit, onDismiss: () -> Unit) {
    val store = LocalGoyoStore.current
    var title by rememberSaveable(group.id) { mutableStateOf(group.title) }
    var categoryId by rememberSaveable(group.id) { mutableStateOf(group.categoryId) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit group", style = Goyo.type.backTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GoyoTextField(title, { title = it }, Modifier.fillMaxWidth(), placeholder = "Title", maxLength = TITLE_MAX_LENGTH)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    store.appointments.categories.forEach { cat ->
                        GoyoChip(cat.name, cat.id == categoryId, { categoryId = cat.id }, leading = { CategoryDot(areaColor(store, cat)) })
                    }
                    GoyoChip(NO_CATEGORY_NAME, categoryId == null, { categoryId = null }, leading = { CategoryDot(areaColor(store, null)) })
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

/** Rename category (the category's menu): its name, Save once it isn't blank. */
@Composable
internal fun RenameCategoryDialog(category: AppointmentCategory, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable(category.id) { mutableStateOf(category.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename category", style = Goyo.type.backTitle) },
        text = { GoyoTextField(name, { name = it }, Modifier.fillMaxWidth(), placeholder = "Name", maxLength = TITLE_MAX_LENGTH) },
        confirmButton = {
            DialogButton("Save", ButtonVariant.Primary, enabled = name.isNotBlank()) { onSave(name.trim()) }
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
private val WEEKDAY_DAY = DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH)

/** Material's date picker works in UTC midnight millis. */
private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
