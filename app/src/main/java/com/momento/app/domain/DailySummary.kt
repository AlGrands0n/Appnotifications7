package com.momento.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Counts for one day, shown on the dashboard and in the optional daily summary
 * notification. [missed] counts reminders whose due time has passed without a
 * completion or skip, across all days, because that is what the user must act on.
 */
data class DailySummary(
    val day: LocalDate,
    val total: Int,
    val done: Int,
    val pending: Int,
    val missed: Int,
    val tomorrow: Int,
)

object DailySummaries {

    /**
     * The next moment at [minutesAfterMidnight] that is strictly after [now], in
     * now's own zone. A time equal to [now] counts as already passed.
     */
    fun nextTrigger(now: ZonedDateTime, minutesAfterMidnight: Int): ZonedDateTime {
        val minutes = minutesAfterMidnight.coerceIn(0, 24 * 60 - 1)
        val time = LocalTime.of(minutes / 60, minutes % 60)
        val todayAt = now.toLocalDate().atTime(time).atZone(now.zone)
        return if (todayAt.isAfter(now)) todayAt else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
    }

    fun forDay(
        items: List<ReminderItem>,
        day: LocalDate,
        now: Instant,
        zone: ZoneId = ZoneId.systemDefault(),
    ): DailySummary {
        val today = Planner.entriesBetween(items, day, day, zone)[day].orEmpty()
        val done = today.count { it.done }
        val tomorrow = Planner.entriesBetween(items, day.plusDays(1), day.plusDays(1), zone)[day.plusDays(1)].orEmpty()
        return DailySummary(
            day = day,
            total = today.size,
            done = done,
            pending = today.size - done,
            missed = items.count { it.state == ItemState.OVERDUE },
            tomorrow = tomorrow.size,
        )
    }
}
