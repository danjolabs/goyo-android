package com.danjolabs.goyo.data

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class ClockTickTest {
    @get:Rule val rule = createComposeRule()

    @Test fun aTickAfterMidnightMovesTodayOn() {
        var now = Instant.parse("2026-12-03T14:59:00Z") // 23:59 in Seoul
        val clock = object : Clock() {
            override fun getZone(): ZoneId = ZoneId.of("Asia/Seoul")
            override fun withZone(zone: ZoneId?) = this
            override fun instant() = now
        }
        val store = GoyoStore.empty(clock)
        rule.setContent { Text("Today is ${store.today()}") }
        rule.onNodeWithText("Today is 2026-12-03").assertExists()
        now = now.plus(Duration.ofMinutes(2))
        rule.runOnIdle { store.tick() }
        rule.onNodeWithText("Today is 2026-12-04").assertExists()
    }
}
