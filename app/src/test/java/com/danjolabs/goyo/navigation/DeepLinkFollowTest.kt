package com.danjolabs.goyo.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import com.danjolabs.goyo.app.GoyoApp
import com.danjolabs.goyo.screenshot.PHONE
import com.danjolabs.goyo.screenshot.canvasStore
import com.danjolabs.goyo.screenshot.setGoyo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The shell following a link from outside the app. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class DeepLinkFollowTest {
    @get:Rule val rule = createComposeRule()

    private val store = canvasStore()
    private var link by mutableStateOf<DeepLink?>(null)
    private val navigator = AppNavigator(Destination.Overview)

    private fun follow(uri: String) {
        link = DeepLinks.parse(uri)
        rule.waitForIdle()
    }

    private fun show() = rule.setGoyo(store) {
        GoyoApp(store, navigator = navigator, link = link, onLinkFollowed = { link = null })
    }

    @Test fun newInboxItemOpensTheAddRowReadyToType() {
        show()
        navigator.settingsOpen = true
        follow("goyo://inbox/new")
        assertEquals(Destination.Inbox, navigator.current)
        assertEquals(false, navigator.settingsOpen)
        assertNull(navigator.request)
        assertNull(link)
        val field = rule.onNode(hasSetTextAction())
        field.assertIsFocused()
        field.performTextInput("Buy stamps")
        field.performImeAction()
        assertEquals("Buy stamps", store.inbox.items.last().title)
    }

    @Test fun aTaskLinkOpensTheTask() {
        show()
        val task = store.tasks.items.first()
        follow("goyo://tasks/${task.id}")
        assertEquals(Destination.Tasks, navigator.current)
        assertNull(navigator.request)
        rule.onNodeWithText(task.title).assertExists()
    }
}
