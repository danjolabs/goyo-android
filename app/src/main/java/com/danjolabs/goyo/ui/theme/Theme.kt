package com.danjolabs.goyo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val LocalGoyoColors = staticCompositionLocalOf { LightGoyoColors }
val LocalGoyoTypography = staticCompositionLocalOf { GoyoTypography() }

/** Spacing, radius and size tokens. */
object GoyoDimens {
    /** Smallest tap target. */
    val targetMin: Dp = 48.dp

    /** `--radius` (10). Buttons, inputs, toast, icon button shade. */
    val radius: Dp = 10.dp
    val radiusSm: Dp = 8.dp
    val radiusLg: Dp = 12.dp
    val radiusXl: Dp = 14.dp

    /** Space between things that belong together, from a line and its caption to the parts of a dialog. */
    val spaceXxs: Dp = 2.dp
    val spaceXs: Dp = 4.dp
    val spaceSm: Dp = 6.dp
    val spaceMd: Dp = 8.dp
    val spaceLg: Dp = 12.dp

    /** Side margin of a screen's rows, labels, cards and fields (`--row-pad-x`). */
    val gutter: Dp = 16.dp

    /** Room under the last element of a page that scrolls or fills the screen. */
    val pageEnd: Dp = 16.dp

    /** Item page body padding (`.ibody`). */
    val pageGutter: Dp = 20.dp

    /** `.mhead`, `.ihead` height. */
    val headerHeight: Dp = 56.dp

    /** `.mnav` height. */
    val bottomNavHeight: Dp = 72.dp

    /** `.ipage .ibar` height. */
    val itemBarHeight: Dp = 72.dp

    /** `.mrow .fg`, `.mtask` min height. */
    val rowMinHeight: Dp = 64.dp

    /** Icon size inside headers, nav, bars and the ⋮ (`.mhead svg`, `.ibtn svg`). */
    val iconSize: Dp = 20.dp

    /** Hairline borders. */
    val hairline: Dp = 1.dp
}

/**
 * Goyo's theme. Read tokens with [Goyo.colors] and [Goyo.type]. A Material 3 scheme is derived from the same
 * tokens so stock M3 pieces (text fields, ripples) fit in, but Goyo components never read MaterialTheme directly.
 * Dynamic colour is off on purpose: the design is neutral greys.
 */
@Composable
fun GoyoTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (darkTheme) DarkGoyoColors else LightGoyoColors
    val type = GoyoTypography()
    val scheme = (if (darkTheme) darkColorScheme() else lightColorScheme()).copy(
        primary = colors.primary,
        onPrimary = colors.primaryForeground,
        background = colors.background,
        onBackground = colors.foreground,
        surface = colors.background,
        onSurface = colors.foreground,
        surfaceVariant = colors.muted,
        onSurfaceVariant = colors.mutedForeground,
        surfaceContainer = colors.card,
        surfaceContainerLow = colors.card,
        surfaceContainerHigh = colors.card,
        outline = colors.border,
        outlineVariant = colors.border,
        error = colors.destructive,
        secondaryContainer = colors.muted,
        onSecondaryContainer = colors.foreground,
        scrim = colors.overlay,
    )
    val m3Type = Typography().run {
        copy(
            bodyLarge = bodyLarge.copy(fontFamily = Pretendard),
            bodyMedium = bodyMedium.copy(fontFamily = Pretendard),
            bodySmall = bodySmall.copy(fontFamily = Pretendard),
            labelLarge = labelLarge.copy(fontFamily = Pretendard),
            labelMedium = labelMedium.copy(fontFamily = Pretendard),
            titleMedium = titleMedium.copy(fontFamily = Pretendard),
        )
    }
    MaterialTheme(colorScheme = scheme, typography = m3Type) {
        CompositionLocalProvider(
            LocalGoyoColors provides colors,
            LocalGoyoTypography provides type,
            LocalContentColor provides colors.foreground,
            LocalTextSelectionColors provides TextSelectionColors(colors.foreground, colors.ringSoft),
            content = content,
        )
    }
}

/** Shorthand for the current Goyo tokens: `Goyo.colors.mutedForeground`, `Goyo.type.rowTitle`. */
object Goyo {
    val colors: GoyoColors
        @Composable @ReadOnlyComposable
        get() = LocalGoyoColors.current
    val type: GoyoTypography
        @Composable @ReadOnlyComposable
        get() = LocalGoyoTypography.current

    /** How much larger than usual the phone shows text, at least 1: a size drawn around text grows with it. */
    val textScale: Float
        @Composable @ReadOnlyComposable
        get() = maxOf(1f, LocalDensity.current.fontScale)
}
