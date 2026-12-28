package com.danjolabs.goyo.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.danjolabs.goyo.R

/** `--font-family-sans`: Pretendard (bundled, SIL OFL), which also covers Hangul. */
val Pretendard = FontFamily(
    Font(R.font.pretendard_regular, FontWeight.Normal),
    Font(R.font.pretendard_medium, FontWeight.Medium),
    Font(R.font.pretendard_semibold, FontWeight.SemiBold),
    Font(R.font.pretendard_bold, FontWeight.Bold),
)

private val base = TextStyle(
    fontFamily = Pretendard,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

private fun style(size: Int, weight: FontWeight, lineHeight: Float = 1.3f) =
    base.copy(fontSize = size.sp, fontWeight = weight, lineHeight = (size * lineHeight).sp)

/**
 * Type roles used by the mobile frames on the canvas. Sizes are the canvas px, used as sp.
 * The names say where a role is used; the comment gives the canvas class it comes from.
 */
@Immutable
data class GoyoTypography(
    /** `.mhead h1`: page title in the top bar (22, bold). `--text-m-page-title-*` */
    val pageTitle: TextStyle = style(22, FontWeight.Bold),
    /** `.mhead h1.sm`, `.ihead h1`: title next to a back arrow (17, semibold). `--text-m-back-title-*` */
    val backTitle: TextStyle = style(17, FontWeight.SemiBold),
    /** `.ititle`: item and memo page title (22, semibold). */
    val detailTitle: TextStyle = style(22, FontWeight.SemiBold),
    /** `.itext`: read-only body on the item page (16, 1.6 leading). */
    val body: TextStyle = style(16, FontWeight.Normal, 1.6f),
    /** `.mrow .t`, `.mtask .t`: row title (15, medium). */
    val rowTitle: TextStyle = style(15, FontWeight.Medium),
    /** `.mrow .b`, `.mtask .m`: row second line (13). */
    val rowMeta: TextStyle = style(13, FontWeight.Normal),
    /** `.mrow .m`: capture time or last used, tabular figures (12). */
    val rowTime: TextStyle = style(12, FontWeight.Normal).copy(fontFeatureSettings = "tnum"),
    /** `.menu .opt`, `.maddrow.editing`, input text (15). */
    val control: TextStyle = style(15, FontWeight.Normal),
    /** `.btn`, `.maddrow`, toast text (14, medium). `--button-font-*` */
    val button: TextStyle = style(14, FontWeight.Medium),
    /** `.maddrow`, toast message (14, regular). */
    val label: TextStyle = style(14, FontWeight.Normal),
    /** `.chip`, `.mpill` (13, medium). */
    val chip: TextStyle = style(13, FontWeight.Medium),
    /** `.ipage .pos`: "12 of 37" (13, tabular). */
    val position: TextStyle = style(13, FontWeight.Normal).copy(fontFeatureSettings = "tnum"),
    /** `.mi`: bottom nav label (12, medium; semibold when active). `--bottom-nav-label-size` */
    val navLabel: TextStyle = style(12, FontWeight.Medium),
    /** `.mhint`, `.cap`: hint line and caption (12). */
    val caption: TextStyle = style(12, FontWeight.Normal),
    /** `.sec`, `.menu .grp`: section label (11, semibold). `--section-label-*` */
    val section: TextStyle = style(11, FontWeight.SemiBold),
    /** `.badge-count` (10, semibold, tabular). `--badge-count-*` */
    val badge: TextStyle = style(10, FontWeight.SemiBold, 1.6f).copy(fontFeatureSettings = "tnum"),
    /** The title field of an edit screen (19, semibold). */
    val titleInput: TextStyle = detailTitle.copy(fontSize = 19.sp),
    /** The text field that fills an edit screen (15, 1.5 leading). */
    val bodyInput: TextStyle = control.copy(lineHeight = 22.5.sp),
    /** `.mdesc p`: a task's or memo's description on its page (14, 1.55 leading). */
    val description: TextStyle = label.copy(lineHeight = 21.7.sp),
    /** [control] with tabular figures: a day's number, a time that can be changed. */
    val controlFigures: TextStyle = control.copy(fontFeatureSettings = "tnum"),
    /** [label] with tabular figures: the dates of a list of visits. */
    val labelFigures: TextStyle = label.copy(fontFeatureSettings = "tnum"),
    /** `.mgrp`, `.fcard .fg`: a small title in the text, as a block's in the day column (12, semibold). */
    val captionTitle: TextStyle = caption.copy(fontWeight = FontWeight.SemiBold),
    /** [rowMeta] that stands out: a late deadline, a visit's time (13, medium). */
    val rowMetaStrong: TextStyle = rowMeta.copy(fontWeight = FontWeight.Medium),
    /** A row's title in Today's carousel (14, medium). */
    val carouselTitle: TextStyle = label.copy(fontWeight = FontWeight.Medium),
    /** A task's title in the day column (12, medium). */
    val gridTask: TextStyle = caption.copy(fontWeight = FontWeight.Medium),
    /** The hour labels of the day column (11, tabular). */
    val gridHour: TextStyle = rowTime.copy(fontSize = 11.sp, lineHeight = 16.sp),
    /** The labels left of the day column's strips, "All-day" and "Due" (10). */
    val gridStrip: TextStyle = caption.copy(fontSize = 10.sp, lineHeight = 11.sp),
    /** The time on the now line's pill (10, bold, tabular). */
    val gridNow: TextStyle = badge.copy(fontWeight = FontWeight.Bold, lineHeight = 13.sp),
)
