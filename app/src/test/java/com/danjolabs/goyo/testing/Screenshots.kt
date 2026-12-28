package com.danjolabs.goyo.testing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.Toaster
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoTheme
import com.github.takahirom.roborazzi.captureRoboImage

/**
 * Screenshot helpers. Tests run on Robolectric at the canvas's phone size (390 × 844 dp) with the canvas clock
 * (Thu 3 Dec 2026), so a capture can be put next to its canvas frame.
 *
 * Record:  ./gradlew :app:recordRoborazziDebug   (PNGs land in app/build/screenshots/)
 * Run one: ./gradlew :app:recordRoborazziDebug --tests "*InboxScreenshots*"
 */
const val PHONE = "w390dp-h844dp-xxhdpi"
const val PHONE_DARK = "w390dp-h844dp-night-xxhdpi"

/** A store with the canvas sample data on the canvas clock. */
fun canvasStore(): GoyoStore = GoyoStore.withSamples(GoyoStore.CanvasClock)

/** Sets [content] inside the theme with a store and a toaster, with text [fontScale] times as large. */
fun ComposeContentTestRule.setGoyo(
    store: GoyoStore = canvasStore(),
    dark: Boolean = false,
    toaster: Toaster = Toaster(),
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) = setContent {
    GoyoTheme(darkTheme = dark) {
        CompositionLocalProvider(
            LocalGoyoStore provides store,
            LocalToaster provides toaster,
            LocalDensity provides Density(LocalDensity.current.density, fontScale),
        ) {
            Box(Modifier.fillMaxSize().background(Goyo.colors.background)) { content() }
        }
    }
}

/** Captures the whole screen to app/build/screenshots/<name>.png. Name it after the canvas frame id when there is one. */
fun ComposeContentTestRule.shoot(name: String) {
    waitForIdle()
    onRoot().captureRoboImage("build/screenshots/$name.png")
}
