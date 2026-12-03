package com.danjolabs.goyo.screenshot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.ui.GoyoApp
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.BottomBar
import com.danjolabs.goyo.ui.components.ButtonVariant
import com.danjolabs.goyo.ui.components.Destination
import com.danjolabs.goyo.ui.components.GoyoButton
import com.danjolabs.goyo.ui.components.GoyoChip
import com.danjolabs.goyo.ui.components.GoyoIconButton
import com.danjolabs.goyo.ui.components.GoyoSwitch
import com.danjolabs.goyo.ui.components.GoyoTabs
import com.danjolabs.goyo.ui.components.OneTimeHint
import com.danjolabs.goyo.ui.components.PagerDots
import com.danjolabs.goyo.ui.components.PersonaDot
import com.danjolabs.goyo.ui.components.SectionLabel
import com.danjolabs.goyo.ui.components.SplitButton
import com.danjolabs.goyo.ui.components.Toast
import com.danjolabs.goyo.ui.components.ToastMessage
import com.danjolabs.goyo.ui.icons.Lucide
import com.danjolabs.goyo.ui.theme.PersonaColor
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
        rule.setGoyo(canvasStore()) { GoyoApp(canvasStore(), start = Destination.Inbox) }
        rule.shoot("shell-inbox-list")
    }

    @Test fun inboxAdding() {
        rule.setGoyo { GoyoApp(canvasStore(), start = Destination.Inbox) }
        rule.onNodeWithText("Add item").performClick()
        rule.shoot("shell-inbox-adding")
    }

    @Test @Config(qualifiers = PHONE_DARK) fun inboxListDark() {
        rule.setGoyo(dark = true) { GoyoApp(canvasStore(), start = Destination.Inbox) }
        rule.shoot("shell-inbox-list-dark")
    }

    @Test fun components() {
        rule.setGoyo {
            Column {
                BackHeader(onBack = {}, center = "12 of 37", actions = { GoyoIconButton(Lucide.Share2, "Share", {}) })
                GoyoTabs(listOf("No deadline", "Due", "Done", "Shelved"), 1, {})
                OneTimeHint("Long-press a task to reorder it.", "demo", mutableStateListOf())
                SectionLabel("Overdue · 2", destructive = true)
                SectionLabel("Fri 11 Dec · in 8 days")
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GoyoChip("All", true, {})
                    GoyoChip("Personal", false, {}, leading = { PersonaDot(PersonaColor.Blue) })
                    GoyoChip("Work", false, {}, leading = { PersonaDot(PersonaColor.Gray) })
                    GoyoChip("Family", false, {}, leading = { PersonaDot(PersonaColor.Brown) })
                }
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoyoButton("Cancel", {}, variant = ButtonVariant.Outline)
                    GoyoButton("Save", {}, variant = ButtonVariant.Primary)
                    GoyoButton("Restore", {}, variant = ButtonVariant.Secondary, icon = Lucide.ArchiveRestore, compact = true)
                    GoyoSwitch(true, {})
                    GoyoSwitch(false, {})
                }
                PagerDots(index = 11, total = 37)
                PagerDots(index = 1, total = 4)
                Toast(ToastMessage("Deleted “Wi-Fi password at the studio”", onAction = {}), {}, Modifier.padding(16.dp))
                BottomBar {
                    GoyoIconButton(Lucide.ChevronLeft, "Previous", {}, enabled = false)
                    SplitButton("Task", Lucide.ListChecks, {}, {})
                    GoyoIconButton(Lucide.Trash2, "Delete", {})
                    GoyoIconButton(Lucide.Pencil, "Edit", {})
                    GoyoIconButton(Lucide.ChevronRight, "Next", {})
                }
                Column(Modifier.fillMaxWidth()) {}
            }
        }
        rule.shoot("shell-components")
    }
}
