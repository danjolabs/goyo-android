package com.danjolabs.goyo.ui.icons

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.R

/**
 * Every icon the app draws, by what it means here. They are Material Symbols, Rounded style, weight 400, fill 0, 24 dp
 * (google/material-design-icons, Apache 2.0), kept as vector drawables in res/drawable/ic_*.xml: outlines with
 * rounded corners and line ends. Back, the chevrons, undo and a few others are auto-mirrored for right-to-left.
 * Pick icons here, not at the call site, so changing one changes it everywhere. To add one, download
 * `symbols/android/<name>/materialsymbolsrounded/<name>_24px.xml` from that repository, drop its
 * `android:tint` line, save it as res/drawable/ic_<name>.xml and add a property here.
 */
object GoyoIcons {
    // Navigation
    val Back: ImageVector @Composable get() = icon(R.drawable.ic_arrow_back)
    val Menu: ImageVector @Composable get() = icon(R.drawable.ic_menu)
    val Search: ImageVector @Composable get() = icon(R.drawable.ic_search)
    val Settings: ImageVector @Composable get() = icon(R.drawable.ic_settings)
    val Previous: ImageVector @Composable get() = icon(R.drawable.ic_chevron_left)
    val Next: ImageVector @Composable get() = icon(R.drawable.ic_chevron_right)
    val Expand: ImageVector @Composable get() = icon(R.drawable.ic_keyboard_arrow_down)

    // Destinations
    val Inbox: ImageVector @Composable get() = icon(R.drawable.ic_inbox)
    val Tasks: ImageVector @Composable get() = icon(R.drawable.ic_checklist)
    val Today: ImageVector @Composable get() = icon(R.drawable.ic_home)
    val Appointments: ImageVector @Composable get() = icon(R.drawable.ic_event_available)
    val Memos: ImageVector @Composable get() = icon(R.drawable.ic_sticky_note_2)

    // Actions
    val Add: ImageVector @Composable get() = icon(R.drawable.ic_add)
    val AddGroup: ImageVector @Composable get() = icon(R.drawable.ic_create_new_folder)
    val Close: ImageVector @Composable get() = icon(R.drawable.ic_close)
    val Edit: ImageVector @Composable get() = icon(R.drawable.ic_edit)
    val Delete: ImageVector @Composable get() = icon(R.drawable.ic_delete)
    val Copy: ImageVector @Composable get() = icon(R.drawable.ic_content_copy)
    val Share: ImageVector @Composable get() = icon(R.drawable.ic_share)
    val Pin: ImageVector @Composable get() = icon(R.drawable.ic_push_pin)
    val Archive: ImageVector @Composable get() = icon(R.drawable.ic_archive)
    val Restore: ImageVector @Composable get() = icon(R.drawable.ic_unarchive)
    val Reopen: ImageVector @Composable get() = icon(R.drawable.ic_replay)
    val BackToToday: ImageVector @Composable get() = icon(R.drawable.ic_undo)
    val Sort: ImageVector @Composable get() = icon(R.drawable.ic_swap_vert)
    val Sync: ImageVector @Composable get() = icon(R.drawable.ic_sync)
    val More: ImageVector @Composable get() = icon(R.drawable.ic_more_horiz)
    val MoreVertical: ImageVector @Composable get() = icon(R.drawable.ic_more_vert)
    val SelectAll: ImageVector @Composable get() = icon(R.drawable.ic_done_all)

    // States
    val Check: ImageVector @Composable get() = icon(R.drawable.ic_check)
    val Done: ImageVector @Composable get() = icon(R.drawable.ic_check_circle)
    val NotDone: ImageVector @Composable get() = icon(R.drawable.ic_radio_button_unchecked)
    val Checked: ImageVector @Composable get() = icon(R.drawable.ic_check_box)
    val Unchecked: ImageVector @Composable get() = icon(R.drawable.ic_check_box_outline_blank)
    val Time: ImageVector @Composable get() = icon(R.drawable.ic_schedule)

    // Task tree and views
    val Then: ImageVector @Composable get() = icon(R.drawable.ic_arrow_downward)
    val Before: ImageVector @Composable get() = icon(R.drawable.ic_arrow_upward)
    val SummaryView: ImageVector @Composable get() = icon(R.drawable.ic_view_agenda)
    val Carousel: ImageVector @Composable get() = icon(R.drawable.ic_view_sidebar)

    /** The same icons as drawable ids, for views that can't draw an [ImageVector] (home-screen widgets). */
    object Drawables {
        @DrawableRes val Add: Int = R.drawable.ic_add

        @DrawableRes val Inbox: Int = R.drawable.ic_inbox

        @DrawableRes val Tasks: Int = R.drawable.ic_checklist

        @DrawableRes val Appointments: Int = R.drawable.ic_event_available

        @DrawableRes val Memos: Int = R.drawable.ic_sticky_note_2

        @DrawableRes val NotDone: Int = R.drawable.ic_radio_button_unchecked

        @DrawableRes val Open: Int = R.drawable.ic_chevron_right
    }

    @Composable
    private fun icon(@DrawableRes id: Int): ImageVector = ImageVector.vectorResource(id)

    /** An empty 24 × 24 icon: keeps a menu option's text aligned under a checked one. */
    val Blank: ImageVector by lazy { ImageVector.Builder("blank", 24.dp, 24.dp, 24f, 24f).build() }
}
