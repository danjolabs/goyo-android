package com.danjolabs.goyo.feature.appointments

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.danjolabs.goyo.data.Appointment
import com.danjolabs.goyo.data.AppointmentCategory
import com.danjolabs.goyo.data.AppointmentGroup
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.feature.tasks.TaskFilterBar
import com.danjolabs.goyo.ui.components.AddRow
import com.danjolabs.goyo.ui.components.Destination
import com.danjolabs.goyo.ui.components.DestinationScaffold
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuDivider
import com.danjolabs.goyo.ui.components.GoyoMenuGroup
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.InlineAddKeyboardBar
import com.danjolabs.goyo.ui.components.LocalAppNavigator
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.OpenRequest
import com.danjolabs.goyo.ui.components.PageHeader
import com.danjolabs.goyo.ui.components.StickyAddList
import com.danjolabs.goyo.ui.components.addRowItem
import com.danjolabs.goyo.ui.components.rememberInlineAddState
import com.danjolabs.goyo.ui.icons.Lucide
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
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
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
 * above the nav on a long list ([StickyAddList]). A category's + opens an inline "Add group" row at the end of
 * its groups. Long-press a category header for its persona and Delete (only when it has no groups).
 */
@Composable
internal fun AppointmentList(onOpen: (Long) -> Unit, initialMenuFor: Long? = null) {
    val store = LocalGoyoStore.current
    val appts = store.appointments
    val toaster = LocalToaster.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var groupTarget by remember { mutableStateOf<Long?>(null) }
    var menuFor by remember { mutableStateOf(initialMenuFor) }
    val filter = store.personaFilter
    val cats = appts.categories.filter { filter == null || it.personaId == filter }
    val groupAdding = rememberInlineAddState { title -> groupTarget?.let { appts.addGroup(it, title) } }
    // Index of the "+ Add category" item: per category its header, groups and maybe the add-group row; then a gap.
    val addIndex = cats.sumOf { c ->
        1 + appts.groupsIn(c.id).size + if (groupAdding.editing && groupTarget == c.id) 1 else 0
    } + 1
    val catAdding = rememberInlineAddState { name ->
        appts.addCategory(name, filter ?: store.tasks.personas.firstOrNull { it.isDefault }?.id ?: 0L)
        scope.launch { listState.animateScrollToItem(addIndex + 1) }
    }
    val today = store.today()

    DestinationScaffold(
        destination = Destination.Appointments,
        inboxCount = store.inbox.count,
        header = { PageHeader("Appointments") },
        keyboardBar = when {
            groupAdding.editing -> ({ InlineAddKeyboardBar(groupAdding) })
            catAdding.editing -> ({ InlineAddKeyboardBar(catAdding) })
            else -> null
        },
    ) {
        TaskFilterBar(
            personas = store.tasks.personas,
            personaId = filter,
            onPersona = { store.personaFilter = it },
            sort = null,
        )
        StickyAddList(
            listState, addKey = ADD_CATEGORY, addIndex = addIndex, state = catAdding,
            modifier = Modifier.fillMaxWidth().weight(1f),
            addRow = { AddRow("Add category", catAdding, it) },
        ) { pinned ->
            LazyColumn(Modifier.fillMaxSize(), state = listState) {
                cats.forEach { cat ->
                    val groups = appts.groupsIn(cat.id)
                    item(key = "cat:${cat.id}", contentType = "category") {
                        CategoryHeader(
                            cat, groups.size, personaColor(store, cat),
                            onAdd = {
                                catAdding.cancel()
                                groupAdding.cancel()
                                groupTarget = cat.id
                                groupAdding.start()
                            },
                            onLongPress = { menuFor = cat.id },
                        ) {
                            CategoryMenu(
                                store, cat, expanded = menuFor == cat.id, onDismiss = { menuFor = null },
                                onDelete = {
                                    val undo = appts.deleteCategory(cat.id)
                                    if (undo == null) {
                                        toaster.show("Only an empty category can be deleted")
                                    } else {
                                        toaster.show("Deleted “${cat.name}”", undo)
                                    }
                                },
                            )
                        }
                    }
                    groups.forEach { g ->
                        item(key = "group:${g.id}", contentType = "group") {
                            val visits = appts.visits(g.id)
                            GroupRow(g, visits.last, visits.next, today, onClick = { onOpen(g.id) })
                        }
                    }
                    if (groupAdding.editing && groupTarget == cat.id) {
                        item(key = "addgroup:${cat.id}", contentType = "add") { AddRow("Add group", groupAdding) }
                    }
                }
                item(key = "gap") { Spacer(Modifier.height(8.dp)) }
                addRowItem(ADD_CATEGORY, pinned) { AddRow("Add category", catAdding, it) }
            }
        }
    }
}

private const val ADD_CATEGORY = "addcategory"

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
 * here). [menu] is anchored under the header.
 */
@Composable
private fun CategoryHeader(
    cat: AppointmentCategory,
    count: Int,
    color: PersonaColor,
    onAdd: () -> Unit,
    onLongPress: () -> Unit,
    menu: @Composable () -> Unit,
) {
    val c = Goyo.colors
    val name = Goyo.type.rowMeta.copy(fontWeight = FontWeight.SemiBold)
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .pointerInput(cat.id) { detectTapGestures(onLongPress = { onLongPress() }) }
                .padding(start = 16.dp, end = 2.dp, top = 6.dp)
                .height(38.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CategoryDot(color)
            Text(cat.name, style = name, color = c.foreground, maxLines = 1)
            Text("$count", style = name.copy(fontWeight = FontWeight.Medium), color = c.mutedForeground)
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(GoyoDimens.targetMin, 38.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Add group to ${cat.name}", onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) { GoyoIcon(Lucide.Plus, "Add group to ${cat.name}", size = 18.dp, tint = c.mutedForeground) }
        }
        menu()
    }
}

/** Long-press on a category: its persona (the category takes its colour), then Delete category. */
@Composable
private fun CategoryMenu(store: GoyoStore, cat: AppointmentCategory, expanded: Boolean, onDismiss: () -> Unit, onDelete: () -> Unit) {
    GoyoMenu(expanded, onDismiss) {
        GoyoMenuGroup("Persona")
        store.tasks.personas.forEach { p ->
            GoyoMenuItem(p.name, { onDismiss(); store.appointments.setCategoryPersona(cat.id, p.id) }, selected = p.id == cat.personaId)
        }
        GoyoMenuDivider()
        GoyoMenuItem("Delete category", { onDismiss(); onDelete() }, icon = Lucide.Trash2, danger = true)
    }
}

/**
 * `.vrow`: the title (15 medium, one line, "…") with a muted chevron, then two columns, Last and Next (`.vv`).
 * 10 / 12 padding and a rule under it.
 */
@Composable
private fun GroupRow(group: AppointmentGroup, last: Appointment?, next: Appointment?, today: LocalDate, onClick: () -> Unit) {
    val c = Goyo.colors
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(group.title, Modifier.weight(1f), style = Goyo.type.rowTitle, color = c.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                GoyoIcon(Lucide.ChevronRight, null, size = 16.dp, tint = c.mutedForeground)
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
        GoyoIcon(Lucide.Plus, null, size = 16.dp, tint = c.mutedForeground)
        Text(label, style = Goyo.type.label, color = c.mutedForeground)
    }
}
