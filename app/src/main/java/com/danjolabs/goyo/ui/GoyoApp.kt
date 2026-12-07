package com.danjolabs.goyo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.danjolabs.goyo.feature.search.SearchScreen
import com.danjolabs.goyo.feature.settings.SettingsScreen
import com.danjolabs.goyo.feature.shell.NavDrawer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.feature.appointments.AppointmentsScreen
import com.danjolabs.goyo.feature.inbox.InboxScreen
import com.danjolabs.goyo.feature.memos.MemosScreen
import com.danjolabs.goyo.feature.tasks.TasksScreen
import com.danjolabs.goyo.feature.overview.OverviewScreen
import com.danjolabs.goyo.ui.components.AppNavigator
import com.danjolabs.goyo.ui.components.Destination
import com.danjolabs.goyo.ui.components.LocalAppNavigator
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.Toaster

/**
 * The app shell: provides the store, the navigator and the toaster, and shows the current destination.
 * Landing is Today (design README Q13). Back from any other destination returns to Today.
 * Each destination keeps its own saved state while you switch between them, or while Settings or search covers it.
 * The ☰ drawer draws over everything.
 */
@Composable
fun GoyoApp(store: GoyoStore, start: Destination = Destination.Overview, navigator: AppNavigator = remember { AppNavigator(start) }) {
    val toaster = remember { Toaster() }
    val states = rememberSaveableStateHolder()
    CompositionLocalProvider(
        LocalGoyoStore provides store,
        LocalAppNavigator provides navigator,
        LocalToaster provides toaster,
    ) {
        Box(Modifier.fillMaxSize()) {
            val searchFrom = navigator.searchFrom
            when {
                navigator.settingsOpen -> SettingsScreen(onBack = { navigator.settingsOpen = false })
                searchFrom != null -> SearchScreen(searchFrom, onClose = { navigator.searchFrom = null })
                else -> {
                    BackHandler(enabled = navigator.current != Destination.Overview) { navigator.select(Destination.Overview) }
                    val d = navigator.current
                    states.SaveableStateProvider(d.name) {
                        when (d) {
                            Destination.Inbox -> InboxScreen()
                            Destination.Tasks -> TasksScreen()
                            Destination.Memos -> MemosScreen()
                            Destination.Overview -> OverviewScreen()
                            Destination.Appointments -> AppointmentsScreen()
                        }
                    }
                }
            }
            NavDrawer()
        }
    }
}
