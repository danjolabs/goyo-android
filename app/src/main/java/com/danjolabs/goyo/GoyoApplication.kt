package com.danjolabs.goyo

import android.app.Application
import com.danjolabs.goyo.data.DevicePrefs
import com.danjolabs.goyo.data.GoyoPersistence
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.StoreAutoSaver
import com.danjolabs.goyo.widget.GoyoWidgets
import java.io.File

/**
 * Holds the process's one [store], so the activity and the home-screen widgets read and change the same data.
 * The store starts from the saved file (empty on the first run) and saves itself after each change; each save
 * redraws the widgets.
 */
class GoyoApplication : Application() {
    private class Loaded(val store: GoyoStore, val saver: StoreAutoSaver)

    /** Made on first use, which may be a widget's update with no activity around. */
    private val loaded by lazy {
        val persistence = GoyoPersistence(File(filesDir, GoyoPersistence.FILE_NAME))
        val store = GoyoStore.empty().apply {
            persistence.load()?.let(::restore)
            purgeExpiredTrash()
        }
        DevicePrefs(this).bind(store)
        val saver = StoreAutoSaver(store, persistence, onSaved = { GoyoWidgets.updateAll(this) })
        Loaded(store, saver.also { it.start() })
    }

    val store: GoyoStore get() = loaded.store

    /** Saves in the background (the activity's onStop). */
    fun saveNow() = loaded.saver.saveNow()

    /** Saves and returns once written. */
    suspend fun flush() = loaded.saver.flush()
}
