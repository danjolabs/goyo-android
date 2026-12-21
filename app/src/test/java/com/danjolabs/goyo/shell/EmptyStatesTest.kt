package com.danjolabs.goyo.shell

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.danjolabs.goyo.app.GoyoApp
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.screenshot.PHONE
import com.danjolabs.goyo.screenshot.setGoyo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A first run: every list says it's empty instead of showing only "+ Add …". */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class EmptyStatesTest {
    @get:Rule val rule = createComposeRule()
    private val store = GoyoStore.empty(GoyoStore.CanvasClock)

    @Test fun inbox() = shows(Destination.Inbox, "Nothing to triage")
    @Test fun memos() = shows(Destination.Memos, "No memos yet")
    @Test fun appointments() = shows(Destination.Appointments, "No appointments yet")

    private fun shows(d: Destination, text: String) {
        rule.setGoyo(store) { GoyoApp(store, d) }
        rule.onNodeWithText(text).assertExists()
    }
}
