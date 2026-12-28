package com.danjolabs.goyo.feature.appointments

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.appointments.Appointment
import com.danjolabs.goyo.data.appointments.AppointmentGroup
import com.danjolabs.goyo.data.appointments.GroupView
import com.danjolabs.goyo.feature.appointments.components.CategoryLine
import com.danjolabs.goyo.feature.appointments.components.EditGroupDialog
import com.danjolabs.goyo.feature.appointments.components.QuickVisitFlow
import com.danjolabs.goyo.feature.appointments.components.Slot
import com.danjolabs.goyo.feature.appointments.components.SummaryView
import com.danjolabs.goyo.feature.appointments.components.TimelineView
import com.danjolabs.goyo.feature.appointments.components.VisitDialog
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.components.ActionRow
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.GoyoIconButton
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuDivider
import com.danjolabs.goyo.ui.components.GoyoMenuGroup
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.components.jsonSaver
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.GoyoDimens
import kotlinx.serialization.builtins.nullable

/**
 * A group's page: ← title · ⋯, the category
 * line ("● 병원 · about every 6 months", `vhead`), then the store's [GroupView]: Summary (default) or Timeline.
 * Both end with "+ Add visit". ⋯ switches the view (for every group) and has Edit group and Delete group (Undo toast).
 * An empty Last or Next slot is itself the control; tapping a visit edits it.
 */
@Composable
internal fun GroupScreen(
    group: AppointmentGroup,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    initialMenu: Boolean = false,
) {
    val store = LocalGoyoStore.current
    val appts = store.appointments
    val toaster = LocalToaster.current
    val today = store.today()
    val visits = appts.visits(group.id)
    var menu by remember { mutableStateOf(initialMenu) }
    var editGroup by rememberSaveable { mutableStateOf(false) }
    var quick by remember { mutableStateOf<Slot?>(null) }
    // A visit being edited, or a new one (id 0) from "+ Add visit".
    var draft by rememberSaveable(stateSaver = jsonSaver(Appointment.serializer().nullable)) {
        mutableStateOf<Appointment?>(null)
    }

    PageScaffold(
        header = {
            BackHeader(onBack, title = group.title, actions = {
                Box {
                    GoyoIconButton(GoyoIcons.More, "More", { menu = true }, selected = menu)
                    GroupMenu(
                        expanded = menu,
                        view = appts.view,
                        onDismiss = { menu = false },
                        onView = { appts.view = it },
                        onEdit = { editGroup = true },
                        onDelete = {
                            toaster.deleted("Deleted “${group.title}”", onUndo = appts.deleteGroup(group.id))
                            onDeleted()
                        },
                    )
                }
            })
        },
    ) {
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            CategoryLine(group, visits)
            val onSlot: (Slot) -> Unit = { quick = it }
            val onVisit: (Appointment) -> Unit = { draft = it }
            when (appts.view) {
                GroupView.Summary -> SummaryView(visits, today, onSlot, onVisit)
                GroupView.Timeline -> TimelineView(visits, today, onSlot, onVisit)
            }
            ActionRow(GoyoIcons.Add, "Add visit", {
                draft = Appointment(NEW_VISIT_ID, group.id, today, createdAt = store.moment())
            })
            Spacer(Modifier.height(GoyoDimens.pageEnd))
        }
    }

    quick?.let { slot ->
        QuickVisitFlow(
            slot,
            today,
            onDone = { date, time, end ->
                appts.addVisit(group.id, date, time, end = end)
                quick = null
            },
            onCancel = { quick = null },
        )
    }
    draft?.let { d ->
        VisitDialog(
            initial = d,
            isNew = d.id == NEW_VISIT_ID,
            onSave = { a ->
                if (a.id == NEW_VISIT_ID) {
                    appts.addVisit(
                        group.id,
                        a.date,
                        a.time,
                        a.note,
                        a.endAt,
                    )
                } else {
                    appts.updateVisit(a)
                }
                draft = null
            },
            onDelete = {
                val undo = appts.deleteVisit(d.id)
                toaster.deleted("Deleted the visit on ${Formats.fullDate(d.date)}", onUndo = undo)
                draft = null
            },
            onDismiss = { draft = null },
        )
    }
    if (editGroup) {
        EditGroupDialog(
            group,
            onSave = { title, categoryId ->
                appts.updateGroup(group.id, title, categoryId)
                editGroup = false
            },
            onDismiss = { editGroup = false },
        )
    }
}

/** ⋯ (`vmenu`): View · Summary / Timeline (the current one checked), then Edit group and Delete group. */
@Composable
private fun GroupMenu(
    expanded: Boolean,
    view: GroupView,
    onDismiss: () -> Unit,
    onView: (GroupView) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    GoyoMenu(expanded, onDismiss) {
        GoyoMenuGroup("View")
        GoyoMenuItem("Summary", {
            onDismiss()
            onView(GroupView.Summary)
        }, icon = GoyoIcons.SummaryView, selected = view == GroupView.Summary)
        GoyoMenuItem("Timeline", {
            onDismiss()
            onView(GroupView.Timeline)
        }, icon = GoyoIcons.Time, selected = view == GroupView.Timeline)
        GoyoMenuDivider()
        GoyoMenuItem("Edit group", {
            onDismiss()
            onEdit()
        }, icon = GoyoIcons.Edit)
        GoyoMenuItem("Delete", {
            onDismiss()
            onDelete()
        }, icon = GoyoIcons.Delete, danger = true)
    }
}

/** The id of a visit draft that hasn't been saved yet; saving it adds a visit with a real id. */
private const val NEW_VISIT_ID = ""
