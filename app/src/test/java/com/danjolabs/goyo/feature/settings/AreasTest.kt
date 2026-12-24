package com.danjolabs.goyo.feature.settings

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
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.screenshot.PHONE
import com.danjolabs.goyo.screenshot.PHONE_DARK
import com.danjolabs.goyo.screenshot.canvasStore
import com.danjolabs.goyo.screenshot.setGoyo
import com.danjolabs.goyo.screenshot.shoot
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
    private fun area(name: String) = tasks.areas.first { it.name == name }

    private fun open() {
        rule.setGoyo(store) { GoyoApp(store, Destination.Inbox) }
        rule.onNodeWithContentDescription("Open menu").performClick()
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
        rule.onNodeWithContentDescription("Colour code").performTextReplacement("nope")
        assertEquals("nope", code)
        rule.onNodeWithText("Type a code such as #2563eb or 37, 99, 235.").assertExists()
        rule.onNodeWithContentDescription("#16a34a").performClick()
        rule.onNodeWithText("Type a code such as #2563eb or 37, 99, 235.").assertDoesNotExist()
        assertEquals("#16a34a", code)
        rule.onNodeWithContentDescription("#16a34a").assertIsSelected()
    }

    @Test fun theSquareAndTheBarSetTheCode() {
        showPicker(AreaColor.Green)
        // The top right corner is the hue at its strongest; the bottom is black.
        rule.onNodeWithContentDescription("Shade").performTouchInput { down(topRight); up() }
        val strongest = Hsv.of(AreaColor.parse(code)!!)
        assertEquals(Hsv.of(AreaColor.Green).hue, strongest.hue, 2f)
        assertTrue(strongest.saturation > .97f && strongest.value > .97f)
        rule.onNodeWithContentDescription("Hue").performTouchInput { down(centerLeft); moveTo(center); up() }
        assertEquals(180f, Hsv.of(AreaColor.parse(code)!!).hue, 2f)
    }

    @Test fun aGrayKeepsTheHueForTheWayBack() {
        showPicker(AreaColor.Blue)
        rule.onNodeWithContentDescription("Shade").performTouchInput {
            down(center); moveTo(bottomLeft); moveTo(topRight); up()
        }
        assertEquals(Hsv.of(AreaColor.Blue).hue, Hsv.of(AreaColor.parse(code)!!).hue, 2f)
    }

    @Test fun editSavesTheNameAndColourAndKeepsTheNameWhenBlank() {
        val id = area("Work").id
        tasks.editArea(id, " Job ", AreaColor(0xFFF078))
        assertEquals("Job" to "#fff078", tasks.area(id)!!.let { it.name to it.color.toString() })
        tasks.editArea(id, " ", AreaColor.Gray)
        assertEquals("Job", tasks.area(id)!!.name)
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
    @Test fun pickerScreenshotDark() {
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

        assertNull(tasks.area(work))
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
        tasks.deleteArea(work)
        assertEquals(tasks.defaultArea.id, tasks.trash.first { it.id == task }.areaId)
        assertEquals(tasks.defaultArea.id, store.appointments.trashedCategories.first { it.id == category }.areaId)
        tasks.deleteArea(tasks.defaultArea.id)
        assertEquals(1, tasks.areas.count(tasks::isDefault))
    }

    @Test fun reorderPutsAnAreaInTheOthersPlace() {
        tasks.reorderArea(area("Personal").id, area("Family").id)
        assertEquals(listOf("Work", "Family", "Personal", "Health"), tasks.areas.map { it.name })
        tasks.reorderArea(area("Personal").id, area("Work").id)
        assertEquals(listOf("Personal", "Work", "Family", "Health"), tasks.areas.map { it.name })
    }

    @Test fun backFromAreasReturnsToSettings() {
        rule.setGoyo(store) { GoyoApp(store, Destination.Inbox) }
        rule.onNodeWithContentDescription("Open menu").performClick()
        rule.onNodeWithText("Settings").performClick()
        rule.onNodeWithText("Areas").performClick()
        rule.onNodeWithText("Add area").assertExists()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Export JSON").assertExists()
    }
}
