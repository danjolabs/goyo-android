package com.danjolabs.goyo.feature.appointments

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.danjolabs.goyo.data.appointments.GroupView
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.PHONE_DARK
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import com.danjolabs.goyo.testing.shoot
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * One capture per canvas frame of the Appointments row (`05-mobile-*`). The four group-page cases are 치과
 * (last and next), 안과 (last only), 피부과 (next only) and 네일 (neither), as on the canvas. 네일 is no longer in the
 * samples, so it is added here with no visits.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class AppointmentScreenshots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val store = canvasStore()
    private val nail = store.appointments.addGroup(sampleId(303), "네일 - EEE 네일").id
    private val cases = listOf("a" to sampleId(311), "b" to sampleId(312), "c" to sampleId(313), "d" to nail)

    private fun page(id: Id, view: GroupView, dark: Boolean = false, menu: Boolean = false) {
        store.appointments.view = view
        rule.setGoyo(store, dark = dark) {
            GroupScreen(store.appointments.group(id)!!, onBack = {}, onDeleted = {}, initialMenu = menu)
        }
    }

    @Test fun listA() {
        rule.setGoyo(store) { AppointmentsScreen() }
        rule.shoot("05-mobile-list-a")
    }

    @Test
    @Config(qualifiers = PHONE_DARK)
    fun listADark() {
        rule.setGoyo(store, dark = true) { AppointmentsScreen() }
        rule.shoot("05-mobile-list-a-dark")
    }

    @Test fun listB() {
        store.areaFilter = store.areas.items.single { it.name == "Health" }.id
        rule.setGoyo(store) { AppointmentsScreen() }
        rule.shoot("05-mobile-list-b")
    }

    @Test fun summaryA() = summary("a")

    @Test fun summaryB() = summary("b")

    @Test fun summaryC() = summary("c")

    @Test fun summaryD() = summary("d")

    @Test fun timelineA() = timeline("a")

    @Test fun timelineB() = timeline("b")

    @Test fun timelineC() = timeline("c")

    @Test fun timelineD() = timeline("d")

    @Test
    @Config(qualifiers = PHONE_DARK)
    fun summaryADark() {
        page(sampleId(311), GroupView.Summary, dark = true)
        rule.shoot("05-mobile-summary-a-dark")
    }

    @Test
    @Config(qualifiers = PHONE_DARK)
    fun timelineADark() {
        page(sampleId(311), GroupView.Timeline, dark = true)
        rule.shoot("05-mobile-timeline-a-dark")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun menuA() {
        page(sampleId(311), GroupView.Summary, menu = true)
        rule.waitForIdle()
        captureScreenRoboImage("build/screenshots/05-mobile-menu-a.png")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun menuB() {
        page(sampleId(311), GroupView.Timeline, menu = true)
        rule.waitForIdle()
        captureScreenRoboImage("build/screenshots/05-mobile-menu-b.png")
    }

    private fun summary(frame: String) {
        page(cases.toMap().getValue(frame), GroupView.Summary)
        rule.shoot("05-mobile-summary-$frame")
    }

    private fun timeline(frame: String) {
        page(cases.toMap().getValue(frame), GroupView.Timeline)
        rule.shoot("05-mobile-timeline-$frame")
    }
}
