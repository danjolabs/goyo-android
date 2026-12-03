package com.danjolabs.goyo.ui.components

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

/** Which destination is showing, and how to switch. Provided by the app shell. */
@Stable
class AppNavigator(initial: Destination, private val onChange: (Destination) -> Unit = {}) {
    var current by androidx.compose.runtime.mutableStateOf(initial)
        private set

    /** Bumped each time the current destination is tapped again in the nav (screens may scroll to top). */
    var reselectCount by mutableIntStateOf(0)
        private set

    fun select(d: Destination) {
        if (d == current) reselectCount++ else current = d
        onChange(d)
    }
}

val LocalAppNavigator = staticCompositionLocalOf { AppNavigator(Destination.Today) }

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
