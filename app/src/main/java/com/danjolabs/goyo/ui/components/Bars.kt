package com.danjolabs.goyo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.LocalAppNavigator
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/**
 * `.mhead`: a top-level screen's top bar. 56 tall: ☰ (opens the drawer), the 22 bold title, and search on the
 * right (opens the search screen). No settings icon: Settings is at the drawer's foot. By default ☰ and search
 * go to the [LocalAppNavigator].
 */
@Composable
fun PageHeader(
    title: String,
    modifier: Modifier = Modifier,
    onMenu: (() -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
) {
    val nav = LocalAppNavigator.current
    Row(
        modifier.fillMaxWidth().heightIn(min = GoyoDimens.headerHeight).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceXs),
    ) {
        GoyoIconButton(GoyoIcons.Menu, "Open menu", onMenu ?: { nav.drawerOpen = true })
        Text(
            title,
            style = Goyo.type.pageTitle,
            color = Goyo.colors.foreground,
            modifier = Modifier.weight(1f).semantics {
                heading()
            },
        )
        GoyoIconButton(GoyoIcons.Search, "Search", onSearch ?: nav::openSearch)
    }
}

/**
 * `.mhead.selhead`: the top bar while rows are selected, on a muted fill: ✕ (leave selection) · "N selected" ·
 * select all.
 */
@Composable
fun SelectionHeader(count: Int, onClose: () -> Unit, onSelectAll: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().background(
            Goyo.colors.muted,
        ).heightIn(min = GoyoDimens.headerHeight).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceXs),
    ) {
        GoyoIconButton(GoyoIcons.Close, "Leave selection", onClose)
        Text(
            "$count selected",
            Modifier.weight(1f),
            style = Goyo.type.backTitle,
            color = Goyo.colors.foreground,
            maxLines = 1,
        )
        GoyoIconButton(GoyoIcons.SelectAll, "Select all", onSelectAll)
    }
}

/** `.mselbar`: takes the bottom nav's place while selecting. One outlined destructive Delete on the right. */
@Composable
fun SelectionBar(onDelete: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(Goyo.colors.background).navigationBarsPadding()) {
        Hairline()
        Row(
            Modifier.fillMaxWidth().heightIn(
                min = GoyoDimens.bottomNavHeight - 1.dp,
            ).padding(start = GoyoDimens.gutter, end = GoyoDimens.gutter, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.weight(1f))
            GoyoButton(
                "Delete",
                onDelete,
                Modifier.heightIn(min = GoyoDimens.targetMin),
                variant = ButtonVariant.DangerOutline,
                icon = GoyoIcons.Delete,
            )
        }
    }
}

/**
 * `.ihead`: a page's top bar with ← back. [center] is for the item page's "n of N" position;
 * otherwise [title] sits next to the arrow (`.mhead h1.sm`, 17 semibold).
 */
@Composable
fun BackHeader(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    center: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = GoyoDimens.headerHeight).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceXs),
    ) {
        GoyoIconButton(GoyoIcons.Back, "Back", onBack)
        when {
            center != null -> Text(
                center,
                Modifier.weight(1f),
                style = Goyo.type.position,
                color = Goyo.colors.mutedForeground,
                textAlign = TextAlign.Center,
            )

            title != null -> Text(
                title,
                Modifier.weight(1f).semantics {
                    heading()
                },
                style = Goyo.type.backTitle,
                color = Goyo.colors.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            else -> Spacer(Modifier.weight(1f))
        }
        actions()
    }
}

/**
 * `.badge-count`: the inbox count on the Inbox icon's top-right corner. Neutral fill, never red,
 * with a 2 px ring in the colour behind it ([ring]).
 */
@Composable
fun CountBadge(count: Int, ring: Color, modifier: Modifier = Modifier) {
    if (count <= 0) return
    val c = Goyo.colors
    val scale = minOf(Goyo.textScale, BADGE_MAX_SCALE)
    val style = Goyo.type.badge.let {
        // In dp terms, so the phone's own text scale isn't applied on top.
        val shrink = scale / LocalDensity.current.fontScale.coerceAtLeast(scale)
        it.copy(fontSize = it.fontSize * shrink, lineHeight = it.lineHeight * shrink)
    }
    Box(
        modifier
            .clip(CircleShape)
            .background(ring)
            .padding(2.dp)
            .clip(CircleShape)
            .background(c.badgeCountBg)
            .defaultMinSize(minWidth = 16.dp)
            .height(16.dp * scale)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (count > 99) "99+" else "$count", style = style, color = c.badgeCountFg)
    }
}

/** The icon under the badge doesn't grow with the text, so the badge stops growing before it covers the icon. */
private const val BADGE_MAX_SCALE = 1.3f

/**
 * `.mnav.icons`: the bottom nav. 72 tall with a top border, icons only: each label is the accessibility name (and
 * there is no tooltip on Android). Each item is a 22 px icon in a pill (muted fill when active). Today sits in the
 * centre as a 52 px round home button (`.mi.home .hbtn`): filled with `--primary` while Today is open, muted with a
 * border ring otherwise. Inbox carries [inboxCount] as a [CountBadge].
 */
@Composable
fun BottomNav(selected: Destination, inboxCount: Int, onSelect: (Destination) -> Unit, modifier: Modifier = Modifier) {
    val c = Goyo.colors
    Column(modifier.fillMaxWidth().background(c.background).navigationBarsPadding()) {
        Hairline()
        Row(
            Modifier.fillMaxWidth().height(GoyoDimens.bottomNavHeight - 1.dp).padding(top = 8.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Destination.entries.forEach { d ->
                val on = d == selected
                val interaction = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Tab,
                        ) { onSelect(d) }
                        .semantics {
                            this.selected = on
                            contentDescription =
                                if (d == Destination.Inbox &&
                                    inboxCount > 0
                                ) {
                                    "Inbox, $inboxCount to triage"
                                } else {
                                    d.label
                                }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (d == Destination.Today) {
                        HomeButton(on, interaction)
                    } else {
                        val pillBg = if (on) c.muted else Color.Transparent
                        // The pill is a box of its own: clipped around the icon it would cut off the badge.
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .clip(CircleShape)
                                    .background(pillBg)
                                    .indication(interaction, ripple()),
                            )
                            Box(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                                val tint = if (on) c.foreground else c.mutedForeground
                                GoyoIcon(d.icon(), null, size = 22.dp, tint = tint)
                                if (d == Destination.Inbox) {
                                    // top: -6px, right: -9px on the canvas, measured from the icon; the ring adds 2.
                                    CountBadge(
                                        inboxCount,
                                        ring = pillBg.takeIf { on } ?: c.background,
                                        Modifier.align(
                                            Alignment.TopEnd,
                                        ).offset(x = 11.dp, y = (-8).dp).widthIn(min = 20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** `.mi.home .hbtn`: the centre Today button. 52 round, 24 px house icon. */
@Composable
private fun HomeButton(on: Boolean, interaction: InteractionSource) {
    val c = Goyo.colors
    val ink = if (on) c.primaryForeground else c.foreground
    Box(
        Modifier
            .size(52.dp)
            .then(if (on) Modifier.shadow(4.dp, CircleShape) else Modifier)
            .clip(CircleShape)
            .background(if (on) c.primary else c.muted)
            .then(if (on) Modifier else Modifier.border(1.5.dp, c.border, CircleShape))
            .indication(interaction, ripple(color = ink)),
        contentAlignment = Alignment.Center,
    ) {
        GoyoIcon(GoyoIcons.Today, null, size = 24.dp, tint = ink)
    }
}

/**
 * `.ipage .ibar`: a fixed bar at the bottom of a page (item page, memo page). 72 tall, top border,
 * icon buttons spread across it.
 */
@Composable
fun BottomBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Column(modifier.fillMaxWidth().background(Goyo.colors.background).navigationBarsPadding()) {
        Hairline()
        Row(
            Modifier.fillMaxWidth().height(
                GoyoDimens.itemBarHeight - 1.dp,
            ).padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            CompositionLocalProvider(LocalContentColor provides Goyo.colors.foreground) { content() }
        }
    }
}

/**
 * The item bar's split button: a primary [label] half that acts in one tap and a ▾ half that opens a menu
 * (`[Task | ▾]`, `--button-primary-*`). Both halves are at least 48 dp tall. [iconOnly] is the canvas's `.splitbtn`:
 * a 64 dp wide [icon] half (22 px icon) with [label] as its content description.
 */
@Composable
fun SplitButton(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
    menuContentDescription: String = "Move to…",
    iconOnly: Boolean = false,
) {
    val c = Goyo.colors
    Row(
        modifier
            .height(IntrinsicSize.Min)
            .heightIn(min = GoyoDimens.targetMin)
            .clip(RoundedCornerShape(GoyoDimens.radiusXl))
            .background(c.primary),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides c.primaryForeground) {
            if (iconOnly && icon != null) {
                Box(
                    Modifier
                        .size(64.dp - MENU_REACH, GoyoDimens.targetMin)
                        .clickable(role = Role.Button, onClick = onClick)
                        .padding(start = MENU_REACH),
                    contentAlignment = Alignment.Center,
                ) { GoyoIcon(icon, label, size = 22.dp) }
            } else {
                Row(
                    Modifier
                        .fillMaxHeight()
                        .clickable(role = Role.Button, onClick = onClick)
                        .padding(start = 14.dp, end = 12.dp - MENU_REACH),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceSm),
                ) {
                    if (icon != null) GoyoIcon(icon, null, size = 18.dp)
                    Text(label, style = Goyo.type.button)
                }
            }
            val rule = c.primaryForeground.copy(alpha = 0.3f)
            Box(
                Modifier
                    .width(MENU_REACH + 1.dp + 40.dp)
                    .fillMaxHeight()
                    .clickable(role = Role.Button, onClick = onMenu)
                    .drawBehind {
                        val height = 24.dp.toPx()
                        drawRect(
                            rule,
                            topLeft = Offset(MENU_REACH.toPx(), (size.height - height) / 2),
                            size = Size(1.dp.toPx(), height),
                        )
                    }
                    .padding(start = MENU_REACH + 1.dp),
                contentAlignment = Alignment.Center,
            ) { GoyoIcon(GoyoIcons.Expand, menuContentDescription, size = 18.dp) }
        }
    }
}

/** How far the ▾ half takes touches over the other half: drawn 40 dp wide, it would be too narrow to tap. */
private val MENU_REACH = 8.dp

/** The bottom nav's icon for each destination. */
@Composable
private fun Destination.icon(): ImageVector = when (this) {
    Destination.Inbox -> GoyoIcons.Inbox
    Destination.Tasks -> GoyoIcons.Tasks
    Destination.Today -> GoyoIcons.Today
    Destination.Appointments -> GoyoIcons.Appointments
    Destination.Memos -> GoyoIcons.Memos
}
