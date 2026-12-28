package com.danjolabs.goyo.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.feature.appointments.AppointmentsScreen
import com.danjolabs.goyo.feature.inbox.InboxScreen
import com.danjolabs.goyo.feature.memos.MemoEditScreen
import com.danjolabs.goyo.feature.search.SearchScreen
import com.danjolabs.goyo.feature.settings.SettingsScreen
import com.danjolabs.goyo.feature.tasks.TaskScreen
import com.danjolabs.goyo.feature.tasks.TasksScreen
import com.danjolabs.goyo.feature.today.TodayScreen
import com.danjolabs.goyo.feature.today.logic.rememberTodayState
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.navigation.AppNavigator
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import com.danjolabs.goyo.testing.shoot
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Screens with the phone's text size at 150% and 200%, where a fixed height cuts text off. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class LargeTextScreenshots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shoot(
        name: String,
        fontScale: Float = 2f,
        store: GoyoStore = canvasStore(),
        content: @Composable () -> Unit,
    ) {
        rule.setGoyo(store, fontScale = fontScale, content = content)
        rule.shoot("large-text-$name")
    }

    /** Appointments that last, overlap or take the whole day, and tasks with and without a time. */
    private fun busyDay() = canvasStore().also { s ->
        val day = s.today()
        fun visit(group: Int, from: LocalTime?, to: LocalTime?, note: String = "") =
            s.appointments.addVisit(sampleId(group), day, from, note, to?.let(day::atTime))
        visit(311, null, null)
        visit(312, LocalTime.of(8, 0), LocalTime.of(8, 30))
        visit(313, LocalTime.of(10, 0), LocalTime.of(11, 0), "Bring the card")
        visit(315, LocalTime.of(10, 30), LocalTime.of(12, 0), "Ask about spring")
        val timed = s.tasks.add("Call the landlord", deadline = day)
        s.tasks.setDueTime(timed.id, LocalTime.of(9, 0))
    }

    @Test fun today() = shoot("today", store = busyDay()) { TodayScreen() }

    @Test fun todayAt150() = shoot("today-150", 1.5f, busyDay()) { TodayScreen() }

    @Test fun todayWithTheCarousel() = shoot("today-carousel", store = busyDay()) {
        TodayScreen(rememberTodayState(carouselOpen = true))
    }

    @Test fun todayWithTheMonth() = shoot("today-month") { TodayScreen(rememberTodayState(monthOpen = true)) }

    @Test fun tasks() = shoot("tasks") { TasksScreen() }

    @Test fun tasksAt150() = shoot("tasks-150", 1.5f) { TasksScreen() }

    @Test fun task() = shoot("task") { TaskScreen(sampleId(102), onBack = {}) }

    @Test fun search() = shoot("search") { SearchScreen(Destination.Memos, onClose = {}, initialQuery = "ba") }

    @Test fun inbox() = canvasStore().let { store ->
        shoot("inbox", store = store) { GoyoApp(store, Destination.Inbox) }
    }

    @Test fun appointments() = shoot("appointments") { AppointmentsScreen() }

    @Test fun group() = canvasStore().let { store ->
        val nav = AppNavigator(Destination.Appointments)
        nav.request = OpenRequest.AppointmentGroup(sampleId(311))
        shoot("group", store = store) { GoyoApp(store, navigator = nav) }
    }

    @Test fun inboxItem() = canvasStore().let { store ->
        shoot("inbox-item", store = store) { InboxScreen(initialPageId = store.inbox.items.first().id) }
    }

    @Test fun settings() = shoot("settings") { SettingsScreen(onBack = {}, version = "v0.0.2") }

    @Test fun memoEditor() = canvasStore().let { store ->
        shoot("memo-editor", store = store) {
            MemoEditScreen(store.memos.items.first(), onCancel = {}, onSave = {})
        }
    }
}
