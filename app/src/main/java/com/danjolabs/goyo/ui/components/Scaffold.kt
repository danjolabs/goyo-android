package com.danjolabs.goyo.ui.components

import com.danjolabs.goyo.data.Id
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/** Something another screen asks a destination to open (search results, the drawer). */
sealed interface OpenRequest {
    data class InboxItem(val id: Id) : OpenRequest
    data class Task(val id: Id) : OpenRequest
    data class Memo(val id: Id) : OpenRequest
    data class AppointmentGroup(val id: Id) : OpenRequest

    /** The drawer's "Archived tasks": the Tasks list on its Archived tab. */
    data object ArchivedTasks : OpenRequest
}

/**
 * Which destination is showing, and how to switch. Provided by the app shell. Also holds the shell's overlays:
 * the ☰ drawer, the search screen (opened from [searchFrom]) and Settings.
 */
@Stable
class AppNavigator(initial: Destination, private val onChange: (Destination) -> Unit = {}) {
    var current by androidx.compose.runtime.mutableStateOf(initial)
        private set

    var drawerOpen by androidx.compose.runtime.mutableStateOf(false)

    /** The destination whose top bar opened search; null while search is closed. */
    var searchFrom by androidx.compose.runtime.mutableStateOf<Destination?>(null)

    var settingsOpen by androidx.compose.runtime.mutableStateOf(false)

    /** The drawer's Trash, over the destinations like Settings. */
    var trashOpen by androidx.compose.runtime.mutableStateOf(false)

    /** A pending [OpenRequest]; the destination that handles it sets it back to null. */
    var request by androidx.compose.runtime.mutableStateOf<OpenRequest?>(null)

    fun openSearch() {
        searchFrom = current
    }

    /** Goes to [d] and asks it to open [r]. */
    fun open(d: Destination, r: OpenRequest) {
        request = r
        if (d != current) {
            current = d
            onChange(d)
        }
    }

    /** Bumped each time the current destination is tapped again in the nav (screens may scroll to top). */
    var reselectCount by mutableIntStateOf(0)
        private set

    fun select(d: Destination) {
        if (d == current) reselectCount++ else current = d
        onChange(d)
    }

    companion object {
        /**
         * Keeps where the user is across rotation and process death: the destination, and whether search, Settings
         * or Trash covers it. The drawer and a pending request are moments, not places, so they aren't kept.
         */
        fun saver(onChange: (Destination) -> Unit = {}): androidx.compose.runtime.saveable.Saver<AppNavigator, Any> =
            androidx.compose.runtime.saveable.listSaver(
                save = { listOf(it.current.name, it.searchFrom?.name, it.settingsOpen, it.trashOpen) },
                restore = { v ->
                    AppNavigator(Destination.valueOf(v[0] as String), onChange).apply {
                        searchFrom = (v[1] as String?)?.let(Destination::valueOf)
                        settingsOpen = v[2] as Boolean
                        trashOpen = v[3] as Boolean
                    }
                },
            )
    }
}

val LocalAppNavigator = staticCompositionLocalOf { AppNavigator(Destination.Overview) }

/**
 * A destination's screen: [header], the content, and the bottom nav (`mshell` on the canvas).
 *
 * While the keyboard is up the nav hides and [keyboardBar] (if any) sits right above the keyboard, as in
 * the canvas's "adding inline" and edit frames. Toasts float 16 dp above the nav.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DestinationScaffold(
    destination: Destination,
    inboxCount: Int,
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    keyboardBar: (@Composable () -> Unit)? = null,
    /** Replaces the bottom nav, e.g. the multi-select bar with Delete. */
    bottomBar: (@Composable () -> Unit)? = null,
    overlay: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val nav = LocalAppNavigator.current
    val toaster = LocalToaster.current
    val imeVisible = WindowInsets.isImeVisible
    Box(modifier.fillMaxSize().background(Goyo.colors.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            header()
            Column(Modifier.weight(1f)) { content() }
            when {
                keyboardBar != null -> keyboardBar()
                bottomBar != null -> bottomBar()
                !imeVisible -> BottomNav(destination, inboxCount, nav::select)
            }
        }
        ToastHost(toaster, bottomOffset = GoyoDimens.bottomNavHeight + 16.dp)
        overlay()
    }
}

/**
 * A full-screen page with no bottom nav: the item page, the memo page, the task tree, edit screens.
 * [bottomBar] is a [BottomBar] or a [KeyboardBar]; it rides above the keyboard.
 */
@Composable
fun PageScaffold(
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
    toastOffset: androidx.compose.ui.unit.Dp = GoyoDimens.itemBarHeight + 16.dp,
    overlay: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier.fillMaxSize().background(Goyo.colors.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            header()
            Column(Modifier.weight(1f)) { content() }
            bottomBar()
        }
        ToastHost(LocalToaster.current, bottomOffset = toastOffset)
        overlay()
    }
}
