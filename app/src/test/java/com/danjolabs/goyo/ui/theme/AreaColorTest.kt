package com.danjolabs.goyo.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AreaColorTest {
    @Test fun readsHexAndRgbCodes() {
        listOf("#2563EB", "2563eb", " rgb(37, 99, 235) ", "37,99,235", "37 99 235")
            .forEach { assertEquals(it, AreaColor.Blue, AreaColor.parse(it)) }
        assertEquals("#2266ee", AreaColor.parse("#26e").toString())
        assertEquals("#00000a", AreaColor.parse("0, 0, 10").toString())
    }

    @Test fun turnsDownAnythingElse() {
        listOf("", "#", "#12345", "blue", "256, 0, 0", "rgb(1, 2)", "#2563ebff").forEach {
            assertNull(it, AreaColor.parse(it))
        }
    }

    @Test fun anyColourStaysVisibleOnBothThemes() {
        assertContrast(3f) { color -> area(color) to background }
    }

    @Test fun secondaryTextIsReadableOnTheTintOfAnyColour() {
        assertContrast(4.5f) { color -> tintedForeground to areaTint(color).compositeOver(background) }
    }

    /** Checks the two colours [pair] gives for area colours of every kind in both themes. */
    private fun assertContrast(least: Float, pair: GoyoColors.(AreaColor) -> Pair<Color, Color>) {
        for (r in 0..255 step 51) {
            for (g in 0..255 step 51) {
                for (b in 0..255 step 51) {
                    val color = AreaColor(Color(r, g, b))
                    for (theme in listOf(LightGoyoColors, DarkGoyoColors)) {
                        val (one, other) = theme.pair(color).toList().map { it.luminance() + .05f }
                        val ratio = maxOf(one, other) / minOf(one, other)
                        assertTrue("$color on ${if (theme.isDark) "dark" else "light"} is $ratio:1", ratio >= least)
                    }
                }
            }
        }
    }

    @Test fun theChoicesHaveNames() {
        val names = "Blue, Gray, Brown, Green, Purple, Teal, Orange, Pink, Yellow, Cyan"
        assertEquals(names, AreaColor.Choices.joinToString { it.name })
        assertEquals("#123456", AreaColor(0x123456).name)
    }
}
