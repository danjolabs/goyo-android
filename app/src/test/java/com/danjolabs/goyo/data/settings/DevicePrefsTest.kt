package com.danjolabs.goyo.data.settings

import androidx.compose.runtime.snapshots.Snapshot
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.appointments.GroupView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DevicePrefsTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun groupViewAndThemeAreRememberedOnTheDevice() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) { tmp.root.resolve("device.preferences_pb") }
        try {
            val first = GoyoStore.empty(GoyoStore.CanvasClock)
            val prefs = DevicePrefs(dataStore, scope).also { it.bind(first) }
            first.appointments.view = GroupView.Timeline
            first.theme = ThemeChoice.Dark
            Snapshot.sendApplyNotifications()

            // A later launch reads it back.
            val deadline = System.currentTimeMillis() + 5_000
            var read = GroupView.Summary to ThemeChoice.System
            while (read.first != GroupView.Timeline && System.currentTimeMillis() < deadline) {
                Thread.sleep(20)
                read = GoyoStore.empty(GoyoStore.CanvasClock).also {
                    DevicePrefs(dataStore, scope).bind(it)
                }.let { it.appointments.view to it.theme }
            }
            assertEquals(GroupView.Timeline to ThemeChoice.Dark, read)
            prefs.stop()
        } finally {
            scope.cancel()
        }
    }
}
