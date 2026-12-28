package com.danjolabs.goyo.feature.tasks.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.areas.Area
import com.danjolabs.goyo.data.tasks.Task
import com.danjolabs.goyo.feature.tasks.logic.TaskFormats
import com.danjolabs.goyo.feature.tasks.logic.TaskLists
import com.danjolabs.goyo.ui.components.AreaDot
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuDivider
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.HGap
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import java.time.LocalDate

/**
 * The area and deadline rows. Area opens the area menu; Deadline opens a menu of days that also picks any
 * day and, with a deadline, the due time (date and time pickers in [DeadlineDialog] and [DueTimeDialog]).
 */
@Composable
internal fun TaskMeta(task: Task, menu: String?, onMenu: (String?) -> Unit) {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    val today = store.today()
    val area = store.areas.get(task.areaId)
    Box {
        MetaRow("Area", area?.name ?: "None", { onMenu("area") }, leading = area?.let { { AreaDot(it.color) } })
        GoyoMenu(menu == "area", { onMenu(null) }, offset = DpOffset(metaValueStart, (-4).dp)) {
            store.areas.items.forEach { p ->
                GoyoMenuItem(p.name, {
                    onMenu(null)
                    store.tasks.setArea(task.id, p.id)
                }, selected = p.id == task.areaId)
            }
        }
    }
    fun pick(day: LocalDate?) {
        val undo = store.tasks.setDeadline(task.id, day)
        toaster.show(
            if (day == null) "Deadline cleared" else "Due ${TaskLists.dueDayLabel(day, today).substringBefore(" · ")}",
            undo,
        )
    }
    Box {
        MetaRow(
            "Deadline",
            TaskFormats.deadline(task.deadline, task.dueTime, today),
            { onMenu("deadline") },
            trailing = task.deadline?.takeIf { task.completedAt == null }?.let { TaskFormats.relative(it, today) },
            late = task.deadline != null && task.deadline < today && task.completedAt == null,
        )
        GoyoMenu(menu == "deadline", { onMenu(null) }, offset = DpOffset(metaValueStart, (-4).dp)) {
            val options = listOf("Today" to today, "Tomorrow" to today.plusDays(1), "In a week" to today.plusDays(7))
            options.forEach { (label, day) ->
                GoyoMenuItem(label, {
                    onMenu(null)
                    pick(day)
                }, selected = task.deadline == day)
            }
            GoyoMenuItem(
                "Pick a date…",
                { onMenu("deadline-date") },
                selected = task.deadline != null && options.none { it.second == task.deadline },
            )
            // The due time is only meaningful on a deadline day, so it is offered only with one.
            if (task.deadline != null) {
                GoyoMenuDivider()
                GoyoMenuItem(
                    "Due time…",
                    { onMenu("deadline-time") },
                    icon = GoyoIcons.Time,
                    trailing = task.dueTime?.let(TaskLists::time) ?: "Any time",
                )
            }
            GoyoMenuDivider()
            GoyoMenuItem("No deadline", {
                onMenu(null)
                pick(null)
            }, selected = task.deadline == null)
        }
        when (menu) {
            "deadline-date" -> DeadlineDialog(task.deadline ?: today, onPick = {
                onMenu(null)
                pick(it)
            }, onDismiss = { onMenu(null) })

            "deadline-time" -> DueTimeDialog(
                task.dueTime,
                onPick = { time ->
                    onMenu(null)
                    val undo = store.tasks.setDueTime(task.id, time)
                    toaster.show(if (time == null) "Due time cleared" else "Due by ${TaskLists.time(time)}", undo)
                },
                onDismiss = { onMenu(null) },
            )
        }
    }
}

/** The width of a meta row's label; it has room to spare, so it needn't grow as much as the text. */
private val metaLabel @Composable get() = 88.dp * minOf(Goyo.textScale, 1.4f)

/** Where a meta row's value starts, so its menu opens under the value rather than the label. */
private val metaValueStart @Composable get() = 16.dp + metaLabel

/**
 * One line of the task's metadata: a muted label, the value (with an optional [leading] dot) and a muted
 * [trailing] note, then the ⌄ that says it opens a menu. A 1 px rule closes it, as on the memo page.
 */
@Composable
private fun MetaRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
    trailing: String? = null,
    late: Boolean = false,
) {
    val c = Goyo.colors
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = GoyoDimens.targetMin)
                .clickable(role = Role.Button, onClickLabel = "Change ${label.lowercase()}", onClick = onClick)
                .semantics(mergeDescendants = true) {}
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                Modifier.width(metaLabel),
                style = Goyo.type.rowMeta,
                color = c.mutedForeground,
            )
            Row(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leading?.invoke()
                Text(
                    value,
                    Modifier.weight(1f, fill = false),
                    style = Goyo.type.label,
                    color = c.foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (trailing != null) {
                    Text(
                        trailing,
                        style = Goyo.type.rowMeta,
                        color = if (late) c.destructive else c.mutedForeground,
                        maxLines = 1,
                    )
                }
            }
            HGap(8.dp)
            GoyoIcon(GoyoIcons.Expand, null, size = 18.dp, tint = c.mutedForeground)
        }
        Hairline()
    }
}
