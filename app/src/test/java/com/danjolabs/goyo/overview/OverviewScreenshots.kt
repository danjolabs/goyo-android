package com.danjolabs.goyo.overview

import androidx.compose.ui.test.junit4.createComposeRule
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.feature.overview.CarouselPage
import com.danjolabs.goyo.feature.overview.HOUR_DP
import com.danjolabs.goyo.feature.overview.OverviewScreen
import com.danjolabs.goyo.feature.overview.OverviewState
import com.danjolabs.goyo.feature.overview.rememberOverviewState
import com.danjolabs.goyo.screenshot.PHONE
import com.danjolabs.goyo.screenshot.PHONE_DARK
import com.danjolabs.goyo.screenshot.setGoyo
import com.danjolabs.goyo.screenshot.shoot
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Today frames from the canvas (row 01: `01-mobile-home-a…d`, `01-mobile-week-month-a…c`). The canvas draws its
 * now-line at 14:20, so these run on Thu 3 Dec 2026 at 14:20.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class OverviewScreenshots {
    @get:Rule val rule = createComposeRule()

    private lateinit var state: OverviewState

    private fun today(
        store: GoyoStore = overviewStore(),
        dark: Boolean = false,
        selected: LocalDate? = null,
        carouselOpen: Boolean = true,
        monthOpen: Boolean = false,
        page: CarouselPage = CarouselPage.Tasks,
    ) = rule.setGoyo(store, dark = dark) {
        state = rememberOverviewState(selected, carouselOpen, monthOpen, page)
        OverviewScreen(state)
    }

    /** Scrolls the hour grid so [hour] is at the top, as the canvas does when the month takes the room. */
    private fun gridFrom(hour: Int) = rule.runOnIdle {
        runBlocking { state.gridScroll.scrollTo((hour * HOUR_DP * rule.density.density).toInt()) }
    }

    @Test fun homeA_tasks() {
        today()
        rule.shoot("01-mobile-home-a")
    }

    @Test fun homeB_carouselSwipedHalfway() {
        today()
        rule.runOnIdle { runBlocking { state.pager.scrollToPage(0, 0.44f) } }
        rule.shoot("01-mobile-home-b")
    }

    @Test fun homeC_inbox() {
        today(page = CarouselPage.Inbox)
        rule.shoot("01-mobile-home-c")
    }

    @Test fun homeD_carouselHidden() {
        today(carouselOpen = false)
        rule.shoot("01-mobile-home-d")
    }

    @Test fun weekMonthA_pulling() {
        today()
        rule.runOnIdle {
            state.pulling = true
            runBlocking { state.snapTo(0.4f) } // three of the six rows showing
        }
        gridFrom(12)
        rule.shoot("01-mobile-week-month-a")
    }

    @Test fun weekMonthB_monthOpen() {
        today(monthOpen = true)
        gridFrom(13)
        rule.shoot("01-mobile-week-month-b")
    }

    @Test fun weekMonthC_anotherDay() {
        today(selected = LocalDate.of(2026, 12, 4))
        rule.shoot("01-mobile-week-month-c")
    }

    @Test @Config(qualifiers = PHONE_DARK) fun homeA_dark() {
        today(dark = true)
        rule.shoot("01-mobile-home-a-dark")
    }

    @Test @Config(qualifiers = PHONE_DARK) fun weekMonthC_dark() {
        today(dark = true, selected = LocalDate.of(2026, 12, 4))
        rule.shoot("01-mobile-week-month-c-dark")
    }

    companion object {
        private val seoul = ZoneId.of("Asia/Seoul")

        /** The canvas samples on Thu 3 Dec 2026 at 14:20 (the canvas's now-line). */
        fun overviewStore(): GoyoStore =
            GoyoStore.withSamples(Clock.fixed(LocalDateTime.of(2026, 12, 3, 14, 20).atZone(seoul).toInstant(), seoul))
    }
}
