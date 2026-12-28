package com.danjolabs.goyo.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/*
 * Names follow the CSS: `--muted-foreground` is `mutedForeground`.
 * Colours are shadcn-neutral stand-ins until the visual identity lands.
 */

/** Primitive greys and reds (tokens.css §1). */
internal object Palette {
    val Neutral0 = Color(0xFFFFFFFF)
    val Neutral50 = Color(0xFFFAFAFA)
    val Neutral100 = Color(0xFFF5F5F5)
    val Neutral200 = Color(0xFFE5E5E5)
    val Neutral300 = Color(0xFFD4D4D4)
    val Neutral350 = Color(0xFFC0C0C0)
    val Neutral400 = Color(0xFFA1A1A1)
    val Neutral450 = Color(0xFF8A8A8A)
    val Neutral500 = Color(0xFF737373)
    val Neutral550 = Color(0xFF6B6B6B)
    val Neutral600 = Color(0xFF525252)
    val Neutral650 = Color(0xFF494949)
    val Neutral700 = Color(0xFF404040)
    val Neutral750 = Color(0xFF2E2E2E)
    val Neutral800 = Color(0xFF262626)
    val Neutral900 = Color(0xFF171717)
    val Neutral950 = Color(0xFF0A0A0A)
    val Red400 = Color(0xFFFF6467)
    val Red600 = Color(0xFFE7000B)
    val Neutral950A40 = Color(0x660A0A0A)
    val Neutral500A20 = Color(0x33737373)
}

@Immutable
data class GoyoColors(
    val background: Color,
    val foreground: Color,
    val card: Color,
    val muted: Color,
    val mutedForeground: Color,
    /** Secondary text on an [areaTint]: 4.5:1 or more on any area colour in both themes. */
    val tintedForeground: Color,
    val border: Color,
    /** The edge of a field and the off switch, which nothing else shows: 3:1 or more in both themes. */
    val input: Color,
    val primary: Color,
    val primaryForeground: Color,
    val accent: Color,
    val destructive: Color,
    /** A destructive fill (the swipe-to-delete background) and the text on it: 4.5:1 or more in both themes. */
    val destructiveFill: Color,
    val onDestructive: Color,
    val ring: Color,
    val ringSoft: Color,
    val overlay: Color,
    /** Calendar "today" red. Calendar only, never for counts. */
    val today: Color,
    /** The today red as a fill (the now pill, today selected in the week strip) and the text on it, 4.5:1 or more. */
    val todayFill: Color,
    val onToday: Color,
    val isDark: Boolean,
) {
    fun area(color: AreaColor): Color = color.shade(isDark)

    /** The light fill of an appointment in [color], drawn over [background]. */
    fun areaTint(color: AreaColor): Color = area(color).copy(alpha = if (isDark) 0.28f else 0.16f)

    // Component tokens (tokens.css §3) that only alias a semantic colour.
    val badgeCountBg get() = primary
    val badgeCountFg get() = primaryForeground
    val toastBg get() = primary
    val toastFg get() = primaryForeground
    val chipOnBg get() = primary
    val chipOnFg get() = primaryForeground
    val rowSelectedBg get() = accent
    val rowSelectedRule get() = foreground
}

val LightGoyoColors = GoyoColors(
    background = Palette.Neutral0,
    foreground = Palette.Neutral950,
    card = Palette.Neutral0,
    muted = Palette.Neutral100,
    mutedForeground = Palette.Neutral550,
    tintedForeground = Palette.Neutral650,
    border = Palette.Neutral200,
    input = Palette.Neutral450,
    primary = Palette.Neutral900,
    primaryForeground = Palette.Neutral50,
    accent = Palette.Neutral100,
    destructive = Palette.Red600,
    destructiveFill = Palette.Red600,
    onDestructive = Color.White,
    ring = Palette.Neutral400,
    ringSoft = Palette.Neutral500A20,
    overlay = Palette.Neutral950A40,
    today = Color(0xFFDC2626),
    todayFill = Color(0xFFDC2626),
    onToday = Color.White,
    isDark = false,
)

val DarkGoyoColors = GoyoColors(
    background = Palette.Neutral950,
    foreground = Palette.Neutral50,
    card = Palette.Neutral900,
    muted = Palette.Neutral800,
    mutedForeground = Palette.Neutral400,
    tintedForeground = Palette.Neutral350,
    border = Palette.Neutral750,
    input = Palette.Neutral550,
    primary = Palette.Neutral200,
    primaryForeground = Palette.Neutral900,
    accent = Palette.Neutral800,
    destructive = Palette.Red400,
    destructiveFill = Palette.Red600,
    onDestructive = Color.White,
    ring = Palette.Neutral500,
    ringSoft = Palette.Neutral500A20,
    overlay = Palette.Neutral950A40,
    today = Color(0xFFEF4444),
    todayFill = Color(0xFFDC2626),
    onToday = Color.White,
    isDark = true,
)
