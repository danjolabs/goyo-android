package com.danjolabs.goyo.feature.appointments

import com.danjolabs.goyo.data.model.Persona
import androidx.compose.ui.graphics.vector.ImageVector
import com.danjolabs.goyo.R
import com.danjolabs.goyo.ui.components.EmptyListMessage
import com.danjolabs.goyo.data.model.Id
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.zIndex
import com.danjolabs.goyo.data.model.Appointment
import com.danjolabs.goyo.data.model.AppointmentCategory
import com.danjolabs.goyo.data.model.AppointmentGroup
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.feature.tasks.TaskFilterBar
import com.danjolabs.goyo.ui.components.AddRow
import com.danjolabs.goyo.ui.components.AddRowList
import com.danjolabs.goyo.ui.components.NewItemFab
import com.danjolabs.goyo.ui.components.FabClearance
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.ui.components.DestinationScaffold
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuDivider
import com.danjolabs.goyo.ui.components.GoyoMenuGroup
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.finishAddOnTapOutside
import com.danjolabs.goyo.ui.components.InlineAddKeyboardBar
import com.danjolabs.goyo.ui.components.ListDrag
import com.danjolabs.goyo.ui.components.detectLongPressDrag
import com.danjolabs.goyo.ui.components.moveActions
import com.danjolabs.goyo.ui.components.neighbours
import com.danjolabs.goyo.navigation.LocalAppNavigator
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.ui.components.PageHeader
import com.danjolabs.goyo.ui.components.rememberInlineAddState
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import com.danjolabs.goyo.ui.theme.PersonaColor
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Appointments (canvas row 05, was Agenda): the list of categories and their groups, and a group's page. The page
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
        GroupPage(open, onBack = { openId = null }, onDeleted = { openId = null })
    } else {
        AppointmentList(onOpen = { openId = it })
    }
}

/**
 * The list (`05-mobile-list-a`, `-b`): the Tasks persona bar without its sort button (it sets the app-wide persona
 * filter, so a persona shows only its categories), then each category (`.vcat`: persona-colour dot, name, group
 * count, + to add a group) with its group rows (`.vrow`: Last | Next). "+ Add category" ends the list and sticks
 * above the nav on a long list ([AddRowList]). A category's + opens an inline "Add group" row at the end of
 * its groups. A category's ⋮ holds its persona, Rename and Delete; a deleted category's groups move to "No category",
 * which follows the categories while it has groups, whatever the persona filter.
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
    val filter = store.personaFilter
    val cats = appts.categories.filter { filter == null || it.personaId == filter }
    val groupAdding = rememberInlineAddState { title ->
        groupTarget?.let { appts.addGroup(it.takeUnless { it == NO_CATEGORY }, title) }
    }
    val loose = appts.groupsIn(null)
    val showLoose = loose.isNotEmpty() || (groupAdding.editing && groupTarget == NO_CATEGORY)
    // Index of the "+ Add category" item: per section its header, groups and maybe the add-group row; then a gap.
    val addIndex = (cats.map { it.id } + listOfNotNull(NO_CATEGORY.takeIf { showLoose })).sumOf { id ->
        1 + appts.groupsIn(id.takeUnless { it == NO_CATEGORY }).size + if (groupAdding.editing && groupTarget == id) 1 else 0
    } + 1
    val catAdding = rememberInlineAddState { name ->
        appts.addCategory(name, filter ?: store.tasks.defaultPersona.id)
        scope.launch { listState.animateScrollToItem(addIndex + 1) }
    }
    val today = store.today()
    val drag = remember(listState) { ListDrag(listState) }
    val haptics = LocalHapticFeedback.current
    // Each draggable item's drag key: the categories share one, and a group's is its category's.
    val dragKeys by rememberUpdatedState(
        cats.associate { catKey(it.id) to "categories" } + appts.groups.associate { groupKey(it.id) to "in:${it.categoryId}" },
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
        fab = { NewItemFab(visible = !groupAdding.editing && !catAdding.editing) },
    ) {
        TaskFilterBar(
            personas = store.tasks.personas,
            personaId = filter,
            onPersona = { store.personaFilter = it },
        )
        AddRowList(
            "Add category", catAdding, listState,
            Modifier.fillMaxWidth().weight(1f).finishAddOnTapOutside(groupAdding),
            bottomPadding = FabClearance,
        ) {
            if (cats.isEmpty() && !showLoose && !catAdding.editing) {
                item(key = "empty") {
                    EmptyListMessage(
                        if (filter == null) "No appointments yet" else "No appointments for this persona",
                        illustration = R.drawable.empty_appointments,
                    )
                }
            }
            cats.forEach { cat ->
                val groups = appts.groupsIn(cat.id)
                item(key = catKey(cat.id), contentType = "category") {
                    CategoryHeader(
                        cat.name, groups.size, personaColor(store, cat),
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
                            store, cat, expanded = menuFor == cat.id, onDismiss = { menuFor = null },
                            onRename = { renameFor = cat.id },
                            onDelete = {
                                val undo = appts.deleteCategory(cat.id)
                                val moved = if (groups.isEmpty()) "" else "; its groups are in No category"
                                toaster.show("Deleted “${cat.name}”$moved", undo)
                            },
                        )
                    }
                }
                groups.forEach { g ->
                    item(key = groupKey(g.id), contentType = "group") {
                        val visits = appts.visits(g.id)
                        GroupRow(
                            g, visits.last, visits.next, today, onClick = { onOpen(g.id) },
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
                        NO_CATEGORY_NAME, loose.size, personaColor(store, null),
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
                            g, visits.last, visits.next, today, onClick = { onOpen(g.id) },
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
    renameFor?.let(appts::category)?.let { cat ->
        RenameCategoryDialog(
            cat,
            onSave = { appts.renameCategory(cat.id, it); renameFor = null },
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
private fun LazyItemScope.dragged(drag: ListDrag, key: Id): Modifier =
    if (drag.key == key) Modifier.zIndex(1f).graphicsLayer { translationY = drag.displacement } else Modifier.animateItem()

/** What the groups in no category are listed under. */
internal const val NO_CATEGORY_NAME = "No category"

/** [AppointmentList]'s add-group target for the groups in no category; no id is empty. */
private const val NO_CATEGORY: Id = ""

internal fun personaColor(store: GoyoStore, cat: AppointmentCategory?): PersonaColor =
    cat?.let { store.tasks.persona(it.personaId)?.color } ?: PersonaColor.Gray

/**
 * The category's round persona-colour dot (`.vcat i`, `cdot`): the chip dot's shape at 10 px. The canvas CSS
 * rounds it to a 3 px square; the design README asks for the chip dot's (round) shape.
 */
@Composable
internal fun CategoryDot(color: PersonaColor, modifier: Modifier = Modifier) {
    Box(modifier.size(10.dp).clip(CircleShape).background(Goyo.colors.persona(color)))
}

/**
 * `.vcat`: dot · name (13 semibold) · group count (muted) · + on the right (36 px on the canvas, a 48 × 38 target
 * here). [menu] is anchored under the header; with no [onMenu] there is no ⋮ (No category has no options).
 * [gesture] is the long-press drag; [lifted] draws the header raised while it is dragged.
 */
@Composable
private fun CategoryHeader(
    name: String,
    count: Int,
    color: PersonaColor,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    onMenu: (() -> Unit)? = null,
    gesture: Modifier = Modifier,
    lifted: Boolean = false,
    menu: @Composable () -> Unit = {},
) {
    val c = Goyo.colors
    val style = Goyo.type.rowMeta.copy(fontWeight = FontWeight.SemiBold)
    Box(modifier.then(if (lifted) Modifier.shadow(12.dp).background(c.background) else Modifier)) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(gesture)
                .padding(start = 16.dp, end = 2.dp, top = 6.dp)
                .height(38.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CategoryDot(color)
            // Name and count take the room left; a long name ellipsizes rather than pushing ⋮ and + off the row.
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(name, Modifier.weight(1f, fill = false), style = style, color = c.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$count", style = style.copy(fontWeight = FontWeight.Medium), color = c.mutedForeground)
            }
            // + then ⋮, side by side with no gap: ⋮ sits at the row's edge, as an overflow menu does elsewhere.
            Row {
                HeaderButton(GoyoIcons.Add, "Add group to $name", onAdd)
                if (onMenu != null) HeaderButton(GoyoIcons.MoreVertical, "Options for $name", onMenu)
            }
        }
        menu()
    }
}

/** A category header's icon button: 44 wide (two sit close together) and the header's 38 tall. */
@Composable
private fun HeaderButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp, 38.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { GoyoIcon(icon, label, size = 18.dp, tint = Goyo.colors.mutedForeground) }
}

/**
 * A category's menu (⋮): its persona (the category takes its colour), then Rename category
 * and Delete category.
 */
@Composable
private fun CategoryMenu(
    store: GoyoStore,
    cat: AppointmentCategory,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    GoyoMenu(expanded, onDismiss) {
        GoyoMenuGroup("Persona")
        store.tasks.personas.forEach { p ->
            GoyoMenuItem(p.name, { onDismiss(); store.appointments.setCategoryPersona(cat.id, p.id) }, selected = p.id == cat.personaId)
        }
        GoyoMenuDivider()
        GoyoMenuItem("Rename category", { onDismiss(); onRename() }, icon = GoyoIcons.Edit)
        GoyoMenuItem("Delete category", { onDismiss(); onDelete() }, icon = GoyoIcons.Delete, danger = true)
    }
}

/**
 * `.vrow`: the title (15 medium, one line, "…") with a muted chevron, then two columns, Last and Next (`.vv`).
 * 10 / 12 padding and a rule under it. [gesture] goes after the click handler, so a long-press drag swallows the
 * tap; [lifted] draws the row raised while it is dragged.
 */
@Composable
private fun GroupRow(
    group: AppointmentGroup,
    last: Appointment?,
    next: Appointment?,
    today: LocalDate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    gesture: Modifier = Modifier,
    lifted: Boolean = false,
) {
    val c = Goyo.colors
    Column(
        modifier
            .fillMaxWidth()
            .then(if (lifted) Modifier.shadow(12.dp).background(c.background) else Modifier)
            .clickable(onClick = onClick)
            .then(gesture),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(group.title, Modifier.weight(1f), style = Goyo.type.rowTitle, color = c.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                GoyoIcon(GoyoIcons.Next, null, size = 16.dp, tint = c.mutedForeground)
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VisitColumn("Last", last?.let { AppointmentFormats.day(it.date, today) }, last?.let { AppointmentFormats.relative(it.date, today) }, "No visits yet", false, Modifier.weight(1f))
                VisitColumn("Next", next?.let { AppointmentFormats.dayTime(it, today) }, next?.let { AppointmentFormats.relative(it.date, today) }, "Not scheduled", true, Modifier.weight(1f))
            }
        }
        Hairline()
    }
}

/** `.vv`: small label (11 semibold), the date (13 medium; semibold for Next), how long ago or how soon (12 muted). */
@Composable
private fun VisitColumn(label: String, date: String?, relative: String?, none: String, next: Boolean, modifier: Modifier) {
    val c = Goyo.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(label, style = Goyo.type.section.copy(letterSpacing = 0.02.em), color = c.mutedForeground)
        if (date != null) {
            Text(
                date, style = Goyo.type.rowMeta.copy(fontWeight = if (next) FontWeight.SemiBold else FontWeight.Medium),
                color = c.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        } else {
            Text(none, style = Goyo.type.rowMeta, color = c.mutedForeground, maxLines = 1)
        }
        Text(relative ?: " ", style = Goyo.type.caption, color = c.mutedForeground, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** `.maddrow` as a plain button ("+ Add visit"): muted + and label, 48 tall. */
@Composable
internal fun AddButtonRow(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Goyo.colors
    Row(
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = GoyoDimens.targetMin)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GoyoIcon(GoyoIcons.Add, null, size = 16.dp, tint = c.mutedForeground)
        Text(label, style = Goyo.type.label, color = c.mutedForeground)
    }
}
