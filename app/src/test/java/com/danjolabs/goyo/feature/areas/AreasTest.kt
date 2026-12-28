package com.danjolabs.goyo.feature.areas

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import com.danjolabs.goyo.app.GoyoApp
import com.danjolabs.goyo.feature.settings.SettingsScreen
import com.danjolabs.goyo.feature.settings.components.ColorPicker
import com.danjolabs.goyo.feature.settings.components.Hsv
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.PHONE_DARK
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import com.danjolabs.goyo.testing.shoot
import com.danjolabs.goyo.ui.theme.AreaColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class AreasTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val store = canvasStore()
    private val tasks get() = store.tasks
    private val areas get() = store.areas
    private fun area(name: String) = areas.items.first { it.name == name }

    @Test fun settingsCountsTheAreasAndNamesTheDefault() {
        rule.setGoyo(store) { SettingsScreen(onBack = {}, onAreas = {}) }
        rule.onNodeWithText("${areas.items.size} areas · Personal is the default").assertExists()
        rule.runOnIdle { areas.items.filterNot(areas::isDefault).forEach { areas.delete(it.id) } }
        rule.onNodeWithText("1 area · Personal is the default").assertExists()
    }

    private fun open() {
        rule.setGoyo(store) { GoyoApp(store, Destination.Inbox) }
        rule.onNodeWithContentDescription("Open menu").performClick()
        rule.onNodeWithText("Settings").performClick()
        rule.onNodeWithText("Manage areas").performClick()
    }

    // The picker is shown by itself: Robolectric can't idle with a text field in a dialog window.
    private var code by mutableStateOf("")
    private fun showPicker(color: AreaColor) {
        code = color.toString()
        rule.setGoyo(store) { ColorPicker(code, { code = it }) }
    }

    @Test fun aBadCodeIsKeptAndSaidToBeBad() {
        showPicker(AreaColor.Gray)
        rule.onNodeWithContentDescription("Color code").performTextReplacement("nope")
        assertEquals("nope", code)
        rule.onNodeWithText("Type a code such as #2563eb or 37, 99, 235.").assertExists()
        rule.onNodeWithContentDescription("Green").performClick()
        rule.onNodeWithText("Type a code such as #2563eb or 37, 99, 235.").assertDoesNotExist()
        assertEquals("#16a34a", code)
        rule.onNodeWithContentDescription("Green").assertIsSelected()
    }

    @Test fun theSquareAndTheBarSetTheCode() {
        showPicker(AreaColor.Green)
        // The top right corner is the hue at its strongest; the bottom is black.
        rule.onNodeWithContentDescription("Shade").performTouchInput {
            down(topRight)
            up()
        }
        val strongest = Hsv.of(AreaColor.parse(code)!!)
        assertEquals(Hsv.of(AreaColor.Green).hue, strongest.hue, 2f)
        assertTrue(strongest.saturation > .97f && strongest.value > .97f)
        rule.onNodeWithContentDescription("Hue").performTouchInput {
            down(centerLeft)
            moveTo(center)
            up()
        }
        assertEquals(180f, Hsv.of(AreaColor.parse(code)!!).hue, 2f)
    }

    @Test fun aGrayKeepsTheHueForTheWayBack() {
        showPicker(AreaColor.Blue)
        rule.onNodeWithContentDescription("Shade").performTouchInput {
            down(center)
            moveTo(bottomLeft)
            moveTo(topRight)
            up()
        }
        assertEquals(Hsv.of(AreaColor.Blue).hue, Hsv.of(AreaColor.parse(code)!!).hue, 2f)
    }

    @Test fun editSavesTheNameAndColourAndKeepsTheNameWhenBlank() {
        val id = area("Work").id
        areas.edit(id, " Job ", AreaColor(0xFFF078))
        assertEquals("Job" to "#fff078", areas.get(id)!!.let { it.name to it.color.toString() })
        areas.edit(id, " ", AreaColor.Gray)
        assertEquals("Job", areas.get(id)!!.name)
    }

    @Test fun screenshots() {
        open()
        rule.shoot("areas")
    }

    @Test fun pickerScreenshot() {
        showPicker(AreaColor.Green)
        rule.shoot("area-picker")
    }

    @Config(qualifiers = PHONE_DARK)
    @Test
    fun pickerScreenshotDark() {
        code = "#1a1a60"
        rule.setGoyo(store, dark = true) { ColorPicker(code, { code = it }) }
        rule.shoot("area-picker-dark")
    }

    @Test fun addDefaultAndDelete() {
        open()
        rule.onNodeWithText("Add area").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("Garden")
        rule.onNodeWithText("Add").performClick()
        rule.onNodeWithText("Cancel").performClick()
        assertEquals("the first colour no area has", AreaColor.Purple, area("Garden").color)

        val work = area("Work").id
        val moved = tasks.items.filter { it.areaId == work }.map { it.id }
        assertTrue(moved.isNotEmpty())
        store.areaFilter = work
        rule.onNodeWithContentDescription("Options for Garden").performClick()
        rule.onNodeWithText("Set as default").performClick()
        rule.onNodeWithContentDescription("Options for Work").performClick()
        rule.onNodeWithText("Delete").performClick()
        rule.onNodeWithText("Delete").performClick()

        assertNull(areas.get(work))
        assertNull(store.areaFilter)
        assertTrue(moved.all { tasks.get(it)!!.areaId == area("Garden").id })
        rule.onNodeWithContentDescription("Options for Garden").performClick()
        rule.onNodeWithText("Delete").assertDoesNotExist()
    }

    @Test fun deletingMovesWhatIsInTheTrashToo() {
        val work = area("Work").id
        val task = tasks.items.first { it.areaId == work }.id
        val category = store.appointments.addCategory("Meetings", work).id
        tasks.delete(task)
        store.appointments.deleteCategory(category)
        areas.delete(work)
        assertEquals(areas.default.id, tasks.trash.first { it.id == task }.areaId)
        assertEquals(areas.default.id, store.appointments.trashedCategories.first { it.id == category }.areaId)
        areas.delete(areas.default.id)
        assertEquals(1, areas.items.count(areas::isDefault))
    }

    @Test fun reorderPutsAnAreaInTheOthersPlace() {
        areas.reorder(area("Personal").id, area("Family").id)
        assertEquals(listOf("Work", "Family", "Personal", "Health"), areas.items.map { it.name })
        areas.reorder(area("Personal").id, area("Work").id)
        assertEquals(listOf("Personal", "Work", "Family", "Health"), areas.items.map { it.name })
    }

    @Test fun backFromAreasReturnsToSettings() {
        rule.setGoyo(store) { GoyoApp(store, Destination.Inbox) }
        rule.onNodeWithContentDescription("Open menu").performClick()
        rule.onNodeWithText("Settings").performClick()
        rule.onNodeWithText("Manage areas").performClick()
        rule.onNodeWithText("Add area").assertExists()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Export JSON").assertExists()
    }
}
