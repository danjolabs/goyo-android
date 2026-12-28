package com.danjolabs.goyo.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.navigation.LocalAppNavigator
import com.danjolabs.goyo.navigation.NewItem
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/**
 * The floating button at the bottom right of a screen's content: 48 round, on the background with a hairline
 * border and a soft shadow, so it stays secondary to the nav's Today button. It fades and scales with [visible].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BoxScope.GoyoFab(
    icon: ImageVector,
    label: String,
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
) {
    AnimatedVisibility(
        visible,
        modifier.align(Alignment.BottomEnd).padding(FAB_MARGIN),
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut(),
    ) {
        FabCircle(
            icon,
            label,
            GoyoDimens.targetMin,
            Modifier.combinedClickable(
                role = Role.Button,
                onLongClickLabel = onLongClickLabel,
                onLongClick = onLongClick,
                onClick = onClick,
            ),
        )
    }
}

/**
 * A [GoyoFab] with +: a long press fans out one small labelled button per [NewItem] above it; a tap outside the fan or
 * Back folds it. [onClick] is the plain tap; a fan button opens its create screen.
 */
@Composable
fun BoxScope.NewItemFab(visible: Boolean, onClick: () -> Unit, label: String = "New") {
    val nav = LocalAppNavigator.current
    val haptics = LocalHapticFeedback.current
    var fanned by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(visible) { if (!visible) fanned = false }
    BackHandler(fanned) { fanned = false }
    if (fanned) {
        Box(
            Modifier
                .matchParentSize()
                .semantics { contentDescription = "Close" }
                .clickable(
                    remember {
                        MutableInteractionSource()
                    },
                    indication = null,
                    role = Role.Button,
                ) { fanned = false },
        )
    }
    AnimatedVisibility(
        fanned,
        Modifier
            .align(Alignment.BottomEnd)
            .padding(
                end = FAB_MARGIN + (GoyoDimens.targetMin - FAN_SIZE) / 2,
                bottom = FAB_MARGIN + GoyoDimens.targetMin + 8.dp,
            ),
        enter = fadeIn() + scaleIn(transformOrigin = TransformOrigin(1f, 1f)),
        exit = fadeOut() + scaleOut(transformOrigin = TransformOrigin(1f, 1f)),
    ) {
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(GoyoDimens.spaceXs)) {
            NewItem.entries.forEach { kind ->
                FanButton(kind) {
                    fanned = false
                    nav.creating = kind
                }
            }
        }
    }
    GoyoFab(
        GoyoIcons.Add,
        label,
        visible,
        onClick,
        onLongClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            fanned = true
        },
        onLongClickLabel = "Choose what to create",
    )
}

private val NewItem.icon: ImageVector
    @Composable get() = when (this) {
        NewItem.InboxItem -> GoyoIcons.Inbox
        NewItem.Task -> GoyoIcons.Tasks
        NewItem.Memo -> GoyoIcons.Memos
    }

/** One [NewItem] of the fan: its name on a small card, then its icon in a circle. The whole row is the button. */
@Composable
private fun FanButton(kind: NewItem, onClick: () -> Unit) {
    val c = Goyo.colors
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(GoyoDimens.radius)
    Row(
        Modifier
            .heightIn(min = GoyoDimens.targetMin)
            .clickable(
                interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = "Create",
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceMd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            kind.label,
            Modifier
                .shadow(4.dp, shape)
                .clip(shape)
                .background(c.background)
                .border(GoyoDimens.hairline, c.border, shape)
                .indication(interaction, ripple())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            style = Goyo.type.label,
            color = c.foreground,
        )
        FabCircle(kind.icon, null, FAN_SIZE, Modifier.indication(interaction, ripple()))
    }
}

@Composable
private fun FabCircle(icon: ImageVector, label: String?, size: Dp, click: Modifier) {
    val c = Goyo.colors
    Box(
        Modifier
            .size(size)
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(c.background)
            .border(GoyoDimens.hairline, c.border, CircleShape)
            .then(click),
        contentAlignment = Alignment.Center,
    ) { GoyoIcon(icon, label, tint = c.foreground) }
}

private val FAB_MARGIN = 16.dp

/** The height a [GoyoFab] takes from the bottom of the content, margin included. */
val FabClearance: Dp = GoyoDimens.targetMin + FAB_MARGIN * 2
private val FAN_SIZE = 40.dp
