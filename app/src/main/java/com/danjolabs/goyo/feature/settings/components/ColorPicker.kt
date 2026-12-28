package com.danjolabs.goyo.feature.settings.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoTextField
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.AreaColor
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/** Hue 0–360, saturation and value 0–1. */
internal data class Hsv(val hue: Float, val saturation: Float, val value: Float) {
    val color: AreaColor get() = AreaColor(Color.hsv(hue, saturation, value))

    companion object {
        fun of(color: AreaColor): Hsv = FloatArray(3).also {
            android.graphics.Color.colorToHSV(0xFF000000.toInt() or color.rgb, it)
        }.let { Hsv(it[0], it[1], it[2]) }
    }
}

/**
 * Swatches to start from, a square (saturation across, brightness up) over a hue bar for any other colour, and the
 * colour's [code] to read or type. [code] may be half typed; the rest keeps the last colour it could read.
 */
@Composable
internal fun ColorPicker(code: String, onCode: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = Goyo.colors
    val color = AreaColor.parse(code)
    // Kept apart from the code: a gray has no hue, and the bar mustn't jump to red when the square reaches one.
    var hsv by remember { mutableStateOf(Hsv.of(color ?: AreaColor.Gray)) }
    // The last code read, as a colour that goes through HSV and back can be one step off.
    var shown by remember { mutableStateOf(color) }
    if (color != null && color != shown) {
        shown = color
        hsv = Hsv.of(color).let { if (it.saturation == 0f) it.copy(hue = hsv.hue) else it }
    }
    fun pick(next: Hsv) {
        hsv = next
        shown = next.color
        onCode(next.color.toString())
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(GoyoDimens.spaceMd)) {
        AreaColor.Choices.chunked(5).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { option -> Swatch(option, option == color) { onCode(option.toString()) } }
            }
        }
        val current by rememberUpdatedState(hsv)
        val onPick by rememberUpdatedState(::pick)
        Canvas(
            Modifier.fillMaxWidth().height(120.dp)
                .semantics { contentDescription = "Shade" }
                .pointerInput(Unit) {
                    trackFinger { p -> onPick(current.copy(saturation = p.x, value = 1 - p.y)) }
                },
        ) {
            val corner = CornerRadius(GoyoDimens.radius.toPx())
            drawRoundRect(
                Brush.horizontalGradient(listOf(Color.White, Color.hsv(hsv.hue, 1f, 1f))),
                cornerRadius = corner,
            )
            drawRoundRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)), cornerRadius = corner)
            thumb(Offset(hsv.saturation * size.width, (1 - hsv.value) * size.height), hsv.color.color)
        }
        Canvas(
            Modifier.fillMaxWidth().height(GoyoDimens.targetMin)
                .semantics {
                    contentDescription = "Hue"
                    progressBarRangeInfo = ProgressBarRangeInfo(hsv.hue, 0f..360f)
                    setProgress {
                        onPick(current.copy(hue = it.coerceIn(0f, 360f)))
                        true
                    }
                }
                .pointerInput(Unit) { trackFinger { p -> onPick(current.copy(hue = p.x * 360)) } },
        ) {
            val bar = 16.dp.toPx()
            drawRoundRect(
                Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f, 1f, 1f) }),
                topLeft = Offset(0f, (size.height - bar) / 2),
                size = Size(size.width, bar),
                cornerRadius = CornerRadius(bar / 2),
            )
            thumb(Offset(hsv.hue / 360 * size.width, size.height / 2), Color.hsv(hsv.hue, 1f, 1f))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceLg),
        ) {
            Box(
                Modifier.size(
                    40.dp,
                ).clip(
                    RoundedCornerShape(GoyoDimens.radius),
                ).background(hsv.color.color).border(1.dp, c.border, RoundedCornerShape(GoyoDimens.radius)),
            )
            GoyoTextField(
                code,
                onCode,
                Modifier.weight(1f).semantics {
                    contentDescription = "Color code"
                    if (color == null) error(BAD_CODE)
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                ),
                maxLength = 32,
            )
        }
        Text(
            if (color != null) {
                "Hex or RGB. Drawn a little darker or lighter where it would be hard to see."
            } else {
                BAD_CODE
            },
            style = Goyo.type.caption,
            color = if (color != null) c.mutedForeground else c.destructive,
        )
    }
}

private const val BAD_CODE = "Type a code such as #2563eb or 37, 99, 235."

@Composable
private fun Swatch(color: AreaColor, selected: Boolean, onClick: () -> Unit) {
    val c = Goyo.colors
    Box(
        Modifier.size(GoyoDimens.targetMin).clip(CircleShape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = color.name },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(40.dp).border(2.dp, c.foreground, CircleShape))
        Box(Modifier.size(32.dp).background(c.area(color), CircleShape), contentAlignment = Alignment.Center) {
            if (selected) GoyoIcon(GoyoIcons.Check, null, size = 18.dp, tint = Color.White)
        }
    }
}

private fun DrawScope.thumb(at: Offset, color: Color) {
    drawCircle(color, 10.dp.toPx(), at)
    drawCircle(Color.Black.copy(alpha = .3f), 11.5.dp.toPx(), at, style = Stroke(1.dp.toPx()))
    drawCircle(Color.White, 10.dp.toPx(), at, style = Stroke(2.dp.toPx()))
}

/**
 * Reports the finger from the first touch until it lifts, as a fraction of the size held to 0–1. The events are
 * consumed, so the dialog doesn't scroll under the finger.
 */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.trackFinger(onMove: (Offset) -> Unit) =
    awaitEachGesture {
        fun report(p: Offset) =
            onMove(Offset((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f)))
        val down = awaitFirstDown()
        down.consume()
        report(down.position)
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            change.consume()
            if (!change.pressed) break
            report(change.position)
        }
    }
