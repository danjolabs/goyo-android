package com.danjolabs.goyo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.LocalAppNavigator
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/**
 * A destination's screen: [header], the content, and the bottom nav.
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
    /** Floats over the content, above the nav: a [GoyoFab] or [NewItemFab]. */
    fab: @Composable BoxScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val nav = LocalAppNavigator.current
    val toaster = LocalToaster.current
    val imeVisible = WindowInsets.isImeVisible
    Box(modifier.fillMaxSize().background(Goyo.colors.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            header()
            Box(Modifier.weight(1f)) {
                Column(Modifier.fillMaxSize()) { content() }
                fab()
            }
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
 * [bottomBar] is a [BottomBar] or a [KeyboardBar]; it rides above the keyboard. [toastOffset] is for a page without
 * one; with a bar, add the bar's height.
 */
@Composable
fun PageScaffold(
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
    toastOffset: androidx.compose.ui.unit.Dp = 16.dp,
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
