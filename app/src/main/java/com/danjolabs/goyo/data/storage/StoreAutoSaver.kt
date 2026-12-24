package com.danjolabs.goyo.data.storage

import android.util.Log
import androidx.compose.runtime.snapshotFlow
import com.danjolabs.goyo.data.GoyoData
import com.danjolabs.goyo.data.GoyoStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

/**
 * Saves [store] to [storage] after it changes: [snapshotFlow] watches [GoyoStore.toData], waits for
 * [debounceMillis] of quiet, then writes. Its scope outlives the screen, so a save started in onStop finishes even
 * if the activity is going away. [onSaved] runs after each save that changed something.
 */
@OptIn(FlowPreview::class)
class StoreAutoSaver(
    private val store: GoyoStore,
    private val storage: GoyoStorage,
    private val debounceMillis: Long = 500,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val onSaved: suspend () -> Unit = {},
) {
    private var watching: Job? = null

    fun start() {
        if (watching != null) return
        watching = scope.launch { snapshotFlow { store.toData() }.debounce(debounceMillis).collect { write(it) } }
    }

    /** Saves now (onStop). The data is read here, on the caller's thread; the write happens off it. */
    fun saveNow() {
        val data = store.toData()
        scope.launch { write(data) }
    }

    /**
     * Saves now and returns once it is written. For changes made where nothing may be left running to save them
     * later, such as a home-screen widget's action.
     */
    suspend fun flush() = write(store.toData())

    fun stop() {
        watching?.cancel()
        watching = null
    }

    private suspend fun write(data: GoyoData) {
        val changed = try {
            storage.save(data)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Such as a full disk. The next save writes these changes too.
            Log.w("StoreAutoSaver", "Couldn't save", e)
            false
        }
        if (changed) onSaved()
    }
}
