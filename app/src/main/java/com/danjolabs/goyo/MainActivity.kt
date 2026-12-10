package com.danjolabs.goyo

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.AndroidViewModel
import com.danjolabs.goyo.data.DevicePrefs
import com.danjolabs.goyo.data.GoyoPersistence
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.StoreAutoSaver
import com.danjolabs.goyo.app.GoyoApp
import com.danjolabs.goyo.ui.theme.GoyoTheme
import java.io.File

/**
 * Holds the store across configuration changes. It starts from the saved file (empty on the first run) and
 * saves itself after each change.
 */
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val persistence = GoyoPersistence(File(app.filesDir, GoyoPersistence.FILE_NAME))

    /** Loaded synchronously, before the first composition: the file is small and the first frame needs it. */
    val store: GoyoStore = GoyoStore.empty().apply {
        persistence.load()?.let(::restore)
        purgeExpiredTrash()
    }

    private val saver = StoreAutoSaver(store, persistence).also { it.start() }

    private val prefs = DevicePrefs(app).also { it.bind(store) }

    fun saveNow() = saver.saveNow()

    override fun onCleared() {
        saver.saveNow()
        saver.stop()
        prefs.stop()
    }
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

    override fun onStop() {
        super.onStop()
        vm.saveNow()
    }
}
