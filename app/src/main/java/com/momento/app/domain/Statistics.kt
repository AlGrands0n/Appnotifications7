package com.momento.app.domain

import java.time.LocalDate
import java.time.ZoneId

/** Counts for one date range. [missed] only counts open occurrences on days before today. */
data class RangeStats(
    val scheduled: Int,
    val completed: Int,
    val missed: Int,
    val completionPercent: Int,
)

object Statistics {

    /**
     * Counts occurrences of active, unpaused reminders between [from] and [to], both inclusive.
     *
     * @param completions completed epoch days per reminder id
     * @param exclusions excluded epoch days per reminder id; these are never scheduled
     * @param today the current local day; an open occurrence before it counts as missed
     */
    fun compute(
        reminders: List<Reminder>,
        completions: Map<Long, Set<Long>>,
        exclusions: Map<Long, Set<Long>>,
        from: LocalDate,
        to: LocalDate,
        today: LocalDate,
        zone: ZoneId,
    ): RangeStats {
        var scheduled = 0
        var completed = 0
        var missed = 0
        val start = from.atStartOfDay(zone).toInstant()

        for (reminder in reminders) {
            if (reminder.status != ReminderStatus.ACTIVE || reminder.isPaused) continue
            val done = completions[reminder.id].orEmpty()
            val series = reminder.toSeries(exclusions[reminder.id].orEmpty(), zone)
            RecurrenceEngine.occurrencesFrom(series, start)
                .takeWhile { !it.day.isAfter(to) }
                .forEach { occurrence ->
                    scheduled++
                    if (occurrence.epochDay in done) {
                        completed++
                    } else if (occurrence.day.isBefore(today)) {
                        missed++
                    }
                }
        }

        val percent = if (scheduled == 0) 0 else completed * 100 / scheduled
        return RangeStats(scheduled = scheduled, completed = completed, missed = missed, completionPercent = percent)
    }
}
