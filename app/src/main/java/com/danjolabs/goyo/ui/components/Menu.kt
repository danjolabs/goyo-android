package com.danjolabs.goyo.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/**
 * `.menu`: card fill, 1 px border, 12 px radius, 6 px inner padding, min width 220. Anchor it by placing it in the
 * same Box as the button that opens it (the ⋮ on a row, the ▾ of the item bar, the sort button).
 */
@Composable
fun GoyoMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 4.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Goyo.colors
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = modifier.widthIn(min = 220.dp).padding(horizontal = 6.dp),
        offset = offset,
        shape = RoundedCornerShape(GoyoDimens.radiusLg),
        containerColor = c.card,
        tonalElevation = 0.dp,
        shadowElevation = 12.dp,
        border = BorderStroke(1.dp, c.border),
        content = content,
    )
}

/**
 * `.menu .opt`: 48 tall, icon 18, 15 px text; [danger] is `.opt.danger`; [trailing] is the muted `.s` text.
 * [selected] is given for a choice of which one is on, which gets a check; null for an action.
 */
@Composable
fun GoyoMenuItem(
    text: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    danger: Boolean = false,
    selected: Boolean? = null,
    trailing: String? = null,
) {
    val c = Goyo.colors
    val fg = if (danger) c.destructive else c.foreground
    DropdownMenuItem(
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceLg),
            ) {
                Text(text, style = Goyo.type.control, color = fg, modifier = Modifier.weight(1f, fill = false))
                if (trailing != null) {
                    Spacer(Modifier.weight(1f))
                    Text(trailing, style = Goyo.type.caption, color = c.mutedForeground)
                }
            }
        },
        onClick = onClick,
        leadingIcon = icon?.let { { GoyoIcon(it, null, size = 18.dp, tint = fg) } },
        trailingIcon = if (selected == true) {
            (
                {
                    GoyoIcon(com.danjolabs.goyo.ui.icons.GoyoIcons.Check, null, size = 18.dp, tint = c.foreground)
                }
                )
        } else {
            null
        },
        modifier = Modifier.fillMaxWidth().semantics {
            if (selected != null) {
                role = Role.RadioButton
                this.selected = selected
            }
        },
        contentPadding = PaddingValues(horizontal = 12.dp),
        colors = MenuDefaults.itemColors(textColor = fg, leadingIconColor = fg),
    )
}

/** `.menu .grp`: a small group title such as "Move to". */
@Composable
fun GoyoMenuGroup(text: String) {
    Text(
        text,
        Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 2.dp),
        style = Goyo.type.section,
        color = Goyo.colors.mutedForeground,
    )
}

/** `.menu hr`. */
@Composable
fun GoyoMenuDivider() {
    Hairline(Modifier.padding(vertical = 6.dp))
}
