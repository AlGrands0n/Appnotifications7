package com.momento.app.domain

import java.time.Duration

/** What a countdown shows at one moment. Each variant has its own format, and the UI supplies the words. */
sealed interface CountdownLabel {
    /** The moment has arrived or has passed. */
    data object Now : CountdownLabel

    /** Under an hour: minutes and seconds, changing every second. */
    data class Clock(val minutes: Long, val seconds: Long) : CountdownLabel

    /** Under a day: hours and minutes, changing every minute. */
    data class HoursMinutes(val hours: Long, val minutes: Long) : CountdownLabel

    /** A day or more: days and hours, changing every hour. */
    data class DaysHours(val days: Long, val hours: Long) : CountdownLabel
}

/** Turns the time left into a countdown label, and says when that label next changes. */
object RemainingTime {
    private const val SECOND_MS = 1_000L
    private const val MINUTE_MS = 60_000L
    private const val HOUR_MS = 3_600_000L
    private const val DAY_MS = 86_400_000L

    fun labelFor(remaining: Duration): CountdownLabel {
        val ms = remaining.toMillis()
        return when {
            ms <= 0L -> CountdownLabel.Now
            ms < HOUR_MS -> CountdownLabel.Clock(ms / MINUTE_MS, (ms % MINUTE_MS) / SECOND_MS)
            ms < DAY_MS -> CountdownLabel.HoursMinutes(ms / HOUR_MS, (ms % HOUR_MS) / MINUTE_MS)
            else -> CountdownLabel.DaysHours(ms / DAY_MS, (ms % DAY_MS) / HOUR_MS)
        }
    }

    /**
     * Milliseconds until the label changes, so the countdown updates on time without polling
     * every frame. One millisecond is added so the update lands just after the boundary.
     */
    fun refreshMillis(remaining: Duration): Long {
        val ms = remaining.toMillis().coerceAtLeast(1L)
        val unit = when {
            ms < HOUR_MS -> SECOND_MS
            ms < DAY_MS -> MINUTE_MS
            else -> HOUR_MS
        }
        return ms % unit + 1L
    }
}
