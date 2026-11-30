package com.momento.app.domain

import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Test

class RemainingTimeTest {

    @Test
    fun passedOrZeroTimeShowsNow() {
        assertEquals(CountdownLabel.Now, RemainingTime.labelFor(Duration.ZERO))
        assertEquals(CountdownLabel.Now, RemainingTime.labelFor(Duration.ofSeconds(-5)))
    }

    @Test
    fun underAnHourShowsMinutesAndSeconds() {
        assertEquals(CountdownLabel.Clock(0, 42), RemainingTime.labelFor(Duration.ofSeconds(42)))
        assertEquals(CountdownLabel.Clock(4, 7), RemainingTime.labelFor(Duration.ofSeconds(247)))
        assertEquals(CountdownLabel.Clock(59, 59), RemainingTime.labelFor(Duration.ofSeconds(3599)))
    }

    @Test
    fun underADayShowsHoursAndMinutes() {
        assertEquals(CountdownLabel.HoursMinutes(1, 0), RemainingTime.labelFor(Duration.ofHours(1)))
        assertEquals(CountdownLabel.HoursMinutes(23, 59), RemainingTime.labelFor(Duration.ofMinutes(1439)))
    }

    @Test
    fun aDayOrMoreShowsDaysAndHours() {
        assertEquals(CountdownLabel.DaysHours(1, 3), RemainingTime.labelFor(Duration.ofHours(27)))
        assertEquals(CountdownLabel.DaysHours(5, 0), RemainingTime.labelFor(Duration.ofDays(5)))
    }

    @Test
    fun refreshesOnTheNextSecondUnderAnHour() {
        assertEquals(1L, RemainingTime.refreshMillis(Duration.ofSeconds(247)))
        assertEquals(501L, RemainingTime.refreshMillis(Duration.ofMillis(247_500)))
    }

    @Test
    fun refreshesOnTheNextMinuteUnderADay() {
        // 3h 12m 30s: the minute label changes in 30 seconds.
        assertEquals(30_001L, RemainingTime.refreshMillis(Duration.ofSeconds(11_550)))
    }

    @Test
    fun refreshesOnTheNextHourFromADay() {
        // 2 days 10 minutes: the hour label changes in 10 minutes.
        assertEquals(600_001L, RemainingTime.refreshMillis(Duration.ofMinutes(2 * 1440 + 10)))
    }
}
