package com.danjolabs.goyo.overview

import com.danjolabs.goyo.data.model.sampleId
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.feature.overview.CarouselPage
import com.danjolabs.goyo.feature.overview.OverviewScreen
import com.danjolabs.goyo.feature.overview.OverviewState
import com.danjolabs.goyo.feature.overview.rememberOverviewState
import com.danjolabs.goyo.screenshot.PHONE
import com.danjolabs.goyo.screenshot.setGoyo
import com.danjolabs.goyo.app.GoyoApp
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.ui.theme.GoyoTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Picking a day, ↶, opening and closing the carousel (floating button, ✕), the month pull-down,
 * completing a task from the carousel, opening a task or an inbox item, appointments on the day column, and tasks
 * in the day column only while the carousel is closed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class OverviewBehaviourTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val store = OverviewScreenshots.overviewStore()

    private fun app() = rule.setGoyo(store) { GoyoApp(store, Destination.Overview) }

    /** The carousel starts closed; the floating button opens it. */
    private fun openCarousel() {
        rule.onNodeWithContentDescription("Open Tasks · Inbox").performClick()
        rule.waitForIdle()
    }

    @Test fun pickingADaySwitchesTheScreenAndBackToTodayReturns() {
        app()
        openCarousel()
        rule.onNodeWithText("December 3rd").assertExists()
        rule.onNodeWithContentDescription("Back to today").assertDoesNotExist()
        rule.onNodeWithContentDescription("Fri 4 Dec").performClick()
        rule.onNodeWithText("December 4th").assertExists()
        rule.onNodeWithContentDescription("Fri 4 Dec").assertIsSelected()
        rule.onNodeWithContentDescription("Tasks, 3").assertExists() // Call the bank, Book the car service, Pick up dry cleaning
        rule.onNodeWithText("Overdue").assertDoesNotExist()
        rule.onNodeWithContentDescription("Back to today").performClick()
        rule.onNodeWithText("December 3rd").assertExists()
        rule.onNodeWithText("Overdue").assertExists()
        rule.onNodeWithContentDescription("Back to today").assertDoesNotExist()
    }

    @Test fun theCarouselStartsClosedWithTheFloatingButton() {
        app()
        rule.onNodeWithText("Overdue").assertDoesNotExist()
        rule.onNodeWithContentDescription("Show Tasks · Inbox").assertDoesNotExist() // no top-bar toggle
        rule.onNodeWithContentDescription("Open Tasks · Inbox").assertExists()
        rule.onNodeWithContentDescription("Close").assertDoesNotExist()
    }

    @Test fun theDayColumnShowsTasksOnlyWhileTheCarouselIsClosed() {
        app()
        // Closed: the timed task on its hour line and the untimed ones in the Due strip.
        rule.onAllNodesWithText("Send invoice to Acme").assertCountEquals(1)
        rule.onAllNodesWithText("Quarterly report draft").assertCountEquals(1)
        openCarousel()
        // Open: only the carousel lists them; the day column has no tasks and no Due strip.
        rule.onAllNodesWithText("Send invoice to Acme").assertCountEquals(1)
        rule.onAllNodesWithText("Quarterly report draft").assertCountEquals(1)
        rule.onAllNodesWithText("Due").assertCountEquals(1) // the carousel's section
    }

    @Test fun theDueStripShowsTheFirstTaskAndPlusTheRestWhichOpensTasks() {
        lateinit var state: OverviewState
        rule.runOnIdle { store.tasks.add("Water the plants", deadline = store.today()) }
        rule.setGoyo(store) {
            state = rememberOverviewState(page = CarouselPage.Inbox) // so opening on Tasks shows
            OverviewScreen(state)
        }
        // Three untimed tasks today: the first, then "+2".
        rule.onNodeWithText("Quarterly report draft").assertExists()
        rule.onNodeWithText("Buy bus card").assertDoesNotExist()
        rule.onNodeWithText("Water the plants").assertDoesNotExist()
        rule.onNodeWithContentDescription("2 more tasks due").assertExists()
        rule.onNodeWithText("+2").performClick()
        rule.waitForIdle()
        rule.runOnIdle { assertEquals(CarouselPage.Tasks.ordinal, state.pager.currentPage) }
        rule.onNodeWithText("Overdue").assertExists()
        rule.onNodeWithText("Water the plants").assertExists() // listed in the carousel
        rule.onNodeWithText("+2").assertDoesNotExist() // the Due strip is hidden while the carousel is open
    }

    @Test fun oneUntimedTaskHasNoPlus() {
        rule.runOnIdle { store.tasks.setDeadline(sampleId(121), null) } // Buy bus card; Quarterly report draft is left alone
        app()
        rule.onNodeWithText("Quarterly report draft").assertExists()
        rule.onNodeWithText("+1").assertDoesNotExist()
    }

    @Test fun theFloatingButtonOpensAndCloseClosesTheCarousel() {
        app()
        openCarousel()
        rule.onNodeWithText("Overdue").assertExists()
        rule.onNodeWithContentDescription("Open Tasks · Inbox").assertDoesNotExist()
        rule.onNodeWithContentDescription("Close").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Overdue").assertDoesNotExist()
        rule.onNodeWithContentDescription("Open Tasks · Inbox").assertExists()
    }

    @Test fun anOpenCarouselSurvivesRecreation() {
        val restore = StateRestorationTester(rule)
        restore.setContent {
            GoyoTheme {
                CompositionLocalProvider(LocalGoyoStore provides store) { OverviewScreen() }
            }
        }
        rule.onNodeWithContentDescription("Open Tasks · Inbox").performClick()
        rule.waitForIdle()
        restore.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("Overdue").assertExists()
        rule.onNodeWithContentDescription("Open Tasks · Inbox").assertDoesNotExist()
    }

    @Test fun pullingDownOpensTheMonthAndPickingADayClosesIt() {
        app()
        rule.onNodeWithContentDescription("Thu 17 Dec").assertDoesNotExist()
        rule.onNodeWithContentDescription("Pull down for the month").performTouchInput { swipeDown(startY = top, endY = top + 600f) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Push up for the week").assertExists()
        rule.onNodeWithContentDescription("Thu 17 Dec").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("December 17th").assertExists()
        rule.onNodeWithContentDescription("Pull down for the month").assertExists()
        rule.onNodeWithContentDescription("Thu 3 Dec, today").assertDoesNotExist()
    }

    @Test fun pushingUpClosesTheMonth() {
        app()
        rule.onNodeWithContentDescription("Pull down for the month").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Push up for the week").performTouchInput { swipeUp(startY = bottom, endY = bottom - 600f) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Pull down for the month").assertExists()
    }

    @Test fun aShortSlowPullFallsBackToTheWeek() {
        app()
        rule.onNodeWithContentDescription("Pull down for the month")
            .performTouchInput { swipeDown(startY = top, endY = top + 80f, durationMillis = 1500) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Pull down for the month").assertExists()
        rule.onNodeWithContentDescription("Thu 10 Dec").assertDoesNotExist() // only the picked week is composed
    }

    @Test fun aStripLeftInBetweenSettlesOnTheWeekOrTheMonth() {
        lateinit var state: OverviewState
        rule.setGoyo(store) {
            state = rememberOverviewState()
            OverviewScreen(state)
        }
        rule.runOnIdle { runBlocking { state.snapTo(0.3f) } } // as if a pull or a settle was cut off
        rule.waitForIdle()
        rule.runOnIdle { assertEquals(0f, state.expansion) }
        rule.runOnIdle { runBlocking { state.snapTo(0.7f) } }
        rule.waitForIdle()
        rule.runOnIdle { assertEquals(1f, state.expansion) }
        rule.onNodeWithContentDescription("Push up for the week").assertExists()
    }

    @Test fun tappingATaskOpensItsTree() {
        app()
        openCarousel()
        rule.onNodeWithText("Return the library books").performClick()
        rule.waitForIdle()
        // Tasks is open on the tree: the list's add row is gone and the task's title shows as the page.
        rule.onNodeWithText("Add task").assertDoesNotExist()
        rule.onNodeWithText("Return the library books").assertExists()
    }

    /** The carousel's check box for [title] (the day column shows no tasks while the carousel is open). */
    private fun check(description: String, title: String) =
        rule.onNode(hasContentDescription(description) and hasAnySibling(hasText(title)), useUnmergedTree = true)

    @Test fun theCircleCompletesAndReopensATaskAndTheTitleOpensIt() {
        app()
        openCarousel()
        rule.onNodeWithContentDescription("Tasks, 4").assertExists()
        check("Complete", "Quarterly report draft").assertIsOff().performClick()
        rule.waitForIdle()
        assertNotNull(store.tasks.get(sampleId(114))!!.completedAt)
        rule.onNodeWithContentDescription("Tasks, 3").assertExists()
        // Done, it stays in Due (struck through) with a ticked circle that reopens it.
        check("Mark as not done", "Quarterly report draft").assertIsOn().performClick()
        rule.waitForIdle()
        assertNull(store.tasks.get(sampleId(114))!!.completedAt)
        rule.onNodeWithContentDescription("Tasks, 4").assertExists()
        // The title still opens the task, without completing it.
        rule.onNodeWithText("Return the library books").performClick()
        rule.waitForIdle()
        assertNull(store.tasks.get(sampleId(111))!!.completedAt)
        rule.onNodeWithText("Add task").assertDoesNotExist()
        rule.onNodeWithText("Return the library books").assertExists()
    }

    @Test fun swipingToInboxAndTappingAnItemOpensItsPage() {
        app()
        openCarousel()
        rule.onNodeWithText("Return the library books").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Inbox, 4").assertIsSelected()
        rule.onNodeWithText("Groceries").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Eggs, tofu, green onion, rice").assertExists()
    }

    @Test fun anAllDayAppointmentShowsOnItsDayAndOpensItsGroup() {
        rule.runOnIdle { store.appointments.addVisit(sampleId(312), store.today(), note = "Drops") }
        app()
        rule.onNodeWithContentDescription("Thu 3 Dec, today").assertExists()
        rule.onNodeWithText("안과 - BBB 안과").performClick()
        rule.waitForIdle()
        // Appointments is open on the group page.
        rule.onNodeWithText("안과 - BBB 안과").assertExists()
        rule.onNodeWithText("Add category").assertDoesNotExist()
    }

    @Test fun anHourLongBlockShowsTheNoteUnderTheTitleAndTime() {
        app()
        rule.onNodeWithContentDescription("Pull down for the month").performTouchInput { swipeDown(startY = top, endY = top + 600f) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Sat 12 Dec").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("머리 - CCC 헤어").assertExists()
        rule.onNodeWithText("11:00–12:00").assertExists()
        rule.onNodeWithText("Cut").assertExists()
    }

    @Test fun aTimedAppointmentShowsOnItsDayAndOpensItsGroup() {
        app()
        rule.onNodeWithText("피부과 - DDD 피부과").assertDoesNotExist()
        rule.onNodeWithContentDescription("Pull down for the month").performTouchInput { swipeDown(startY = top, endY = top + 600f) }
        rule.waitForIdle()
        rule.onNode(hasContentDescription("Fri 11 Dec") and hasStateDescription("Has 1 appointment and 1 task due")).assertExists()
        rule.onNodeWithContentDescription("Fri 11 Dec").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("10:30–11:15").assertExists()
        // 45 minutes is too short for a second line, so the note is left out.
        rule.onNodeWithText("First visit. Ask about the rash on the arm.").assertDoesNotExist()
        rule.onNodeWithText("피부과 - DDD 피부과").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("피부과 - DDD 피부과").assertExists()
    }

    @Test fun pinchingZoomsTheGridAndADoubleTapResetsIt() {
        lateinit var state: OverviewState
        rule.setGoyo(store) {
            state = rememberOverviewState()
            OverviewScreen(state)
        }
        val scroll = rule.runOnIdle { state.gridScroll.value }
        // Fingers apart, in the middle of the grid: an hour grows, and the grid scrolls so the middle stays put.
        rule.onRoot().performTouchInput {
            pinch(center - Offset(0f, 50f), center - Offset(0f, 150f), center + Offset(0f, 50f), center + Offset(0f, 150f))
        }
        rule.waitForIdle()
        rule.runOnIdle {
            assertTrue(state.hourDp > 52f)
            assertTrue(state.gridScroll.value > scroll)
        }
        // Far apart, only up to twice the usual hour.
        rule.onRoot().performTouchInput {
            pinch(center - Offset(0f, 10f), center - Offset(0f, 400f), center + Offset(0f, 10f), center + Offset(0f, 400f))
        }
        rule.waitForIdle()
        rule.runOnIdle { assertEquals(104f, state.hourDp) }
        // A double tap in the gutter, where nothing else takes taps, goes back to the usual hour.
        rule.onRoot().performTouchInput { doubleClick(Offset(20f, centerY)) }
        rule.mainClock.advanceTimeBy(1000)
        rule.waitForIdle()
        rule.runOnIdle { assertEquals(52f, state.hourDp) }
    }
}
