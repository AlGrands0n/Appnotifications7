package com.momento.app.domain

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Everything the engine needs to expand a reminder into occurrences.
 * [excludedDays] holds epoch days that must be skipped.
 */
data class Series(
    val startDate: LocalDate,
    val time: LocalTime,
    val recurrence: Recurrence,
    val excludedDays: Set<Long> = emptySet(),
    val zone: ZoneId = ZoneId.systemDefault(),
)

data class Occurrence(val day: LocalDate, val at: ZonedDateTime) {
    val epochDay: Long get() = day.toEpochDay()
    val instant: Instant get() = at.toInstant()
}

fun Reminder.toSeries(excludedDays: Set<Long> = emptySet(), zone: ZoneId = ZoneId.systemDefault()): Series =
    Series(startDate, time, recurrence, excludedDays, zone)

/**
 * Pure recurrence calculations (no Android dependencies, so they are unit-testable).
 *
 * Month and year steps are always computed from the series start date, so a
 * series that starts on the 31st yields Feb 28/29, then Mar 31 again instead of
 * drifting. Times are re-attached as wall-clock values in [Series.zone], so DST
 * shifts do not move a reminder away from its time of day.
 */
object RecurrenceEngine {

    private val WEEKEND = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    private const val MAX_DAYS_SCANNED = 400_000

    /** Lazily yields ascending occurrences whose instant is not before [from]. */
    fun occurrencesFrom(series: Series, from: Instant): Sequence<Occurrence> = sequence {
        val rule = series.recurrence
        var generated = 0
        var scanned = 0
        for (day in generateDays(series.startDate, rule)) {
            scanned++
            if (scanned > MAX_DAYS_SCANNED) break
            val until = rule.untilDate
            if (until != null && day.isAfter(until)) break
            // COUNT includes excluded dates, as in RFC 5545.
            generated++
            val count = rule.count
            if (count != null && generated > count) break
            if (day.toEpochDay() in series.excludedDays) continue
            val at = ZonedDateTime.of(day, series.time, series.zone)
            if (at.toInstant().isBefore(from)) continue
            yield(Occurrence(day, at))
        }
    }

    /**
     * The occurrence the user should act on now: the first one that is not
     * completed and that is not further back than one day. One-shot reminders
     * stay active until completed, so they remain visible as overdue.
     */
    fun activeOccurrence(series: Series, completedDays: Set<Long>, now: Instant): Occurrence? {
        val from = if (series.recurrence.type == RepeatType.NONE) {
            Instant.MIN
        } else {
            now.minus(Duration.ofDays(1))
        }
        return occurrencesFrom(series, from).firstOrNull { it.epochDay !in completedDays }
    }

    /**
     * The first not-completed occurrence that still has at least one alert
     * (offset in [offsetsMinutes]) in the future.
     */
    fun nextAlarmOccurrence(
        series: Series,
        completedDays: Set<Long>,
        now: Instant,
        offsetsMinutes: List<Int>,
    ): Occurrence? {
        if (offsetsMinutes.isEmpty()) return null
        val maxOffset = offsetsMinutes.max()
        val from = now.minus(Duration.ofMinutes(maxOffset.toLong()))
        return occurrencesFrom(series, from)
            .filter { it.epochDay !in completedDays }
            .firstOrNull { occ ->
                offsetsMinutes.any { offset ->
                    occ.instant.minus(Duration.ofMinutes(offset.toLong())).isAfter(now)
                }
            }
    }

    private fun generateDays(start: LocalDate, rule: Recurrence): Sequence<LocalDate> {
        val n = rule.interval.coerceAtLeast(1)
        return when (rule.type) {
            RepeatType.NONE -> sequenceOf(start)
            RepeatType.DAILY -> everyDays(start, 1)
            RepeatType.EVERY_N_DAYS -> everyDays(start, n)
            RepeatType.WEEKLY -> everyDays(start, 7)
            RepeatType.BIWEEKLY -> everyDays(start, 14)
            RepeatType.EVERY_N_WEEKS -> everyDays(start, 7 * n)
            RepeatType.WEEKDAYS -> everyDays(start, 1).filter { it.dayOfWeek !in WEEKEND }
            RepeatType.WEEKENDS -> everyDays(start, 1).filter { it.dayOfWeek in WEEKEND }
            RepeatType.SELECTED_WEEKDAYS -> {
                val wanted = rule.weekdays.ifEmpty { setOf(start.dayOfWeek) }
                everyDays(start, 1).filter { it.dayOfWeek in wanted }
            }
            RepeatType.MONTHLY -> everyMonths(start, 1)
            RepeatType.EVERY_N_MONTHS -> everyMonths(start, n)
            RepeatType.YEARLY -> generateSequence(0L) { it + 1 }.map { start.plusYears(it) }
        }
    }

    private fun everyDays(start: LocalDate, step: Int): Sequence<LocalDate> =
        generateSequence(start) { it.plusDays(step.toLong()) }

    private fun everyMonths(start: LocalDate, step: Int): Sequence<LocalDate> =
        generateSequence(0L) { it + 1 }.map { start.plusMonths(it * step) }
}
