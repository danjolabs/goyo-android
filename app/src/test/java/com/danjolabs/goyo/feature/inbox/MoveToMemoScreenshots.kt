package com.danjolabs.goyo.feature.inbox

import com.danjolabs.goyo.feature.inbox.components.MoveToMemoDialog
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.PHONE_DARK
import com.danjolabs.goyo.testing.WindowsWithoutRule
import com.danjolabs.goyo.testing.canvasStore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Move to → Memo, also where a long text and large type leave little room for its buttons. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class MoveToMemoScreenshots {
    private fun shoot(name: String, body: String, dark: Boolean = false) {
        val store = canvasStore()
        val item = store.inbox.add("Wi-Fi password at the studio", body)
        WindowsWithoutRule(store, dark) { MoveToMemoDialog(item, onMove = {}, onDismiss = {}) }
            .shoot("move-to-memo$name")
    }

    @Test fun short() = shoot("", SHORT)

    @Test
    @Config(qualifiers = PHONE_DARK)
    fun dark() = shoot("-dark", SHORT, dark = true)

    @Test fun long() = shoot("-long", LONG)

    @Test
    @Config(fontScale = 2f)
    fun longInLargeText() = shoot("-long-large-text", LONG)

    /** What a small phone has left above its keyboard. */
    @Test
    @Config(qualifiers = "w360dp-h380dp-xxhdpi", fontScale = 2f)
    fun longInLargeTextAboveAKeyboard() = shoot("-long-large-text-keyboard", LONG)

    private companion object {
        const val SHORT = "Network: studio-5G\nPassword: 1234-5678\nAsk for the guest one"
        val LONG = (1..60).joinToString("\n") { "Line $it of a long text that was captured in one go" }
    }
}
