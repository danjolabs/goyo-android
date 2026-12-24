package com.danjolabs.goyo

import android.app.Application
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.settings.DevicePrefs
import com.danjolabs.goyo.data.storage.GoyoDatabase
import com.danjolabs.goyo.data.storage.GoyoStorage
import com.danjolabs.goyo.data.storage.StoreAutoSaver
import com.danjolabs.goyo.widget.GoyoWidgets
import kotlinx.coroutines.runBlocking

/**
 * Holds the process's one [store], so the activity and the home-screen widgets read and change the same data.
 * The store starts from the saved data (empty on the first run) and saves itself after each change; each save
 * redraws the widgets.
 */
class GoyoApplication : Application() {
    private class Loaded(val store: GoyoStore, val saver: StoreAutoSaver)

    /** Made on first use, which may be a widget's update with no activity around. */
    private val loaded by lazy {
        val storage = GoyoStorage(GoyoDatabase.open(this))
        // Nothing can be shown before the data is here, so the first use waits for it.
        val saved = runBlocking { storage.load() }
        val store = GoyoStore.empty().apply {
            saved?.let(::restore)
            purgeExpiredTrash()
        }
        DevicePrefs(this).bind(store)
        val saver = StoreAutoSaver(store, storage, onSaved = { GoyoWidgets.updateAll(this) })
        Loaded(store, saver.also { it.start() })
    }

    val store: GoyoStore get() = loaded.store

    /** Saves in the background (the activity's onStop). */
    fun saveNow() = loaded.saver.saveNow()

    /** Saves and returns once written. */
    suspend fun flush() = loaded.saver.flush()
}
