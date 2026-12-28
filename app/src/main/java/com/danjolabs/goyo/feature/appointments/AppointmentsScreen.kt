package com.danjolabs.goyo.feature.appointments

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.danjolabs.goyo.R
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.appointments.AppointmentGroup
import com.danjolabs.goyo.feature.appointments.components.CategoryHeader
import com.danjolabs.goyo.feature.appointments.components.CategoryMenu
import com.danjolabs.goyo.feature.appointments.components.GroupRow
import com.danjolabs.goyo.feature.appointments.components.NO_CATEGORY_NAME
import com.danjolabs.goyo.feature.appointments.components.NewAppointmentDialog
import com.danjolabs.goyo.feature.appointments.components.RenameCategoryDialog
import com.danjolabs.goyo.feature.appointments.components.areaColor
import com.danjolabs.goyo.feature.tasks.components.TaskFilterBar
import com.danjolabs.goyo.feature.tasks.components.TaskFilterBarHeight
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.LocalAppNavigator
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.ui.components.AddRow
import com.danjolabs.goyo.ui.components.AddRowList
import com.danjolabs.goyo.ui.components.DestinationScaffold
import com.danjolabs.goyo.ui.components.EmptyListMessage
import com.danjolabs.goyo.ui.components.FabClearance
import com.danjolabs.goyo.ui.components.GoyoButton
import com.danjolabs.goyo.ui.components.InlineAddKeyboardBar
import com.danjolabs.goyo.ui.components.ListDrag
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.NewItemFab
import com.danjolabs.goyo.ui.components.PageHeader
import com.danjolabs.goyo.ui.components.detectLongPressDrag
import com.danjolabs.goyo.ui.components.finishAddOnTapOutside
import com.danjolabs.goyo.ui.components.moveActions
import com.danjolabs.goyo.ui.components.neighbours
import com.danjolabs.goyo.ui.components.rememberInlineAddState
import com.danjolabs.goyo.ui.theme.GoyoDimens
import kotlinx.coroutines.launch

/**
 * Appointments: the list of categories and their groups, and a group's page. The page
 * is full screen with no bottom nav; Back leaves it for the list. Search opens a group with
 * [OpenRequest.AppointmentGroup].
 */
@Composable
fun AppointmentsScreen() {
    val store = LocalGoyoStore.current
    val nav = LocalAppNavigator.current
    var openId by rememberSaveable { mutableStateOf<Id?>(null) }
    LaunchedEffect(nav.request) {
        (nav.request as? OpenRequest.AppointmentGroup)?.let {
            openId = it.id
            nav.request = null
        }
    }
    val open = openId?.let { store.appointments.group(it) }
    if (open != null) {
        BackHandler { openId = null }
        GroupScreen(open, onBack = { openId = null }, onDeleted = { openId = null })
    } else {
        AppointmentList(onOpen = { openId = it })
    }
}

/**
 * The list: the Tasks area bar without its sort button (it sets the app-wide area
 * filter, so an area shows only its categories), then each category (`.vcat`: area-colour dot, name, group
 * count, + to add a group) with its group rows (`.vrow`: Last | Next). The + button opens a row for a
 * new category at the end ([AddRowList]). A category's + opens an inline "Add group" row at the end of
 * its groups. A category's ⋮ holds its area, Rename and Delete; a deleted category's groups move to "No category",
 * which follows the categories while it has groups, whatever the area filter.
 *
 * With nothing to show, a button adds a first appointment in one step ([NewAppointmentDialog]).
 *
 * Long-press and drag a category header to move the category among the others, or a group row to move it within its
 * category; No category's header stays where it is. There is no multi-select here, so a long-press let go does nothing.
 */
@Composable
internal fun AppointmentList(onOpen: (Id) -> Unit, initialMenuFor: Id? = null) {
    val store = LocalGoyoStore.current
    val appts = store.appointments
    val toaster = LocalToaster.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // The category an "Add group" row adds to; NO_CATEGORY for the groups in none.
    var groupTarget by remember { mutableStateOf<Id?>(null) }
    var menuFor by remember { mutableStateOf(initialMenuFor) }
    var renameFor by rememberSaveable { mutableStateOf<Id?>(null) }
    var booking by rememberSaveable { mutableStateOf(false) }
    val filter = store.areaFilter
    val cats = appts.categories.filter { filter == null || it.areaId == filter }
    val groupAdding = rememberInlineAddState { title ->
        groupTarget?.let { appts.addGroup(it.takeUnless { it == NO_CATEGORY }, title) }
    }
    val loose = appts.groupsIn(null)
    val showLoose = loose.isNotEmpty() || (groupAdding.editing && groupTarget == NO_CATEGORY)
    // Index of the new category's row: per section its header, groups and maybe the add-group row; then a gap.
    val addIndex = (cats.map { it.id } + listOfNotNull(NO_CATEGORY.takeIf { showLoose })).sumOf { id ->
        1 + appts.groupsIn(
            id.takeUnless {
                it == NO_CATEGORY
            },
        ).size + if (groupAdding.editing && groupTarget == id) 1 else 0
    } + 1
    val catAdding = rememberInlineAddState { name ->
        appts.addCategory(name, filter ?: store.areas.default.id)
        scope.launch { listState.animateScrollToItem(addIndex + 1) }
    }
    val today = store.today()
    val drag = remember(listState) { ListDrag(listState) }
    val haptics = LocalHapticFeedback.current
    // Each draggable item's drag key: the categories share one, and a group's is its category's.
    val dragKeys by rememberUpdatedState(
        cats.associate {
            catKey(it.id) to "categories"
        } + appts.groups.associate { groupKey(it.id) to "in:${it.categoryId}" },
    )
    fun move(from: Id, to: Id) {
        if (from.startsWith(CAT)) {
            appts.reorderCategory(from.removePrefix(CAT), to.removePrefix(CAT))
        } else {
            appts.reorderGroup(from.removePrefix(GROUP), to.removePrefix(GROUP))
        }
    }
    fun reorderGesture(key: Id): Modifier {
        val (prev, next) = neighbours(dragKeys.keys.toList(), key) { dragKeys[it] }
        return Modifier
            .moveActions(up = prev?.let { { move(key, it) } }, down = next?.let { { move(key, it) } })
            .pointerInput(key) {
                detectLongPressDrag(
                    onStart = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuFor = null
                        drag.start(key, dragKeys.getValue(key))
                    },
                    onDrag = { _, d ->
                        drag.drag(d.y, { dragKeys[it] }) { from, to ->
                            val first = listState.firstVisibleItemIndex
                            val firstOffset = listState.firstVisibleItemScrollOffset
                            move(from, to)
                            // Keep the list still when the first visible row is the one that moved.
                            scope.launch { listState.scrollToItem(first, firstOffset) }
                        }
                    },
                    onEnd = { drag.end() },
                )
            }
    }

    DestinationScaffold(
        destination = Destination.Appointments,
        inboxCount = store.inbox.count,
        header = { PageHeader("Appointments") },
        keyboardBar = when {
            groupAdding.editing -> ({ InlineAddKeyboardBar(groupAdding) })
            catAdding.editing -> ({ InlineAddKeyboardBar(catAdding) })
            else -> null
        },
        fab = { NewItemFab(visible = !groupAdding.editing && !catAdding.editing, onClick = catAdding::start) },
    ) {
        TaskFilterBar(
            areas = store.areas.items,
            areaId = filter,
            onArea = { store.areaFilter = it },
        )
        AddRowList(
            "New category",
            catAdding,
            listState,
            Modifier.fillMaxWidth().weight(1f).finishAddOnTapOutside(groupAdding),
            restingRow = false,
            bottomPadding = FabClearance,
            empty = if (cats.isEmpty() && !showLoose && !catAdding.editing) {
                {
                    EmptyListMessage(
                        if (filter == null) "No appointments yet" else "No appointments for this area",
                        R.drawable.empty_appointments,
                        barsAbove = TaskFilterBarHeight,
                    ) {
                        GoyoButton(
                            "Add appointment",
                            { booking = true },
                            Modifier.heightIn(min = GoyoDimens.targetMin),
                        )
                    }
                }
            } else {
                null
            },
        ) {
            cats.forEach { cat ->
                val groups = appts.groupsIn(cat.id)
                item(key = catKey(cat.id), contentType = "category") {
                    CategoryHeader(
                        cat.name,
                        groups.size,
                        areaColor(store, cat),
                        onAdd = {
                            catAdding.cancel()
                            groupAdding.cancel()
                            groupTarget = cat.id
                            groupAdding.start()
                        },
                        modifier = dragged(drag, catKey(cat.id)),
                        onMenu = { menuFor = cat.id },
                        gesture = reorderGesture(catKey(cat.id)),
                        lifted = drag.key == catKey(cat.id),
                    ) {
                        CategoryMenu(
                            store,
                            cat,
                            expanded = menuFor == cat.id,
                            onDismiss = { menuFor = null },
                            onRename = { renameFor = cat.id },
                            onDelete = {
                                val undo = appts.deleteCategory(cat.id)
                                val moved = if (groups.isEmpty()) "" else "; its groups are in No category"
                                toaster.deleted("Deleted “${cat.name}”$moved", onUndo = undo)
                            },
                        )
                    }
                }
                groups.forEach { g ->
                    item(key = groupKey(g.id), contentType = "group") {
                        val visits = appts.visits(g.id)
                        GroupRow(
                            g,
                            visits.last,
                            visits.next,
                            today,
                            onClick = { onOpen(g.id) },
                            modifier = dragged(drag, groupKey(g.id)),
                            gesture = reorderGesture(groupKey(g.id)),
                            lifted = drag.key == groupKey(g.id),
                        )
                    }
                }
                if (groupAdding.editing && groupTarget == cat.id) {
                    item(key = "addgroup:${cat.id}", contentType = "add") { AddRow("Add group", groupAdding) }
                }
            }
            if (showLoose) {
                item(key = "cat:none", contentType = "category") {
                    CategoryHeader(
                        NO_CATEGORY_NAME,
                        loose.size,
                        areaColor(store, null),
                        onAdd = {
                            catAdding.cancel()
                            groupAdding.cancel()
                            groupTarget = NO_CATEGORY
                            groupAdding.start()
                        },
                    )
                }
                loose.forEach { g ->
                    item(key = groupKey(g.id), contentType = "group") {
                        val visits = appts.visits(g.id)
                        GroupRow(
                            g,
                            visits.last,
                            visits.next,
                            today,
                            onClick = { onOpen(g.id) },
                            modifier = dragged(drag, groupKey(g.id)),
                            gesture = reorderGesture(groupKey(g.id)),
                            lifted = drag.key == groupKey(g.id),
                        )
                    }
                }
                if (groupAdding.editing && groupTarget == NO_CATEGORY) {
                    item(key = "addgroup:none", contentType = "add") { AddRow("Add group", groupAdding) }
                }
            }
            item(key = "gap") { Spacer(Modifier.height(8.dp)) }
        }
    }
    if (booking) {
        NewAppointmentDialog(
            onAdd = { title, date, time, end ->
                booking = false
                onOpen(appts.addWithGroup(title, date, time, end).id)
            },
            onDismiss = { booking = false },
        )
    }
    renameFor?.let(appts::category)?.let { cat ->
        RenameCategoryDialog(
            cat,
            onSave = {
                appts.renameCategory(cat.id, it)
                renameFor = null
            },
            onDismiss = { renameFor = null },
        )
    }
}

/** The list's item keys for a category header and a group row; [ListDrag] hands them back on a move. */
private const val CAT = "cat:"
private const val GROUP = "group:"
private fun catKey(id: Id): Id = CAT + id
private fun groupKey(id: Id): Id = GROUP + id

/** The dragged item follows the finger above the rest; the others animate into their new places. */
internal fun LazyItemScope.dragged(drag: ListDrag, key: Id): Modifier = if (drag.key == key) {
    Modifier.zIndex(1f).graphicsLayer {
        translationY = drag.displacement
    }
} else {
    Modifier.animateItem()
}

/** [AppointmentList]'s add-group target for the groups in no category; no id is empty. */
private const val NO_CATEGORY: Id = ""
