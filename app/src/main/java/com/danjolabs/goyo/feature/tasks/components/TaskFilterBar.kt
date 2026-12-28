package com.danjolabs.goyo.feature.tasks.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.areas.Area
import com.danjolabs.goyo.feature.tasks.logic.SortMode
import com.danjolabs.goyo.feature.tasks.logic.TaskTab
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.ui.components.AreaDot
import com.danjolabs.goyo.ui.components.GoyoChip
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuDivider
import com.danjolabs.goyo.ui.components.GoyoMenuGroup
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

const val AREA_CHIPS_TAG = "tasks.areaChips"

/**
 * `.mfilter`: All | area chips. Only the chips scroll; their edges fade when more lies beyond
 * (`.pscroll.more`, `.more.mid`). Tasks and Appointments both put it right under the page header.
 */
@Composable
fun TaskFilterBar(
    areas: List<Area>,
    areaId: Id?,
    onArea: (Id?) -> Unit,
    modifier: Modifier = Modifier,
    chipScroll: ScrollState = rememberScrollState(),
) {
    val c = Goyo.colors
    Column(modifier.fillMaxWidth()) {
        Row(
            // 48 dp chips with 2 dp around them keep the canvas's 53 px bar (6 + 40 + 6 + rule).
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceMd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GoyoChip("All", areaId == null, { onArea(null) })
            TabSeparator()
            Row(
                Modifier
                    .weight(1f)
                    .edgeFade(chipScroll, 32.dp)
                    .horizontalScroll(chipScroll)
                    .testTag(AREA_CHIPS_TAG),
                horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceSm),
            ) {
                areas.forEach { p ->
                    GoyoChip(
                        p.name,
                        p.id == areaId,
                        { onArea(if (p.id == areaId) null else p.id) },
                        leading = { AreaDot(p.color) },
                    )
                }
            }
        }
        Hairline()
    }
}

/**
 * The state tabs: Open, Due and Backlog as text tabs, then the Archived icon and the Sort icon, each behind a
 * separator. Archived is a tab without a label, shaded while it shows. Sort opens the sort menu and is shaded
 * while the menu is open or while a sort other than Custom order is on (`.sortbtn.on`).
 */
@Composable
fun TaskTabRow(
    tab: TaskTab,
    onTab: (TaskTab) -> Unit,
    sort: SortMode,
    onSort: (SortMode) -> Unit,
    sortMenuOpen: Boolean,
    onSortMenu: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Goyo.colors
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .heightIn(min = GoyoDimens.targetMin)
                .padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val tabs = listOf(TaskTab.Open, TaskTab.Due, TaskTab.Backlog)
            val shares = tabShares(tabs)
            tabs.forEachIndexed { i, t ->
                val on = t == tab
                Box(
                    Modifier
                        .weight(shares[i])
                        .fillMaxHeight()
                        .clickable(role = Role.Tab) { onTab(t) }
                        .semantics { selected = on },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        t.label,
                        Modifier.padding(horizontal = 4.dp),
                        style = Goyo.type.button.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
                        color = if (on) c.foreground else c.mutedForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (on) {
                        Box(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).background(c.foreground),
                        )
                    }
                }
            }
            TabSeparator(Modifier.padding(horizontal = 4.dp))
            val archived = tab == TaskTab.Archived
            ShadedIconButton(
                GoyoIcons.Archive,
                TaskTab.Archived.label,
                archived,
                Modifier.clickable(role = Role.Tab) { onTab(TaskTab.Archived) }.semantics { selected = archived },
            )
            TabSeparator(Modifier.padding(horizontal = 4.dp))
            Box {
                ShadedIconButton(
                    GoyoIcons.Sort,
                    "Sort",
                    sortMenuOpen || sort != SortMode.Custom,
                    Modifier.clickable(role = Role.Button) { onSortMenu(true) },
                )
                SortMenu(sortMenuOpen, sort, {
                    onSort(it)
                    onSortMenu(false)
                }, { onSortMenu(false) })
            }
        }
        Hairline()
    }
}

/** How [tabs] share the width: equally, or, with larger text, as much as each label needs, so the longest still fits. */
@Composable
private fun tabShares(tabs: List<TaskTab>): List<Float> {
    if (Goyo.textScale == 1f) return tabs.map { 1f }
    val measurer = rememberTextMeasurer()
    val style = Goyo.type.button.copy(fontWeight = FontWeight.SemiBold)
    return tabs.map { measurer.measure(it.label, style, maxLines = 1).size.width.toFloat() }
}

@Composable
private fun TabSeparator(modifier: Modifier = Modifier) {
    Box(modifier.size(1.dp, 20.dp).background(Goyo.colors.border))
}

/** A 48 dp icon target whose 40 dp tall face is shaded `--muted` while [on]. */
@Composable
private fun ShadedIconButton(icon: ImageVector, label: String, on: Boolean, click: Modifier) {
    val c = Goyo.colors
    Box(Modifier.size(GoyoDimens.targetMin).then(click), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(GoyoDimens.targetMin, 40.dp)
                .clip(RoundedCornerShape(GoyoDimens.radius))
                .background(if (on) c.muted else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) { GoyoIcon(icon, label, tint = if (on) c.foreground else c.mutedForeground) }
    }
}

/** 48 dp chips, 2 dp over and under them, and the rule. */
internal val TaskFilterBarHeight = GoyoDimens.targetMin + 5.dp

/** The tabs and the rule. */
internal val TaskTabRowHeight = GoyoDimens.targetMin + 1.dp

/** The sort menu: Sort by · Custom order, a separator, then Recently added and Earliest added. */
@Composable
private fun SortMenu(expanded: Boolean, sort: SortMode, onPick: (SortMode) -> Unit, onDismiss: () -> Unit) {
    GoyoMenu(expanded, onDismiss) {
        GoyoMenuGroup("Sort by")
        SortOption(SortMode.Custom, sort, onPick)
        GoyoMenuDivider()
        SortOption(SortMode.Recent, sort, onPick)
        SortOption(SortMode.Earliest, sort, onPick)
    }
}

@Composable
private fun SortOption(mode: SortMode, current: SortMode, onPick: (SortMode) -> Unit) {
    // The check leads, as on the canvas; unchecked options keep its space with a blank icon.
    GoyoMenuItem(mode.label, { onPick(mode) }, icon = if (mode == current) GoyoIcons.Check else GoyoIcons.Blank)
}

/**
 * Fades the content's edges over [width] where it can scroll further (`.pscroll` mask-image). The gradient is a
 * mask (only its alpha counts), so its colours aren't design colours.
 */
private fun Modifier.edgeFade(state: ScrollState, width: Dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val w = width.toPx()
        if (state.canScrollBackward) {
            drawRect(
                Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Black, startX = 0f, endX = w),
                size = Size(w, size.height),
                blendMode = BlendMode.DstIn,
            )
        }
        if (state.canScrollForward) {
            drawRect(
                Brush.horizontalGradient(
                    0f to Color.Black,
                    1f to Color.Transparent,
                    startX = size.width - w,
                    endX = size.width,
                ),
                topLeft = Offset(size.width - w, 0f),
                size = Size(w, size.height),
                blendMode = BlendMode.DstIn,
            )
        }
    }
