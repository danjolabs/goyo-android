package com.danjolabs.goyo.app

import android.os.Looper
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.core.view.children
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.feature.appointments.components.NewAppointmentDialog
import com.danjolabs.goyo.feature.appointments.components.NewAppointmentFields
import com.danjolabs.goyo.feature.appointments.components.WhenState
import com.danjolabs.goyo.feature.appointments.components.rememberWhenState
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.setGoyo
import com.danjolabs.goyo.testing.shoot
import com.danjolabs.goyo.ui.theme.GoyoTheme
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** The first appointment, made in one step. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class QuickCreateTest {
    @get:Rule val rule = createComposeRule()
    private val store = GoyoStore.empty(GoyoStore.CanvasClock)

    @Test fun theEmptyPageOffersIt() {
        rule.setGoyo(store) { GoyoApp(store, Destination.Appointments) }
        rule.onNodeWithText("Add appointment").assertExists()
        rule.shoot("first-appointment")
        rule.runOnIdle { store.appointments.addWithGroup("Dentist", store.today(), null, null) }
        rule.onNodeWithText("Add appointment").assertDoesNotExist()
        rule.onNodeWithText("Dentist").assertExists()
    }

    // The dialog's fields are shown by themselves: Robolectric can't idle with a text field in a dialog window.
    @Test fun itsFields() {
        var title by mutableStateOf("")
        lateinit var on: WhenState
        rule.setGoyo(store) {
            on = rememberWhenState(null, store.today(), null, null)
            Box(Modifier.padding(24.dp)) {
                NewAppointmentFields(title, { title = it }, on)
            }
        }
        rule.onNode(hasText("Title")).performTextInput("Dentist")
        assertEquals("Dentist", title)
        rule.onNodeWithText("No time").performClick()
        assertEquals("time", on.picking)
        rule.runOnIdle { on.time = LocalTime.of(15, 0) }
        rule.onNodeWithText("No end").assertExists()
        rule.shoot("first-appointment-fields")
    }

    @Test fun itGetsAGroupInNoCategory() {
        val day = store.today()
        val end = LocalDateTime.of(day, LocalTime.of(16, 0))
        val group = store.appointments.addWithGroup("Dentist", day, LocalTime.of(15, 0), end)
        assertNull(group.categoryId)
        assertEquals(listOf(group), store.appointments.groupsIn(null))
        val visit = store.appointments.items.single()
        assertEquals(listOf(group.id, day, end), listOf(visit.groupId, visit.date, visit.endAt))
    }

    // Without the rule, which waits for the dialog to be idle.
    @Test fun itsTitleHasTheFocus() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            CompositionLocalProvider(LocalGoyoStore provides store) {
                GoyoTheme { NewAppointmentDialog(onAdd = { _, _, _, _ -> }, onDismiss = {}) }
            }
        }
        val looper = shadowOf(Looper.getMainLooper())
        fun someFrames() = repeat(20) { looper.idleFor(Duration.ofMillis(16)) }
        someFrames()
        val views = generateSequence(listOf(ShadowDialog.getLatestDialog().window!!.decorView)) { level ->
            level.filterIsInstance<ViewGroup>().flatMap { it.children }.ifEmpty { null }
        }.flatten()
        val content = views.first { it is ViewRootForTest }
        content.onWindowFocusChanged(true)
        someFrames()
        val title = (content as ViewRootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
            .single { SemanticsActions.SetText in it.config }
        assertTrue(title.config[SemanticsProperties.Focused])
    }
}
