package com.danjolabs.goyo.feature.tasks

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.areas.Area
import com.danjolabs.goyo.feature.tasks.logic.TaskTab
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.testing.PHONE
import com.danjolabs.goyo.testing.PHONE_DARK
import com.danjolabs.goyo.testing.canvasStore
import com.danjolabs.goyo.testing.setGoyo
import com.danjolabs.goyo.testing.shoot
import com.danjolabs.goyo.ui.components.Toaster
import com.danjolabs.goyo.ui.theme.AreaColor
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Tasks frames from the canvas (`03-mobile-state-tabs-*`, `03-mobile-tree-editor-a`, `03-mobile-drag-*`). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class TasksScreenshots {
    @get:Rule val rule = createComposeRule()

    @Test fun stateTabsA_noDeadlineFirstVisit() {
        rule.setGoyo { TasksScreen() }
        rule.shoot("03-mobile-state-tabs-a")
    }

    @Test fun stateTabsB_sortMenu() {
        val store = canvasStore()
        rule.setGoyo(store) { TasksScreen() }
        rule.onNodeWithContentDescription("Sort").performClick()
        rule.shoot("03-mobile-state-tabs-b")
    }

    @Test fun stateTabsC_due() {
        val store = canvasStore()
        rule.setGoyo(store) { TasksScreen(initialTab = TaskTab.Due) }
        rule.shoot("03-mobile-state-tabs-c")
    }

    @Test
    @Config(qualifiers = PHONE_DARK)
    fun stateTabsC_dueDark() {
        val store = canvasStore()
        rule.setGoyo(store, dark = true) { TasksScreen(initialTab = TaskTab.Due) }
        rule.shoot("03-mobile-state-tabs-c-dark")
    }

    @Test fun stateTabsD_backlog() {
        rule.setGoyo { TasksScreen(initialTab = TaskTab.Backlog) }
        rule.shoot("03-mobile-state-tabs-d")
    }

    @Test fun backlogEmpty() {
        val store = canvasStore().apply { areaFilter = sampleId(3) }
        rule.setGoyo(store) { TasksScreen(initialTab = TaskTab.Backlog) }
        rule.shoot("tasks-backlog-empty")
    }

    @Test fun dueScrolledToDone() {
        rule.setGoyo { TasksScreen(initialTab = TaskTab.Due) }
        rule.onAllNodes(hasScrollToIndexAction()).onLast().performScrollToNode(hasText("Prepare the sprint demo"))
        rule.shoot("tasks-due-done")
    }

    @Test fun newTask() {
        rule.setGoyo { TasksScreen() }
        rule.onNodeWithContentDescription("New task").performClick()
        rule.shoot("tasks-new")
    }

    @Test fun newTaskOnALongList() {
        rule.setGoyo { TasksScreen(initialTab = TaskTab.Due) }
        rule.onNodeWithContentDescription("New task due today").performClick()
        rule.shoot("tasks-new-due")
    }

    @Test fun stateTabsE_archivedFirstVisit() {
        rule.setGoyo { TasksScreen(initialTab = TaskTab.Archived) }
        rule.shoot("03-mobile-state-tabs-e")
    }

    @Test fun stateTabsF_manyAreas() {
        val store = canvasStore().apply {
            areas.items.addAll(
                listOf(
                    Area(sampleId(4), "Health", AreaColor.Green, moment(), "4"),
                    Area(sampleId(5), "Side project", AreaColor.Purple, moment(), "5"),
                    Area(sampleId(6), "Volunteering", AreaColor.Blue, moment(), "6"),
                ),
            )
            val health = tasks.addFromText("Book a health check-up")
            tasks.update(health.id) { it.copy(areaId = sampleId(4)) }
            val app = tasks.addFromText("Ship the recipe app beta")
            tasks.update(app.id) { it.copy(areaId = sampleId(5)) }
            repeat(9) { i ->
                val s = tasks.addSubtask(app.id, "Step ${i + 1}")
                if (i < 3) tasks.toggleSubtask(app.id, s.id)
            }
            tasks.reorder(health.id, sampleId(103))
            tasks.reorder(app.id, sampleId(103))
        }
        val chips = ScrollState(0)
        rule.setGoyo(store) { TasksScreen(chipScroll = chips) }
        rule.runOnIdle { runBlocking { chips.scrollTo((120 * store.density()).toInt()) } }
        rule.shoot("03-mobile-state-tabs-f")
    }

    @Test fun treeEditorA_tree() {
        rule.setGoyo { TasksScreen(initialTaskId = PASSPORT) }
        rule.onNodeWithText("Pay the fee").performClick()
        rule.shoot("03-mobile-tree-editor-a")
    }

    // Drag frames. b–f start from a tree with no sequence; g from Pay the fee → Book a visit; h from all three.

    @Test fun dragB_longPressLifts() {
        rule.setGoyo(passportStore(Chain.None)) { TasksScreen(initialTaskId = PASSPORT) }
        lift(VISIT)
        rule.shoot("03-mobile-drag-b")
    }

    @Test fun dragC_slotOpensAbove() {
        rule.setGoyo(passportStore(Chain.None)) { TasksScreen(initialTaskId = PASSPORT) }
        lift(VISIT, at(PAY, dy = (-12).dp))
        rule.shoot("03-mobile-drag-c")
    }

    @Test fun dragD_thenZone() {
        rule.setGoyo(passportStore(Chain.None)) { TasksScreen(initialTaskId = PASSPORT) }
        lift(VISIT, at(PAY, dy = 14.dp, centreX = true))
        rule.shoot("03-mobile-drag-d")
    }

    @Test fun dragE_beforeZone() {
        rule.setGoyo(passportStore(Chain.None)) { TasksScreen(initialTaskId = PASSPORT) }
        lift(PICK, at(VISIT, dy = (-12).dp, centreX = true))
        rule.shoot("03-mobile-drag-e")
    }

    @Test fun dragF_droppedUndoToast() {
        val store = passportStore(Chain.None)
        val toaster = Toaster()
        rule.setGoyo(store, toaster = toaster) { TasksScreen(initialTaskId = PASSPORT) }
        lift(VISIT, at(PAY, dy = 14.dp, centreX = true), release = true)
        rule.waitForIdle()
        check(toaster.current != null) { "the Undo toast is gone before the capture" }
        rule.shoot("03-mobile-drag-f")
    }

    @Test fun dragG_extendSequence() {
        rule.setGoyo(passportStore(Chain.Two)) { TasksScreen(initialTaskId = PASSPORT) }
        lift(PICK, at(VISIT, dy = 14.dp, centreX = true))
        rule.shoot("03-mobile-drag-g")
    }

    @Test fun dragH_leaveSequence() {
        rule.setGoyo(passportStore(Chain.Three)) { TasksScreen(initialTaskId = PASSPORT) }
        lift(VISIT, at(PAY, dy = (-12).dp))
        rule.shoot("03-mobile-drag-h")
    }

    // --- helpers

    private enum class Chain { None, Two, Three }

    private fun passportStore(chain: Chain): GoyoStore = canvasStore().apply {
        val t = tasks.get(PASSPORT)!!
        val ids = t.subtasks.map { it.id }
        val layout = when (chain) {
            Chain.None -> ids.map { listOf(it) }
            Chain.Two -> listOf(listOf(ids[0]), listOf(ids[1]), listOf(ids[2], ids[3]), listOf(ids[4]))
            Chain.Three -> t.layout
        }
        tasks.setLayout(PASSPORT, layout)
    }

    private fun GoyoStore.density(): Float = rule.density.density

    /** The root position of [title]'s row: its text's vertical centre plus [dy]; x is the left third or the centre. */
    private fun at(title: String, dy: Dp = 0.dp, centreX: Boolean = false): Offset {
        val b = rule.onNodeWithText(title).getUnclippedBoundsInRoot()
        val d = rule.density.density
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        val x = if (centreX) (root.right.value - root.left.value) / 2 else 60f
        return Offset(x * d, ((b.top.value + b.bottom.value) / 2 + dy.value) * d)
    }

    /**
     * Long-presses [title]'s row, then moves to [move] (root px), and lifts the finger when [release] is set.
     * Each step is its own injection with the clock advanced in between, so the long-press timer fires first.
     */
    private fun lift(title: String, move: Offset? = null, release: Boolean = false) {
        val start = at(title)
        val root = rule.onRoot()
        root.performTouchInput { down(start) }
        rule.mainClock.advanceTimeBy(1_000)
        root.performTouchInput { moveTo(start + Offset(0f, 1f)) }
        rule.waitForIdle()
        if (move != null) {
            root.performTouchInput { moveTo(move) }
            rule.waitForIdle()
        }
        if (release) root.performTouchInput { up() }
    }

    private companion object {
        val PASSPORT = sampleId(116)
        const val PAY = "Pay the fee"
        const val VISIT = "Book a visit at the district office"
        const val PICK = "Pick up the passport"
    }
}
