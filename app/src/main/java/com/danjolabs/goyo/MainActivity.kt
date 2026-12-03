package com.danjolabs.goyo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.ViewModel
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.ui.GoyoApp
import com.danjolabs.goyo.ui.theme.GoyoTheme

/** Holds the in-memory store across configuration changes. The prototype has no persistence. */
class AppViewModel : ViewModel() {
    val store = GoyoStore.withSamples()
}

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GoyoTheme {
                GoyoApp(vm.store)
            }
        }
    }
}
