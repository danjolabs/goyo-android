package com.danjolabs.goyo.data.settings

import android.content.Context
import androidx.compose.runtime.snapshotFlow
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.danjolabs.goyo.data.GoyoData
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.appointments.GroupView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

private val Context.devicePrefs: DataStore<Preferences> by preferencesDataStore(name = "device")

/**
 * Settings that belong to this device, not to the user's data: they are kept in DataStore and never go into the
 * data ([GoyoData]) or, later, sync. For now: the group page's Summary / Timeline choice and
 * the theme. The area filter and other screen state stay in memory.
 */
class DevicePrefs(
    private val dataStore: DataStore<Preferences>,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    constructor(context: Context) : this(context.applicationContext.devicePrefs)

    private var watching: Job? = null

    /**
     * Reads the saved values into [store], then saves each later change. The read is synchronous, before the first
     * frame, like the data: it is one small file.
     */
    fun bind(store: GoyoStore) {
        val prefs = runBlocking { dataStore.data.first() }
        prefs[GROUP_VIEW]?.let { name -> GroupView.entries.firstOrNull { it.name == name } }
            ?.let { store.appointments.view = it }
        prefs[THEME]?.let { name -> ThemeChoice.entries.firstOrNull { it.name == name } }
            ?.let { store.theme = it }
        fun current() = store.appointments.view to store.theme
        var saved = current()
        watching?.cancel()
        watching = scope.launch {
            // Compared with what was saved rather than dropping the first value, so a change made before this
            // starts collecting is still saved.
            snapshotFlow { current() }.collect { now ->
                if (now != saved) {
                    val (view, theme) = now
                    dataStore.edit {
                        it[GROUP_VIEW] = view.name
                        it[THEME] = theme.name
                    }
                    saved = now
                }
            }
        }
    }

    fun stop() {
        watching?.cancel()
        watching = null
    }

    private companion object {
        val GROUP_VIEW = stringPreferencesKey("groupView")
        val THEME = stringPreferencesKey("theme")
    }
}
