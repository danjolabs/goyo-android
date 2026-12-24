package com.danjolabs.goyo.feature.settings

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.backup.GoyoBackup
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Settings → Export JSON and Import JSON, with a stand-in for the system's file picker. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class DataFilesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val store = canvasStore()
    private val file: File get() = tmp.root.resolve("goyo.json")
    private var suggestedName: String? = null

    /** Picks [file] at once, or nothing when [cancel]. */
    private fun settings(cancel: Boolean = false) {
        val picker = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                if (contract is ActivityResultContracts.CreateDocument) suggestedName = input as String
                dispatchResult(requestCode, if (cancel) null else Uri.fromFile(file))
            }
        }
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = picker
        }
        rule.setGoyo(store) {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) { SettingsScreen(onBack = {}) }
        }
    }

    private fun tapAndWaitFor(row: String, text: String) {
        rule.onNodeWithText(row).performClick()
        rule.waitUntilAtLeastOneExists(hasText(text), 5_000)
    }

    @Test fun exportWritesOverALongerFile() {
        file.writeText("x".repeat(1_000_000))
        settings()
        tapAndWaitFor("Export JSON", "Exported")
        assertEquals("goyo-2026-12-03.json", suggestedName)
        assertEquals(GoyoBackup.Import.Ready(store.toData()), GoyoBackup.read(file.readText()))
    }

    @Test fun importAsksThenReplacesAndCanBeUndone() {
        val before = store.toData()
        val other = GoyoStore.empty(GoyoStore.CanvasClock).apply { inbox.add("From the old phone") }.toData()
        file.writeText(GoyoBackup.export(other))
        settings()
        tapAndWaitFor("Import JSON", "Replace everything?")
        assertEquals(before, store.toData())
        rule.onNodeWithText("Replace").performClick()
        rule.waitForIdle()
        assertEquals(other, store.toData())
        rule.onNodeWithText("Undo").performClick()
        assertEquals(before, store.toData())
    }

    @Test fun anotherFileChangesNothing() {
        val before = store.toData()
        file.writeText("{}")
        settings()
        tapAndWaitFor("Import JSON", "This isn't a file exported from this app")
        assertEquals(before, store.toData())
    }

    @Test fun pickingNothingDoesNothing() {
        settings(cancel = true)
        rule.onNodeWithText("Import JSON").performClick()
        rule.onNodeWithText("Export JSON").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Replace everything?").assertDoesNotExist()
        rule.onNodeWithText("Exported").assertDoesNotExist()
    }
}
