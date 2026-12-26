package com.danjolabs.goyo.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.danjolabs.goyo.app.GoyoApp
import com.danjolabs.goyo.navigation.AppNavigator
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import com.danjolabs.goyo.testing.shoot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class LicensesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    /** The build passes the Maven groups of the release build's libraries. */
    @Test fun everyLibraryHasANotice() {
        val shipped = System.getProperty("goyo.shippedGroups").orEmpty().split(",").filter { it.isNotEmpty() }
        assertTrue("org.jetbrains.kotlin" in shipped)
        val covered = Notice.entries.flatMap { it.groups.toList() }
        assertEquals(
            emptyList<String>(),
            shipped.filter { group -> covered.none { group == it || group.startsWith("$it.") } },
        )
    }

    @Test fun settingsLeadsToTheTextOfALicenseAndBack() {
        val store = canvasStore()
        val navigator = AppNavigator(Destination.Today).apply { settingsOpen = true }
        rule.setGoyo(store) { GoyoApp(store, navigator = navigator) }
        rule.onNodeWithText("Open source licenses").performScrollTo().performClick()
        rule.shoot("settings-licenses")
        rule.onNodeWithText("Pretendard").performClick()
        rule.onNodeWithText("Reserved Font Name Pretendard", substring = true).assertExists()
        rule.shoot("settings-license-text")
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Okio").assertExists()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Version").assertExists()
    }
}
