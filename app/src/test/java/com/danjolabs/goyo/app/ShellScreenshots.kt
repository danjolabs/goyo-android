package com.danjolabs.goyo.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.PHONE_DARK
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import com.danjolabs.goyo.testing.shoot
import com.danjolabs.goyo.ui.components.AreaDot
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.BottomBar
import com.danjolabs.goyo.ui.components.ButtonVariant
import com.danjolabs.goyo.ui.components.GoyoButton
import com.danjolabs.goyo.ui.components.GoyoChip
import com.danjolabs.goyo.ui.components.GoyoIconButton
import com.danjolabs.goyo.ui.components.GoyoSwitch
import com.danjolabs.goyo.ui.components.GoyoTabs
import com.danjolabs.goyo.ui.components.PagerDots
import com.danjolabs.goyo.ui.components.SectionLabel
import com.danjolabs.goyo.ui.components.SplitButton
import com.danjolabs.goyo.ui.components.Toast
import com.danjolabs.goyo.ui.components.ToastMessage
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.AreaColor
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The shell and the shared components on prototype/main. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class ShellScreenshots {
    @get:Rule val rule = createComposeRule()

    @Test fun inboxList() {
        val app = canvasStore()
        rule.setGoyo(app) { GoyoApp(app, start = Destination.Inbox) }
        rule.shoot("shell-inbox-list")
    }

    @Test fun inboxAdding() {
        val app = canvasStore()
        rule.setGoyo { GoyoApp(app, start = Destination.Inbox) }
        rule.onNodeWithContentDescription("New").performClick()
        rule.shoot("shell-inbox-adding")
    }

    @Test
    @Config(qualifiers = PHONE_DARK)
    fun inboxListDark() {
        val app = canvasStore()
        rule.setGoyo(dark = true) { GoyoApp(app, start = Destination.Inbox) }
        rule.shoot("shell-inbox-list-dark")
    }

    @Test fun components() {
        rule.setGoyo {
            Column {
                BackHeader(onBack = {}, center = "12 of 37", actions = { GoyoIconButton(GoyoIcons.Share, "Share", {}) })
                GoyoTabs(listOf("Open", "Due", "Backlog", "Archived"), 1, {})
                SectionLabel("Pinned")
                SectionLabel("Dec 11th (Fri) · in 8 days")
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GoyoChip("All", true, {})
                    GoyoChip("Personal", false, {}, leading = { AreaDot(AreaColor.Blue) })
                    GoyoChip("Work", false, {}, leading = { AreaDot(AreaColor.Gray) })
                    GoyoChip("Family", false, {}, leading = { AreaDot(AreaColor.Brown) })
                }
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoyoButton("Cancel", {}, variant = ButtonVariant.Outline)
                    GoyoButton("Save", {}, variant = ButtonVariant.Primary)
                    GoyoButton("Restore", {
                    }, variant = ButtonVariant.Secondary, icon = GoyoIcons.Restore, compact = true)
                    GoyoSwitch(true, {})
                    GoyoSwitch(false, {})
                }
                PagerDots(index = 11, total = 37)
                PagerDots(index = 1, total = 4)
                Toast(
                    ToastMessage("Deleted “Wi-Fi password at the studio”", onAction = {
                    }),
                    {},
                    Modifier.padding(16.dp),
                )
                BottomBar {
                    GoyoIconButton(GoyoIcons.Previous, "Previous", {}, enabled = false)
                    SplitButton("Task", GoyoIcons.Tasks, {}, {})
                    GoyoIconButton(GoyoIcons.Delete, "Delete", {})
                    GoyoIconButton(GoyoIcons.Edit, "Edit", {})
                    GoyoIconButton(GoyoIcons.Next, "Next", {})
                }
                Column(Modifier.fillMaxWidth()) {}
            }
        }
        rule.shoot("shell-components")
    }
}
