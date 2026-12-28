package com.danjolabs.goyo.feature.areas

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.areas.Area
import com.danjolabs.goyo.feature.settings.components.ColorPicker
import com.danjolabs.goyo.lib.AREA_NAME_MAX_LENGTH
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.ui.components.AddRowList
import com.danjolabs.goyo.ui.components.AreaDot
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.ButtonVariant
import com.danjolabs.goyo.ui.components.ConfirmDialog
import com.danjolabs.goyo.ui.components.GoyoButton
import com.danjolabs.goyo.ui.components.GoyoIconButton
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuDivider
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.GoyoTextField
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.InlineAddKeyboardBar
import com.danjolabs.goyo.ui.components.ListDrag
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.components.detectLongPressDrag
import com.danjolabs.goyo.ui.components.moveActions
import com.danjolabs.goyo.ui.components.rememberInlineAddState
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.AreaColor
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import kotlinx.coroutines.launch

/**
 * Areas, from Settings: tap one to change its name and colour, ⋮ for the default and
 * Delete, long-press and drag to reorder. The default area can't be deleted, as what is in a deleted one moves there.
 */
@Composable
fun AreasScreen(onBack: () -> Unit) {
    val store = LocalGoyoStore.current
    val areas = store.areas
    val toaster = LocalToaster.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val drag = remember(listState) { ListDrag(listState) }
    val adding = rememberInlineAddState(AREA_NAME_MAX_LENGTH) { areas.add(it) }
    var menuFor by remember { mutableStateOf<Id?>(null) }
    var editing by rememberSaveable { mutableStateOf<Id?>(null) }
    var deleting by rememberSaveable { mutableStateOf<Id?>(null) }
    BackHandler(enabled = !adding.editing, onBack = onBack)
    PageScaffold(
        header = { BackHeader(onBack, title = "Areas") },
        bottomBar = { if (adding.editing) InlineAddKeyboardBar(adding) },
    ) {
        AddRowList("Add area", adding, listState, Modifier.fillMaxWidth().weight(1f)) {
            itemsIndexed(areas.items, key = { _, a -> a.id }) { i, area ->
                val lifted = drag.key == area.id
                val gesture = Modifier
                    .moveActions(
                        up = areas.items.getOrNull(i - 1)?.let { { areas.reorder(area.id, it.id) } },
                        down = areas.items.getOrNull(i + 1)?.let { { areas.reorder(area.id, it.id) } },
                    )
                    .pointerInput(area.id) {
                        detectLongPressDrag(
                            onStart = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                drag.start(area.id, AREAS)
                            },
                            onDrag = { _, d ->
                                drag.drag(d.y, { key -> AREAS.takeIf { areas.get(key) != null } }) { from, to ->
                                    val first = listState.firstVisibleItemIndex
                                    val firstOffset = listState.firstVisibleItemScrollOffset
                                    areas.reorder(from, to)
                                    // Keep the list still when the first visible row is the one that moved.
                                    scope.launch { listState.scrollToItem(first, firstOffset) }
                                }
                            },
                            onEnd = { drag.end() },
                        )
                    }
                AreaRow(
                    area,
                    isDefault = areas.isDefault(area),
                    onClick = { editing = area.id },
                    onMenu = { menuFor = area.id },
                    menuOpen = menuFor == area.id,
                    modifier = if (lifted) {
                        Modifier.zIndex(1f).graphicsLayer {
                            translationY = drag.displacement
                        }
                    } else {
                        Modifier.animateItem()
                    },
                    gesture = gesture,
                    lifted = lifted,
                ) {
                    GoyoMenu(expanded = menuFor == area.id, onDismiss = { menuFor = null }) {
                        GoyoMenuItem("Edit", {
                            menuFor = null
                            editing = area.id
                        }, icon = GoyoIcons.Edit)
                        if (!areas.isDefault(area)) {
                            GoyoMenuItem(
                                "Set as default",
                                {
                                    menuFor = null
                                    toaster.show("“${area.name}” is now the default area", areas.setDefault(area.id))
                                },
                                icon = GoyoIcons.Done,
                            )
                            GoyoMenuDivider()
                            GoyoMenuItem("Delete", {
                                menuFor = null
                                deleting = area.id
                            }, icon = GoyoIcons.Delete, danger = true)
                        }
                    }
                }
            }
        }
    }
    editing?.let(areas::get)?.let { area ->
        EditAreaDialog(
            area,
            onSave = { name, color ->
                areas.edit(area.id, name, color)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
    deleting?.let(areas::get)?.let { area ->
        ConfirmDialog(
            title = "Delete “${area.name}”?",
            text = "Its tasks and appointment categories move to “${areas.default.name}”, the default area. " +
                "This can't be undone.",
            action = "Delete",
            destructive = true,
            onConfirm = {
                areas.delete(area.id)
                toaster.show("Deleted “${area.name}”")
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

/** The drag key every area shares. */
private const val AREAS = "areas"

@Composable
private fun AreaRow(
    area: Area,
    isDefault: Boolean,
    onClick: () -> Unit,
    onMenu: () -> Unit,
    menuOpen: Boolean,
    modifier: Modifier,
    gesture: Modifier,
    lifted: Boolean,
    menu: @Composable () -> Unit,
) {
    val c = Goyo.colors
    val elevation by animateDpAsState(if (lifted) 8.dp else 0.dp, label = "lift")
    Column(modifier.shadow(elevation).background(if (lifted) c.card else c.background)) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).then(gesture)
                .heightIn(min = 56.dp).padding(start = GoyoDimens.gutter, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceLg),
        ) {
            AreaDot(area.color, size = 10.dp)
            Text(
                area.name,
                Modifier.weight(1f),
                style = Goyo.type.rowTitle,
                color = c.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (isDefault) Text("Default", style = Goyo.type.caption, color = c.mutedForeground)
            Box {
                GoyoIconButton(
                    GoyoIcons.MoreVertical,
                    "Options for ${area.name}",
                    onMenu,
                    selected = menuOpen,
                    emphasis = false,
                )
                menu()
            }
        }
        Hairline()
    }
}

@Composable
private fun EditAreaDialog(area: Area, onSave: (String, AreaColor) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable(area.id) { mutableStateOf(area.name) }
    var code by rememberSaveable(area.id) { mutableStateOf(area.color.toString()) }
    val color = AreaColor.parse(code)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit area", style = Goyo.type.backTitle) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(GoyoDimens.spaceLg),
            ) {
                GoyoTextField(name, {
                    name = it
                }, Modifier.fillMaxWidth(), placeholder = "Name", maxLength = AREA_NAME_MAX_LENGTH)
                ColorPicker(code, { code = it })
            }
        },
        confirmButton = {
            GoyoButton(
                "Save",
                { if (color != null) onSave(name, color) },
                Modifier.heightIn(min = GoyoDimens.targetMin),
                variant = ButtonVariant.Primary,
                enabled = color != null && name.isNotBlank(),
            )
        },
        dismissButton = {
            GoyoButton(
                "Cancel",
                onDismiss,
                Modifier.heightIn(min = GoyoDimens.targetMin),
                variant = ButtonVariant.Ghost,
            )
        },
        containerColor = Goyo.colors.card,
        shape = RoundedCornerShape(GoyoDimens.radiusXl),
    )
}
