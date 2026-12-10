package com.danjolabs.goyo.feature.tasks

import com.danjolabs.goyo.data.model.Id
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.model.Persona
import com.danjolabs.goyo.ui.components.GoyoChip
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuDivider
import com.danjolabs.goyo.ui.components.GoyoMenuGroup
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.PersonaDot
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

const val PERSONA_CHIPS_TAG = "tasks.personaChips"

/**
 * `.mfilter`: All | persona chips | sort. Only the chips scroll; their edges fade when more lies beyond
 * (`.pscroll.more`, `.more.mid`). The sort button opens the sort menu and is shaded while it is open or
 * while a sort other than Custom order is on (`.sortbtn.on`). With a null [sort] the bar has no sort button
 * (Appointments' persona bar, `mfilter({ nosort: true })`).
 */
@Composable
fun TaskFilterBar(
    personas: List<Persona>,
    personaId: Id?,
    onPersona: (Id?) -> Unit,
    sort: SortMode?,
    onSort: (SortMode) -> Unit = {},
    sortMenuOpen: Boolean = false,
    onSortMenu: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    chipScroll: ScrollState = rememberScrollState(),
) {
    val c = Goyo.colors
    Column(modifier.fillMaxWidth()) {
        Row(
            // 48 dp chips with 2.5 dp around them keep the canvas's 53 px bar (6 + 40 + 6 + rule).
            Modifier.fillMaxWidth().padding(start = 16.dp, end = if (sort != null) 4.dp else 16.dp, top = 2.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GoyoChip("All", personaId == null, { onPersona(null) })
            Box(Modifier.size(1.dp, 20.dp).background(c.border))
            Row(
                Modifier
                    .weight(1f)
                    .edgeFade(chipScroll, 32.dp)
                    .horizontalScroll(chipScroll)
                    .testTag(PERSONA_CHIPS_TAG),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                personas.forEach { p ->
                    GoyoChip(
                        p.name, p.id == personaId, { onPersona(if (p.id == personaId) null else p.id) },
                        leading = { PersonaDot(p.color) },
                    )
                }
            }
            if (sort != null) Box {
                val on = sortMenuOpen || sort != SortMode.Custom
                Box(
                    Modifier.size(GoyoDimens.targetMin).clickable(role = Role.Button, onClickLabel = "Sort") { onSortMenu(true) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(GoyoDimens.targetMin, 40.dp)
                            .clip(RoundedCornerShape(GoyoDimens.radius))
                            .background(if (on) c.muted else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) { GoyoIcon(GoyoIcons.Sort, "Sort", tint = if (on) c.foreground else c.mutedForeground) }
                }
                SortMenu(sortMenuOpen, sort, { onSort(it); onSortMenu(false) }, { onSortMenu(false) })
            }
        }
        Hairline()
    }
}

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
                size = Size(w, size.height), blendMode = BlendMode.DstIn,
            )
        }
        if (state.canScrollForward) {
            drawRect(
                Brush.horizontalGradient(0f to Color.Black, 1f to Color.Transparent, startX = size.width - w, endX = size.width),
                topLeft = Offset(size.width - w, 0f), size = Size(w, size.height), blendMode = BlendMode.DstIn,
            )
        }
    }
