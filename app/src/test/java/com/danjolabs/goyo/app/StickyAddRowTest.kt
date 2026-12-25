package com.danjolabs.goyo.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.danjolabs.goyo.feature.areas.AreasScreen
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** "+ Add …" sticks to the bottom of a list that is longer than the screen. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class StickyAddRowTest {
    @get:Rule val rule = createComposeRule()

    @Test fun addAreaSticksOnALongList() {
        val store = canvasStore()
        repeat(20) { store.areas.add("Area ${it + 1}") }
        rule.setGoyo(store) { AreasScreen(onBack = {}) }
        rule.onNodeWithText("Area 20").assertDoesNotExist()
        rule.onNodeWithText("Add area").assertIsDisplayed()
    }
}
