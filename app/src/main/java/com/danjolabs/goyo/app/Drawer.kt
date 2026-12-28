package com.danjolabs.goyo.app

import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.navigation.LocalAppNavigator
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.count
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/**
 * The ☰ drawer: over the screen with a scrim, 300 wide, no logo. Trash and Settings are at its foot.
 * Tapping the scrim, an item or Back closes it.
 * For TalkBack it is the pane "Menu", and its first item takes focus; [GoyoApp] hides what is behind it.
 */
@Composable
fun NavDrawer() {
    val nav = LocalAppNavigator.current
    val store = LocalGoyoStore.current
    val c = Goyo.colors
    val open = nav.drawerOpen
    BackHandler(open) { nav.drawerOpen = false }
    fun close() {
        nav.drawerOpen = false
    }
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(open, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(c.overlay)
                    .semantics {
                        contentDescription = "Close menu"
                        // It fills the screen, so by position it would come before the menu's items.
                        traversalIndex = 1f
                    }
                    .clickable(
                        remember {
                            MutableInteractionSource()
                        },
                        indication = null,
                        role = Role.Button,
                    ) { close() },
            )
        }
        AnimatedVisibility(open, enter = slideInHorizontally { -it }, exit = slideOutHorizontally { -it }) {
            val firstItem = remember { FocusRequester() }
            val touchExploration = rememberTouchExploration()
            LaunchedEffect(Unit) { firstItem.requestFocus() }
            val shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp)
            Column(
                Modifier
                    .semantics {
                        paneTitle = "Menu"
                        isTraversalGroup = true
                    }
                    .width(300.dp)
                    .fillMaxHeight()
                    .shadow(24.dp, shape)
                    .background(c.background, shape)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Spacer(Modifier.weight(1f))
                val trashed = store.trash.size
                DrawerItem(
                    "Trash",
                    GoyoIcons.Delete,
                    Modifier
                        // Under touch a button can't take focus, but TalkBack follows the focus to find the menu.
                        .focusProperties { if (touchExploration) canFocus = true }
                        .focusRequester(firstItem),
                    trailing = trashed.takeIf { it > 0 }?.toString(),
                    description = trashed.takeIf { it > 0 }?.let { "Trash, ${count(it, "item")}" },
                ) {
                    close()
                    nav.trashOpen = true
                }
                DrawerRule()
                DrawerItem("Settings", GoyoIcons.Settings) {
                    close()
                    nav.settingsOpen = true
                }
            }
        }
    }
}

@Composable
private fun rememberTouchExploration(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
    }
}

/** `.mdrawer hr`. */
@Composable
private fun DrawerRule() {
    Hairline(Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
}

/** `.mdrawer .di`: 48 tall pill row, 20 px icon, 15 px label. [description] is read in place of its texts. */
@Composable
private fun DrawerItem(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    description: String? = null,
    onClick: () -> Unit,
) {
    val c = Goyo.colors
    Row(
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = GoyoDimens.targetMin)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (description != null) contentDescription = description }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        GoyoIcon(icon, null, tint = c.foreground)
        Text(label, Modifier.weight(1f), color = c.foreground, maxLines = 1, style = Goyo.type.control)
        if (trailing != null) {
            Text(trailing, style = Goyo.type.rowMeta.copy(fontSize = 13.sp), color = c.mutedForeground)
        }
    }
}
