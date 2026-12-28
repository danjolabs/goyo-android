package com.danjolabs.goyo.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.feature.appointments.AppointmentsScreen
import com.danjolabs.goyo.feature.areas.AreasScreen
import com.danjolabs.goyo.feature.inbox.InboxCreateScreen
import com.danjolabs.goyo.feature.inbox.InboxScreen
import com.danjolabs.goyo.feature.memos.MemoCreateScreen
import com.danjolabs.goyo.feature.memos.MemosScreen
import com.danjolabs.goyo.feature.search.SearchScreen
import com.danjolabs.goyo.feature.settings.LicensesScreen
import com.danjolabs.goyo.feature.settings.SettingsScreen
import com.danjolabs.goyo.feature.tasks.TaskCreateScreen
import com.danjolabs.goyo.feature.tasks.TasksScreen
import com.danjolabs.goyo.feature.today.TodayScreen
import com.danjolabs.goyo.feature.trash.TrashScreen
import com.danjolabs.goyo.navigation.AppNavigator
import com.danjolabs.goyo.navigation.DeepLink
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.LocalAppNavigator
import com.danjolabs.goyo.navigation.NewItem
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.Toaster

/**
 * Moves [store]'s "now" on ([GoyoStore.tick]) every minute (the system's TIME_TICK), when the date, time or zone
 * changes, and when the app comes back to the foreground.
 */
@Composable
private fun ClockTicks(store: GoyoStore) {
    val context = LocalContext.current
    DisposableEffect(context, store) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = store.tick()
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    LifecycleResumeEffect(store) {
        store.tick()
        onPauseOrDispose {}
    }
}

/**
 * The app shell: provides the store, the navigator and the toaster, and shows the current destination.
 * Landing is Today. Back from any other destination returns to Today.
 * Each destination keeps its own saved state while you switch between them, or while Settings, search or a
 * create screen covers it.
 * The ☰ drawer draws over everything. A [link] from outside the app is followed once, then [onLinkFollowed] clears it.
 */
@Composable
fun GoyoApp(
    store: GoyoStore,
    start: Destination = Destination.Today,
    navigator: AppNavigator = rememberSaveable(saver = AppNavigator.saver()) { AppNavigator(start) },
    link: DeepLink? = null,
    onLinkFollowed: () -> Unit = {},
) {
    val toaster = remember { Toaster() }
    ClockTicks(store)
    LaunchedEffect(link) {
        if (link != null) {
            navigator.follow(link)
            onLinkFollowed()
        }
    }
    val states = rememberSaveableStateHolder()
    CompositionLocalProvider(
        LocalGoyoStore provides store,
        LocalAppNavigator provides navigator,
        LocalToaster provides toaster,
    ) {
        Box(Modifier.fillMaxSize()) {
            val searchFrom = navigator.searchFrom
            val creating = navigator.creating
            // While the menu is open TalkBack mustn't reach what it covers.
            val covered = if (navigator.drawerOpen) Modifier.clearAndSetSemantics {} else Modifier
            Box(Modifier.fillMaxSize().then(covered)) {
                when {
                    navigator.areasOpen -> AreasScreen(onBack = { navigator.areasOpen = false })

                    navigator.licensesOpen -> LicensesScreen(onBack = { navigator.licensesOpen = false })

                    navigator.settingsOpen -> SettingsScreen(
                        onBack = { navigator.settingsOpen = false },
                        onAreas = { navigator.areasOpen = true },
                        onLicenses = { navigator.licensesOpen = true },
                    )

                    navigator.trashOpen -> TrashScreen(onBack = { navigator.trashOpen = false })

                    searchFrom != null -> SearchScreen(searchFrom, onClose = { navigator.searchFrom = null })

                    creating != null -> {
                        val close = { navigator.creating = null }
                        when (creating) {
                            NewItem.InboxItem -> InboxCreateScreen(close)
                            NewItem.Task -> TaskCreateScreen(close)
                            NewItem.Memo -> MemoCreateScreen(close)
                        }
                    }

                    else -> {
                        BackHandler(enabled = navigator.current != Destination.Today) {
                            navigator.select(Destination.Today)
                        }
                        val d = navigator.current
                        states.SaveableStateProvider(d.name) {
                            when (d) {
                                Destination.Inbox -> InboxScreen()
                                Destination.Tasks -> TasksScreen()
                                Destination.Memos -> MemosScreen()
                                Destination.Today -> TodayScreen()
                                Destination.Appointments -> AppointmentsScreen()
                            }
                        }
                    }
                }
            }
            NavDrawer()
        }
    }
}
