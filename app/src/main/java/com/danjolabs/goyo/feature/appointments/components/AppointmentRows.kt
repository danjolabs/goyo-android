package com.danjolabs.goyo.feature.appointments.components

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.appointments.Appointment
import com.danjolabs.goyo.data.appointments.AppointmentCategory
import com.danjolabs.goyo.data.appointments.AppointmentGroup
import com.danjolabs.goyo.feature.appointments.dragged
import com.danjolabs.goyo.feature.appointments.logic.AppointmentFormats
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuDivider
import com.danjolabs.goyo.ui.components.GoyoMenuGroup
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.AreaColor
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import java.time.LocalDate

/** What the groups in no category are listed under. */
internal const val NO_CATEGORY_NAME = "No category"

internal fun areaColor(store: GoyoStore, cat: AppointmentCategory?): AreaColor =
    cat?.let { store.areas.get(it.areaId)?.color } ?: AreaColor.Gray

/**
 * The category's round area-colour dot: the chip dot's shape at 10 px.
 */
@Composable
internal fun CategoryDot(color: AreaColor, modifier: Modifier = Modifier) {
    Box(modifier.size(10.dp).clip(CircleShape).background(Goyo.colors.area(color)))
}

/**
 * `.vcat`: dot · name (13 semibold) · group count (muted) · + on the right. [menu] is anchored under the header; with no [onMenu] there is no ⋮ (No category has no options).
 * [gesture] is the long-press drag; [lifted] draws the header raised while it is dragged.
 */
@Composable
internal fun CategoryHeader(
    name: String,
    count: Int,
    color: AreaColor,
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
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    name,
                    Modifier.weight(1f, fill = false),
                    style = style,
                    color = c.foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
 * A category's menu (⋮): its area (the category takes its colour), then Rename category
 * and Delete category.
 */
@Composable
internal fun CategoryMenu(
    store: GoyoStore,
    cat: AppointmentCategory,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    GoyoMenu(expanded, onDismiss) {
        GoyoMenuGroup("Area")
        store.areas.items.forEach { p ->
            GoyoMenuItem(p.name, {
                onDismiss()
                store.appointments.setCategoryArea(cat.id, p.id)
            }, selected = p.id == cat.areaId)
        }
        GoyoMenuDivider()
        GoyoMenuItem("Rename category", {
            onDismiss()
            onRename()
        }, icon = GoyoIcons.Edit)
        GoyoMenuItem("Delete", {
            onDismiss()
            onDelete()
        }, icon = GoyoIcons.Delete, danger = true)
    }
}

/**
 * `.vrow`: the title (15 medium, one line, "…") with a muted chevron, then two columns, Last and Next (`.vv`).
 * 10 / 12 padding and a rule under it. [gesture] goes after the click handler, so a long-press drag swallows the
 * tap; [lifted] draws the row raised while it is dragged.
 */
@Composable
internal fun GroupRow(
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
                Text(
                    group.title,
                    Modifier.weight(1f),
                    style = Goyo.type.rowTitle,
                    color = c.foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                GoyoIcon(GoyoIcons.Next, null, size = 16.dp, tint = c.mutedForeground)
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VisitColumn(
                    "Last",
                    last?.let {
                        Formats.weekdayDate(it.date, today)
                    },
                    last?.let {
                        AppointmentFormats.relative(it.date, today)
                    },
                    "No visits yet",
                    false,
                    Modifier.weight(1f),
                )
                VisitColumn(
                    "Next",
                    next?.let {
                        Formats.weekdayDate(it.date, today)
                    },
                    next?.let {
                        AppointmentFormats.timeAndRelative(it, today)
                    },
                    "Not scheduled",
                    true,
                    Modifier.weight(1f),
                )
            }
        }
        Hairline()
    }
}

/** `.vv`: small label (11 semibold), the date (13 medium; semibold for Next), how long ago or how soon (12 muted). */
@Composable
private fun VisitColumn(
    label: String,
    date: String?,
    relative: String?,
    none: String,
    next: Boolean,
    modifier: Modifier,
) {
    val c = Goyo.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(label, style = Goyo.type.section.copy(letterSpacing = 0.02.em), color = c.mutedForeground)
        if (date != null) {
            Text(
                date,
                style = Goyo.type.rowMeta.copy(fontWeight = if (next) FontWeight.SemiBold else FontWeight.Medium),
                color = c.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Text(none, style = Goyo.type.rowMeta, color = c.mutedForeground, maxLines = 1)
        }
        Text(
            relative ?: " ",
            style = Goyo.type.caption,
            color = c.mutedForeground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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
