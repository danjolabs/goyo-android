package com.danjolabs.goyo

import android.app.UiModeManager
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.danjolabs.goyo.testing.PHONE
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class MainActivityTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun nightMode(): Int {
        rule.waitForIdle()
        return shadowOf(rule.activity.getSystemService(UiModeManager::class.java)).applicationNightMode
    }

    private fun choose(theme: String) {
        rule.onNodeWithText("Theme").performClick()
        rule.onNodeWithText(theme).performClick()
    }

    @Test fun theSystemIsToldTheThemeAndSettingsStaysOpen() {
        rule.onNodeWithContentDescription("Open menu").performClick()
        rule.onNodeWithText("Settings").performClick()
        choose("Dark")
        assertEquals(UiModeManager.MODE_NIGHT_YES, nightMode())

        // As the system does when the theme it shows changes.
        rule.activityRule.scenario.recreate()
        rule.onNodeWithText("Theme").assertExists()
        assertEquals(UiModeManager.MODE_NIGHT_YES, nightMode())

        choose("Light")
        assertEquals(UiModeManager.MODE_NIGHT_NO, nightMode())
        choose("System")
        assertEquals(UiModeManager.MODE_NIGHT_AUTO, nightMode())
    }
}
