package com.danjolabs.goyo.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.lib.limitEdit
import com.danjolabs.goyo.ui.theme.AreaColor
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/** An icon ([GoyoIcons]) at the canvas's mobile size (20). Tint defaults to the content colour. */
@Composable
fun GoyoIcon(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = GoyoDimens.iconSize,
    tint: Color = LocalContentColor.current,
) = Icon(icon, contentDescription, modifier.size(size), tint = tint)

/**
 * `.ibtn`: a 48 × 48 icon button with a 10 px rounded shade when [selected] (`.ibtn.on`).
 * [emphasis] draws the icon in the foreground colour (`.ibtn.fg-c`) instead of muted.
 */
@Composable
fun GoyoIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    emphasis: Boolean = true,
    enabled: Boolean = true,
    width: Dp = GoyoDimens.targetMin,
    height: Dp = GoyoDimens.targetMin,
) {
    val c = Goyo.colors
    val tint = when {
        selected -> c.foreground
        emphasis -> c.foreground
        else -> c.mutedForeground
    }
    Box(
        modifier
            .size(width, height)
            .clip(RoundedCornerShape(GoyoDimens.radius))
            .background(if (selected) c.muted else Color.Transparent)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // ‹ › fade at the first or last item.
        GoyoIcon(icon, contentDescription, tint = if (enabled) tint else tint.copy(alpha = 0.35f))
    }
}

/** [DangerOutline] is `.btn.outline.danger`: destructive text on a destructive-tinted border. */
enum class ButtonVariant { Primary, Secondary, Outline, Ghost, Danger, DangerOutline }

/**
 * `.btn`: 14 medium text, 10 px radius. [compact] is `.btn.sm`. Every button keeps a 48 dp touch height
 * (`.btn.tgt`) even when it draws smaller.
 */
@Composable
fun GoyoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Outline,
    icon: ImageVector? = null,
    compact: Boolean = false,
    enabled: Boolean = true,
) {
    val c = Goyo.colors
    val (bg, fg, border) = when (variant) {
        ButtonVariant.Primary -> Triple(c.primary, c.primaryForeground, c.primary)
        ButtonVariant.Secondary -> Triple(c.muted, c.foreground, c.muted)
        ButtonVariant.Outline -> Triple(c.background, c.foreground, c.border)
        ButtonVariant.Ghost -> Triple(Color.Transparent, c.foreground, Color.Transparent)
        ButtonVariant.Danger -> Triple(Color.Transparent, c.destructive, Color.Transparent)
        ButtonVariant.DangerOutline -> Triple(c.background, c.destructive, c.destructive.copy(alpha = 0.4f))
    }
    val shape = RoundedCornerShape(GoyoDimens.radius)
    Row(
        modifier
            .defaultMinSize(minHeight = if (compact) 32.dp else 40.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(
                interactionSource = null,
                // In the text's colour, as the content colour out here is as dark as a primary button.
                indication = ripple(color = fg),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(
                if (compact) {
                    PaddingValues(
                        horizontal = 10.dp,
                        vertical = 5.dp,
                    )
                } else {
                    PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                },
            ),
        horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceSm, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides fg.copy(alpha = if (enabled) 1f else 0.5f)) {
            if (icon != null) GoyoIcon(icon, null, size = 16.dp)
            Text(text, style = if (compact) Goyo.type.chip else Goyo.type.button, maxLines = 1)
        }
    }
}

/** `.sec`: section label, e.g. "Pinned"; a heading for screen readers. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier
            .fillMaxWidth()
            .padding(start = GoyoDimens.gutter, end = GoyoDimens.gutter, top = 16.dp, bottom = 6.dp)
            .semantics { heading() },
        style = Goyo.type.section,
        color = Goyo.colors.mutedForeground,
    )
}

/** `.pdot`: the area colour dot, 8 px on chips and task rows. */
@Composable
fun AreaDot(color: AreaColor, modifier: Modifier = Modifier, size: Dp = 8.dp) {
    Box(modifier.size(size).clip(CircleShape).background(Goyo.colors.area(color)))
}

/** `.chip`: a pill with an optional leading dot. Selected is `.chip.on` (primary fill). */
@Composable
fun GoyoChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val c = Goyo.colors
    val shape = CircleShape
    val ink = if (selected) c.chipOnFg else c.foreground
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .heightIn(min = GoyoDimens.targetMin)
            // Selectable, so TalkBack says whether the chip is on.
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .clip(shape)
                .background(if (selected) c.chipOnBg else Color.Transparent)
                .border(1.dp, if (selected) c.chipOnBg else c.border, shape)
                .indication(interaction, ripple(color = ink))
                .padding(horizontal = 11.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceSm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke()
            Text(text, style = Goyo.type.chip, color = ink, maxLines = 1)
        }
    }
}

/** [GoyoChip]s that wrap onto more lines, in a dialog's form. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipFlow(content: @Composable () -> Unit) {
    // No gap between lines: a chip's 48 dp touch height already leaves room above and below what it draws.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceSm)) { content() }
}

/** A 1 px rule in `--border`. */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(GoyoDimens.hairline).background(Goyo.colors.border))
}

/** `.switch`: 36 × 20 track, 16 px thumb. The touch area is 48 dp tall. */
@Composable
fun GoyoSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = Goyo.colors
    Box(
        modifier
            .size(GoyoDimens.targetMin)
            .clickable(
                role = Role.Switch,
                interactionSource = remember {
                    MutableInteractionSource()
                },
                indication = ripple(bounded = false, radius = 24.dp),
            ) {
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(36.dp, 20.dp).clip(CircleShape).background(if (checked) c.primary else c.input)) {
            Box(
                Modifier
                    .offset(x = if (checked) 18.dp else 2.dp, y = 2.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(c.background),
            )
        }
    }
}

/**
 * `.input`: bordered field with a 10 px radius; the border turns foreground with a soft ring when focused.
 * A thin wrapper over BasicTextField so every screen draws inputs the same way.
 */
@Composable
fun GoyoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    textStyle: TextStyle = Goyo.type.control,
    singleLine: Boolean = true,
    bordered: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    /** Draw the box over the field's full height (the edit screen's body), with text from the top. */
    fillHeight: Boolean = false,
    /** What is typed or pasted past this many characters is cut ([limitEdit]). */
    maxLength: Int? = null,
) {
    val c = Goyo.colors
    val shape = RoundedCornerShape(GoyoDimens.radius)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    BasicTextField(
        value = value,
        onValueChange = { onValueChange(if (maxLength != null) limitEdit(value, it, maxLength) else it) },
        modifier = modifier,
        interactionSource = interaction,
        textStyle = textStyle.copy(color = c.foreground),
        singleLine = singleLine,
        cursorBrush = SolidColor(c.foreground),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        decorationBox = { inner ->
            Box(
                Modifier
                    .then(if (fillHeight) Modifier.fillMaxSize() else Modifier)
                    .then(
                        if (bordered) {
                            Modifier.focusRing(
                                focused,
                                shape,
                                c.ringSoft,
                            ).clip(
                                shape,
                            ).background(
                                c.background,
                            ).border(1.dp, if (focused) c.foreground else c.input, shape)
                        } else {
                            Modifier
                        },
                    )
                    .padding(contentPadding),
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        placeholder,
                        style = textStyle,
                        color = c.mutedForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                inner()
            }
        },
    )
}

/** Under a long text's input: says why typing stopped, or how much too long the text already was. Else nothing. */
@Composable
private fun LimitNote(length: Int, max: Int, modifier: Modifier = Modifier) {
    if (length < max) return
    val text = if (length == max) {
        "That's the most that fits: %,d characters".format(
            max,
        )
    } else {
        "%,d characters, and %,d fit".format(length, max)
    }
    Text(
        text,
        modifier,
        style = Goyo.type.caption,
        color = if (length > max) Goyo.colors.destructive else Goyo.colors.mutedForeground,
    )
}

/** A long text's input ([field]) with its [LimitNote] under it. [noteModifier] is for a field that brings its own margin. */
@Composable
fun LimitedField(
    length: Int,
    max: Int,
    modifier: Modifier = Modifier,
    noteModifier: Modifier = Modifier,
    field: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(GoyoDimens.spaceMd)) {
        field()
        LimitNote(length, max, noteModifier)
    }
}

/** A flexible gap, for rows. */
@Composable
fun HGap(width: Dp) = Spacer(Modifier.width(width))

/**
 * `.input.focus`'s `box-shadow: 0 0 0 3px`: a soft ring (pass `ringSoft`) drawn 3 dp outside the bounds while
 * [focused], so focusing never moves the layout. Put it before any clip.
 */
fun Modifier.focusRing(focused: Boolean, shape: RoundedCornerShape, color: Color): Modifier = drawBehind {
    if (!focused) return@drawBehind
    val w = 3.dp.toPx()
    val outline = shape.createOutline(
        size.copy(width = size.width + 2 * w, height = size.height + 2 * w),
        layoutDirection,
        this,
    )
    translate(-w, -w) { drawOutline(outline, color) }
}

/**
 * A list's empty state, in the middle of its space: one calm, muted line ("Nothing to triage"), under a small
 * [illustration]. [barsAbove] is the height of the bars between the page's header and the list; leaving as much free
 * below puts the message at the same height on every page. The illustration only decorates, so TalkBack reads just
 * the line. An [action] hangs under the line without moving it. The same slot will hold loading and error lines, without an
 * illustration, once data comes from a server.
 */
@Composable
fun EmptyListMessage(
    text: String,
    @DrawableRes illustration: Int? = null,
    barsAbove: Dp = 0.dp,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, bottom = barsAbove),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(GoyoDimens.spaceMd, Alignment.CenterVertically),
    ) {
        if (illustration != null) Image(painterResource(illustration), contentDescription = null)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, style = Goyo.type.label, color = Goyo.colors.mutedForeground, textAlign = TextAlign.Center)
            if (action != null) {
                Box(
                    Modifier.layout { measurable, constraints ->
                        val content = measurable.measure(constraints)
                        layout(content.width, 0) { content.place(0, 16.dp.roundToPx()) }
                    },
                ) { action() }
            }
        }
    }
}
