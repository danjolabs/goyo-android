package com.danjolabs.goyo

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.danjolabs.goyo.app.GoyoApp
import com.danjolabs.goyo.data.settings.ThemeChoice
import com.danjolabs.goyo.navigation.DeepLink
import com.danjolabs.goyo.navigation.DeepLinks
import com.danjolabs.goyo.ui.theme.GoyoTheme

class MainActivity : ComponentActivity() {
    private val app get() = application as GoyoApplication

    /** A `goyo://` link this activity was started or brought forward with, until the app has followed it. */
    private var link by mutableStateOf<DeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // After recreation the saved navigation already reflects the link.
        if (savedInstanceState == null) link = linkOf(intent)
        setContent {
            val dark = when (app.store.theme) {
                ThemeChoice.System -> isSystemInDarkTheme()
                ThemeChoice.Light -> false
                ThemeChoice.Dark -> true
            }
            LaunchedEffect(dark) { matchSystemBars(dark) }
            GoyoTheme(darkTheme = dark) {
                GoyoApp(app.store, link = link, onLinkFollowed = { link = null })
            }
        }
    }

    /** By default the icons in the system bars follow the device's theme, which the app's can differ from. */
    private fun matchSystemBars(dark: Boolean) = enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
        navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
    )

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        linkOf(intent)?.let { link = it }
    }

    override fun onStop() {
        super.onStop()
        app.saveNow()
    }

    private fun linkOf(intent: Intent?): DeepLink? = intent?.dataString?.let(DeepLinks::parse)

    private companion object {
        /** The defaults of [enableEdgeToEdge], which are private to it. */
        val LIGHT_SCRIM = Color.argb(0xe6, 0xff, 0xff, 0xff)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
