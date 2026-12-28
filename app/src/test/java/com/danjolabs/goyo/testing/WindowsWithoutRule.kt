package com.danjolabs.goyo.testing

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.core.view.children
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.Toaster
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.time.Duration
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowChoreographer

/**
 * [content] in an activity of its own, for a dialog with a text field: a Compose rule waits for its window to be idle,
 * which on Robolectric never happens. The test's class can't have such a rule either, as it holds back every
 * recomposition. Nodes are found in any window, by their text or description.
 */
class WindowsWithoutRule(store: GoyoStore, dark: Boolean = false, content: @Composable () -> Unit) {
    private val toaster = Toaster()

    init {
        // Else a frame is due at once, and an animation asks for the next one before the clock moves on.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(FRAME)
        Robolectric.buildActivity(ComponentActivity::class.java).setup().get().setContent {
            GoyoTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalGoyoStore provides store, LocalToaster provides toaster) {
                    Box(Modifier.fillMaxSize().background(Goyo.colors.background)) { content() }
                }
            }
        }
        someFrames()
    }

    fun click(label: String) {
        node(label, "can be clicked") { SemanticsActions.OnClick in it.config }
            .config[SemanticsActions.OnClick].action!!.invoke()
        someFrames()
    }

    /** Replaces the text of the field that holds [old]. */
    fun type(old: String, new: String) {
        node(old, "is a field") { SemanticsActions.SetText in it.config }
            .config[SemanticsActions.SetText].action!!.invoke(AnnotatedString(new))
        someFrames()
    }

    fun shows(label: String): Boolean = nodes().any { label in it.labels() }

    fun enabled(label: String): Boolean =
        SemanticsProperties.Disabled !in node(label, "can be clicked") { SemanticsActions.OnClick in it.config }.config

    /** Captures every window to app/build/screenshots/<name>.png. */
    @OptIn(ExperimentalRoborazziApi::class)
    fun shoot(name: String) = captureScreenRoboImage("build/screenshots/$name.png")

    private fun node(label: String, what: String, matches: (SemanticsNode) -> Boolean): SemanticsNode =
        nodes().lastOrNull { label in it.labels() && matches(it) } ?: error("Nothing with \"$label\" $what")

    private fun nodes(): List<SemanticsNode> = WindowInspector.getGlobalWindowViews().flatMap(::descendants)
        .filterIsInstance<ViewRootForTest>()
        .flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }

    private fun descendants(view: View): List<View> =
        listOf(view) + (view as? ViewGroup)?.children?.flatMap(::descendants).orEmpty()

    private fun SemanticsNode.labels(): List<String> = listOfNotNull(
        config.getOrNull(SemanticsProperties.EditableText)?.text,
    ) + config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

    private fun someFrames() = repeat(40) { shadowOf(Looper.getMainLooper()).idleFor(FRAME) }

    private companion object {
        val FRAME: Duration = Duration.ofMillis(16)
    }
}
