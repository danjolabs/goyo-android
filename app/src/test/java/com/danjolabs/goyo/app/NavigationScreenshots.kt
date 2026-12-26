package com.danjolabs.goyo.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.settings.ThemeChoice
import com.danjolabs.goyo.feature.search.SearchScreen
import com.danjolabs.goyo.feature.settings.SettingsScreen
import com.danjolabs.goyo.feature.trash.TrashScreen
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.navigation.AppNavigator
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import com.danjolabs.goyo.testing.shoot
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Row 12 "Mobile navigation" (`12-mobile-drawer-and-search-*`) and the multi-select frames of boards 02–04. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class NavigationScreenshots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val store = canvasStore()

    private fun app(start: Destination, store: GoyoStore = this.store, nav: AppNavigator = AppNavigator(start)) =
        rule.setGoyo(store) { GoyoApp(store, start, nav) }

    private fun longPress(text: String) {
        rule.onNodeWithText(text).performTouchInput { longClick() }
        rule.waitForIdle()
    }

    @Test fun drawerA() {
        app(Destination.Inbox, nav = AppNavigator(Destination.Inbox).apply { drawerOpen = true })
        rule.shoot("12-mobile-drawer-and-search-a")
    }

    @Test fun searchB() {
        rule.setGoyo(store) { SearchScreen(Destination.Memos, onClose = {}, initialQuery = "ba") }
        rule.shoot("12-mobile-drawer-and-search-b")
    }

    @Test fun settingsC() {
        rule.setGoyo(store) { SettingsScreen(onBack = {}, version = "v0.0.2-dev.12+1a2b3c4") }
        rule.shoot("12-mobile-drawer-and-search-c")
        rule.onNodeWithText("Theme").performClick()
        rule.onNodeWithText("Dark").performClick()
        assertEquals(ThemeChoice.Dark, store.theme)
        rule.onNodeWithText("Theme").performClick()
        rule.shoot("settings-theme")
    }

    @Test fun trash() {
        store.tasks.delete(sampleId(102))
        store.appointments.deleteGroup(sampleId(315))
        store.inbox.delete(store.inbox.items.first().id)
        store.memos.delete(sampleId(204))
        rule.setGoyo(store) { TrashScreen(onBack = {}) }
        rule.shoot("settings-trash")
        rule.onNodeWithText("Set up the new NAS").performClick()
        rule.shoot("settings-trash-menu")
    }

    @Test fun inboxMultiSelect() {
        app(Destination.Inbox)
        longPress("Groceries")
        rule.shoot("02-mobile-multi-select-a")
        rule.onNodeWithText("Busan trip in spring? Check the cherry blossom forecast first").performClick()
        rule.onNodeWithText("Call the dentist about Friday").performClick()
        rule.shoot("02-mobile-multi-select-b")
        rule.onNodeWithText("Delete").performClick()
        rule.shoot("02-mobile-multi-select-c")
    }

    @Test fun tasksMultiSelect() {
        app(Destination.Tasks)
        longPress("Set up the new NAS")
        rule.onNodeWithText("Clean up the shared drive").performClick()
        rule.shoot("03-mobile-multi-select-a")
        rule.onNodeWithText("Delete").performClick()
        rule.shoot("03-mobile-multi-select-b")
    }

    @Test fun memosMultiSelect() {
        app(Destination.Memos)
        longPress("Home address")
        rule.onNodeWithText("Packing list").performClick()
        rule.shoot("04-mobile-multi-select-a")
        rule.onNodeWithText("Delete").performClick()
        rule.shoot("04-mobile-multi-select-b")
    }
}
