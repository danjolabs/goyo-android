package com.danjolabs.goyo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.danjolabs.goyo.app.GoyoApp
import com.danjolabs.goyo.ui.theme.GoyoTheme

class MainActivity : ComponentActivity() {
    private val app get() = application as GoyoApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GoyoTheme {
                GoyoApp(app.store)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        app.saveNow()
    }
}
