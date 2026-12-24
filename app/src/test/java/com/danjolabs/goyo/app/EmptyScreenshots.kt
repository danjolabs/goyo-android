package com.danjolabs.goyo.app

import androidx.compose.ui.test.junit4.createComposeRule
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.PHONE_DARK
import com.danjolabs.goyo.testing.setGoyo
import com.danjolabs.goyo.testing.shoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The four lists before anything is added. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class EmptyScreenshots {
    @get:Rule val rule = createComposeRule()

    private fun shoot(start: Destination, name: String, dark: Boolean = false) {
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        rule.setGoyo(store, dark = dark) { GoyoApp(store, start = start) }
        rule.shoot(name)
    }

    @Test fun `empty-inbox`() = shoot(Destination.Inbox, "empty-inbox")

    @Test fun `empty-tasks`() = shoot(Destination.Tasks, "empty-tasks")

    @Test fun `empty-appointments`() = shoot(Destination.Appointments, "empty-appointments")

    @Test fun `empty-memos`() = shoot(Destination.Memos, "empty-memos")

    @Config(qualifiers = PHONE_DARK)
    @Test
    fun `empty-inbox-dark`() = shoot(Destination.Inbox, "empty-inbox-dark", dark = true)

    @Config(qualifiers = PHONE_DARK)
    @Test
    fun `empty-tasks-dark`() = shoot(Destination.Tasks, "empty-tasks-dark", dark = true)

    @Config(qualifiers = PHONE_DARK)
    @Test
    fun `empty-appointments-dark`() = shoot(Destination.Appointments, "empty-appointments-dark", dark = true)

    @Config(qualifiers = PHONE_DARK)
    @Test
    fun `empty-memos-dark`() = shoot(Destination.Memos, "empty-memos-dark", dark = true)
}
