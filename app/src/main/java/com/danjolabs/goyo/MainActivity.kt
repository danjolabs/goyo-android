package com.danjolabs.goyo

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.danjolabs.goyo.app.GoyoApp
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
            GoyoTheme {
                GoyoApp(app.store, link = link, onLinkFollowed = { link = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        linkOf(intent)?.let { link = it }
    }

    override fun onStop() {
        super.onStop()
        app.saveNow()
    }

    private fun linkOf(intent: Intent?): DeepLink? = intent?.dataString?.let(DeepLinks::parse)
}
