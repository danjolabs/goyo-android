package com.danjolabs.goyo.navigation

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.danjolabs.goyo.lib.Id

/*
 * The navigation contract between the app shell (app/) and the screens (feature/): where you can go, what a
 * screen can ask another to open, and the navigator that holds both. It sits below feature/ so screens and the
 * design system's bars can use it without importing the shell.
 */

/**
 * The five destinations, in the order the bottom nav shows them: Inbox, Tasks, Today (the centre home button),
 * Appointments, Memos.
 */
enum class Destination(val label: String) {
    Inbox("Inbox"),
    Tasks("Tasks"),
    Today("Today"),
    Appointments("Appointments"),
    Memos("Memos"),
}

/** What a long press on + offers to create. */
enum class NewItem(val label: String) {
    InboxItem("Inbox"),
    Task("Task"),
    Memo("Memo"),
}

/** Something another screen asks a destination to open (search results, the drawer). */
sealed interface OpenRequest {
    data class InboxItem(val id: Id) : OpenRequest
    data class Task(val id: Id) : OpenRequest
    data class Memo(val id: Id) : OpenRequest
    data class AppointmentGroup(val id: Id) : OpenRequest

    /** The drawer's "Archived tasks": the Tasks list on its Archived tab. */
    data object ArchivedTasks : OpenRequest

    /** The Inbox list with its add row editing, ready to type a new item. */
    data object NewInboxItem : OpenRequest
}

/**
 * Which destination is showing, and how to switch. Provided by the app shell. Also holds the shell's overlays:
 * the ☰ drawer, the search screen (opened from [searchFrom]), the create screens and Settings.
 */
@Stable
class AppNavigator(initial: Destination, private val onChange: (Destination) -> Unit = {}) {
    var current by androidx.compose.runtime.mutableStateOf(initial)
        private set

    var drawerOpen by androidx.compose.runtime.mutableStateOf(false)

    /** The destination whose top bar opened search; null while search is closed. */
    var searchFrom by androidx.compose.runtime.mutableStateOf<Destination?>(null)

    var settingsOpen by androidx.compose.runtime.mutableStateOf(false)

    /** Areas, from the drawer or from Settings, which it then covers. */
    var areasOpen by androidx.compose.runtime.mutableStateOf(false)

    /** The open source licenses, over Settings. */
    var licensesOpen by androidx.compose.runtime.mutableStateOf(false)

    /** The drawer's Trash, over the destinations like Settings. */
    var trashOpen by androidx.compose.runtime.mutableStateOf(false)

    /** What the create screen makes, over the destinations like Settings; null while it is closed. */
    var creating by androidx.compose.runtime.mutableStateOf<NewItem?>(null)

    /** A pending [OpenRequest]; the destination that handles it sets it back to null. */
    var request by androidx.compose.runtime.mutableStateOf<OpenRequest?>(null)

    fun openSearch() {
        searchFrom = current
    }

    /** Goes to [d] and asks it to open [r]. */
    fun open(d: Destination, r: OpenRequest) {
        request = r
        if (d != current) {
            current = d
            onChange(d)
        }
    }

    /** Follows [link] from outside the app: whatever covers the destinations closes, then [open] or [select]. */
    fun follow(link: DeepLink) {
        drawerOpen = false
        searchFrom = null
        settingsOpen = false
        areasOpen = false
        licensesOpen = false
        trashOpen = false
        creating = null
        val r = link.request
        if (r != null) open(link.destination, r) else select(link.destination)
    }

    /** Bumped each time the current destination is tapped again in the nav (screens may scroll to top). */
    var reselectCount by mutableIntStateOf(0)
        private set

    fun select(d: Destination) {
        if (d == current) reselectCount++ else current = d
        onChange(d)
    }

    companion object {
        /**
         * Keeps where the user is across rotation and process death: the destination, and whether search, Settings,
         * Areas, the licenses, Trash or a create screen covers it. The drawer and a pending request are moments, not places, so they aren't kept.
         */
        fun saver(onChange: (Destination) -> Unit = {}): androidx.compose.runtime.saveable.Saver<AppNavigator, Any> =
            androidx.compose.runtime.saveable.listSaver(
                save = {
                    listOf(
                        it.current.name,
                        it.searchFrom?.name,
                        it.settingsOpen,
                        it.trashOpen,
                        it.areasOpen,
                        it.creating?.name,
                        it.licensesOpen,
                    )
                },
                restore = { v ->
                    AppNavigator(Destination.valueOf(v[0] as String), onChange).apply {
                        searchFrom = (v[1] as String?)?.let(Destination::valueOf)
                        settingsOpen = v[2] as Boolean
                        trashOpen = v[3] as Boolean
                        areasOpen = v[4] as Boolean
                        creating = (v[5] as String?)?.let(NewItem::valueOf)
                        licensesOpen = v[6] as Boolean
                    }
                },
            )
    }
}

val LocalAppNavigator = staticCompositionLocalOf { AppNavigator(Destination.Today) }
