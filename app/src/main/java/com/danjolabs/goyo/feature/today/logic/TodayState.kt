package com.danjolabs.goyo.feature.today.logic

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.feature.today.components.WeekStrip
import com.danjolabs.goyo.ui.theme.Goyo
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

/** The two carousel pages, in order. */
enum class CarouselPage(val title: String) { Tasks("Tasks"), Inbox("Inbox") }

/**
 * Today's screen state: the picked day, whether the month is pulled open, the carousel's page and visibility, and
 * the hour grid's scroll. Hoisted so screenshot tests can set up the in-between frames.
 */
@Stable
class TodayState(
    selected: LocalDate,
    carouselOpen: Boolean,
    monthOpen: Boolean,
    page: Int,
    gridScroll: Int,
    hourDp: Float = GridZoom.DEFAULT,
    /** How much larger than usual the phone shows text; the grid is that much taller, so what is on it still fits. */
    val textScale: Float = 1f,
) {
    /** The day the whole screen shows. */
    var selected by mutableStateOf(selected)

    /**
     * The Tasks · Inbox carousel on the right; hidden, the day column takes the full width.
     * Closed by default; kept across configuration changes by [saver] but not in the store.
     */
    var carouselOpen by mutableStateOf(carouselOpen)

    /**
     * 0 = the week strip, 1 = the month; in between only while the strip is being pulled or settling. Every change
     * goes through [mutex], so a drag and a settle never interleave, and a new one always cancels the old.
     */
    var expansion by mutableFloatStateOf(if (monthOpen) 1f else 0f)
        private set

    /** Where the strip is headed: the last settle's end, or the finger's position while pulling. */
    private var target by mutableFloatStateOf(expansion)

    private val mutex = MutatorMutex()

    /** True while a finger is on the grab handle (`.grab.on`). */
    var pulling by mutableStateOf(false)

    val pager = PagerState(currentPage = page) { CarouselPage.entries.size }

    /** Opens the carousel on its Tasks page (the Due strip's "+N"). */
    suspend fun openTasks() {
        carouselOpen = true
        pager.scrollToPage(CarouselPage.Tasks.ordinal)
    }

    val gridScroll = ScrollState(gridScroll)

    /** Scrolls the grid so [time] is in its middle, or as near to it as the day's ends allow. */
    suspend fun scrollTo(time: LocalTime, density: Float) {
        val y = ((time.hour + time.minute / 60f) * hourDp + GRID_TOP_DP) * density
        gridScroll.animateScrollTo((y - gridScroll.viewportSize / 2f).roundToInt())
    }

    /** [hourDp] at the usual text size. */
    private var zoom by mutableFloatStateOf(GridZoom.clamp(hourDp))

    /** How tall an hour is on the day column's grid, in dp; pinching changes it ([GridZoom]). */
    val hourDp: Float get() = zoom * textScale

    /**
     * Where [gridScroll] has to go once the grid has been laid out at the new [hourDp]: until then its largest
     * scroll is the old one, which would cut a zoom in near the bottom short.
     */
    private var pendingScroll: Float? = null

    /**
     * Sets the hour height to [hourDp] (kept within [GridZoom]) while the time [anchorPx] below the grid's top edge
     * stays where it is on screen.
     */
    fun zoomTo(hourDp: Float, anchorPx: Float, density: Float) {
        val old = this.hourDp
        val new = GridZoom.clamp(hourDp / textScale) * textScale
        if (new == old) return
        val from = pendingScroll ?: gridScroll.value.toFloat()
        pendingScroll = GridZoom.anchoredScroll(from, anchorPx, GRID_TOP_DP * density, old * density, new * density)
        zoom = new / textScale
    }

    /** Moves [gridScroll] to where the last [zoomTo] put it; only call once the grid is laid out at [hourDp]. */
    internal fun applyZoomScroll() {
        val to = pendingScroll ?: return
        pendingScroll = null
        gridScroll.dispatchRawDelta(to - gridScroll.value)
    }

    val monthOpen: Boolean get() = target >= 0.5f

    /** True while a settle is animating the strip. */
    private var moving by mutableStateOf(false)

    /**
     * True when the strip rests between the week and the month with nothing moving it: a settle or a pull that was
     * cut off (the strip left composition, the gesture was cancelled). [WeekStrip] settles it again.
     */
    val stranded: Boolean get() = !pulling && !moving && expansion != 0f && expansion != 1f

    /** Picks [day]: the whole screen switches to it, and an open month closes. */
    suspend fun pick(day: LocalDate) {
        selected = day
        settle(open = false)
    }

    /**
     * Animates the strip to the week ([open] false) or the month, from wherever it is. [velocity] is the release
     * speed in strip fractions per second (week → month = 1), so a flick carries straight into the settle.
     */
    suspend fun settle(open: Boolean, velocity: Float = 0f) {
        val to = if (open) 1f else 0f
        target = to
        mutex.mutate {
            moving = true
            try {
                // Critically damped (no bounce); clamped, since a fast flick may carry the spring past its end.
                animate(expansion, to, velocity, spring(stiffness = Spring.StiffnessMedium)) { v, _ ->
                    expansion = v.coerceIn(0f, 1f)
                }
            } finally {
                moving = false
            }
        }
    }

    /**
     * Runs a pull: [block] moves the strip with [dragBy]. It takes the strip from any settle under way, and while
     * it runs [pulling] is true.
     */
    suspend fun drag(priority: MutatePriority = MutatePriority.UserInput, block: suspend () -> Unit) {
        mutex.mutate(priority) {
            pulling = true
            try {
                block()
            } finally {
                pulling = false
            }
        }
    }

    /** Moves the strip by [fraction] of the way from the week to the month, at once. Only call inside [drag]. */
    fun dragBy(fraction: Float) {
        expansion = (expansion + fraction).coerceIn(0f, 1f)
        target = expansion
    }

    /** Puts the strip at [value] at once, cancelling any settle; for the in-between screenshot frame. */
    suspend fun snapTo(value: Float) {
        mutex.mutate {
            expansion = value.coerceIn(0f, 1f)
            target = expansion
        }
    }

    companion object {
        fun saver(textScale: Float = 1f) = listSaver<TodayState, Any>(
            save = {
                listOf(
                    it.selected.toEpochDay(),
                    it.carouselOpen,
                    it.monthOpen,
                    it.pager.currentPage,
                    it.gridScroll.value,
                    it.zoom,
                )
            },
            restore = {
                TodayState(
                    LocalDate.ofEpochDay(it[0] as Long),
                    it[1] as Boolean,
                    it[2] as Boolean,
                    it[3] as Int,
                    it[4] as Int,
                    it[5] as Float,
                    textScale,
                )
            },
        )
    }
}

/** Height of one hour on the grid before any zoom. */
internal const val HOUR_DP = 52

/** Space above the first hour line, so its label isn't cut (canvas `y = (h - from) * HOUR + 10`). */
internal const val GRID_TOP_DP = 10

/**
 * Today's state, kept across configuration changes. The grid starts scrolled so the hour five before now is at the
 * top, so the now-line sits in view; with larger text the hours are taller, so it is fewer.
 */
@Composable
fun rememberTodayState(
    selected: LocalDate? = null,
    carouselOpen: Boolean = false,
    monthOpen: Boolean = false,
    page: CarouselPage = CarouselPage.Tasks,
): TodayState {
    val store = LocalGoyoStore.current
    val density = LocalDensity.current
    val textScale = Goyo.textScale
    return rememberSaveable(saver = TodayState.saver(textScale)) {
        val firstHour = (store.now().hour - (5 / textScale).roundToInt()).coerceIn(0, 14)
        val scroll = (firstHour * HOUR_DP * textScale * density.density).roundToInt()
        TodayState(selected ?: store.today(), carouselOpen, monthOpen, page.ordinal, scroll, textScale = textScale)
    }
}
