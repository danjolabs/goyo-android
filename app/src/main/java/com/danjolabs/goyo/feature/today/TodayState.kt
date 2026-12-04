package com.danjolabs.goyo.feature.today

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import com.danjolabs.goyo.data.LocalGoyoStore
import java.time.LocalDate
import kotlin.math.roundToInt

/** The two carousel pages, in order. */
enum class CarouselPage(val title: String) { Tasks("Tasks"), Inbox("Inbox") }

/**
 * Today's screen state: the picked day, whether the month is pulled open, the carousel's page and visibility, and
 * the hour grid's scroll. Hoisted so screenshot tests can set up the in-between frames (`01-mobile-home-b`,
 * `01-mobile-week-month-a`).
 */
@Stable
class TodayState(
    selected: LocalDate,
    carouselOpen: Boolean,
    monthOpen: Boolean,
    page: Int,
    gridScroll: Int,
) {
    /** The day the whole screen shows. */
    var selected by mutableStateOf(selected)

    /** The Tasks · Inbox carousel on the right; hidden, the day column takes the full width (`01-mobile-home-d`). */
    var carouselOpen by mutableStateOf(carouselOpen)

    /** 0 = the week strip, 1 = the month; in between while the strip is being pulled. */
    val expansion = Animatable(if (monthOpen) 1f else 0f)

    /** True while a finger is on the grab handle (`.grab.on`). */
    var pulling by mutableStateOf(false)

    val pager = PagerState(currentPage = page) { CarouselPage.entries.size }

    val gridScroll = ScrollState(gridScroll)

    val monthOpen: Boolean get() = expansion.targetValue >= 0.5f

    /** Picks [day]: the whole screen switches to it, and an open month closes. */
    suspend fun pick(day: LocalDate) {
        selected = day
        settle(open = false)
    }

    /** Animates the strip to the week ([open] false) or the month. */
    suspend fun settle(open: Boolean) {
        expansion.animateTo(if (open) 1f else 0f, spring(stiffness = 600f))
    }

    companion object {
        fun saver() = listSaver<TodayState, Any>(
            save = {
                listOf(it.selected.toEpochDay(), it.carouselOpen, it.monthOpen, it.pager.currentPage, it.gridScroll.value)
            },
            restore = {
                TodayState(
                    LocalDate.ofEpochDay(it[0] as Long), it[1] as Boolean, it[2] as Boolean, it[3] as Int, it[4] as Int,
                )
            },
        )
    }
}

/** Height of one hour on the grid (canvas `HOUR`). */
internal const val HOUR_DP = 52

/** Space above the first hour line, so its label isn't cut (canvas `y = (h - from) * HOUR + 10`). */
internal const val GRID_TOP_DP = 10

/**
 * Today's state, kept across configuration changes. The grid starts scrolled so the hour five before now is at the
 * top (09 at 14:20, as on the canvas), so the now-line sits in view.
 */
@Composable
fun rememberTodayState(
    selected: LocalDate? = null,
    carouselOpen: Boolean = true,
    monthOpen: Boolean = false,
    page: CarouselPage = CarouselPage.Tasks,
): TodayState {
    val store = LocalGoyoStore.current
    val density = LocalDensity.current
    return rememberSaveable(saver = TodayState.saver()) {
        val firstHour = (store.now().hour - 5).coerceIn(0, 14)
        val scroll = (firstHour * HOUR_DP * density.density).roundToInt()
        TodayState(selected ?: store.today(), carouselOpen, monthOpen, page.ordinal, scroll)
    }
}
