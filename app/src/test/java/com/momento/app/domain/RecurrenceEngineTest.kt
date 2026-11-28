package com.momento.app.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class RecurrenceEngineTest {

    private val utc = ZoneId.of("UTC")
    private val nine: LocalTime = LocalTime.of(9, 0)

    private fun series(
        start: LocalDate,
        recurrence: Recurrence,
        excluded: Set<Long> = emptySet(),
    ) = Series(start, nine, recurrence, excluded, utc)

    private fun startOf(day: LocalDate): Instant = day.atStartOfDay(utc).toInstant()

    private fun days(sequence: Sequence<Occurrence>): List<LocalDate> = sequence.map { it.day }.toList()

    @Test
    fun dailyCountStopsAfterCount() {
        val s = series(LocalDate.of(2026, 1, 1), Recurrence(RepeatType.DAILY, count = 3))
        assertEquals(
            listOf(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3)),
            days(RecurrenceEngine.occurrencesFrom(s, startOf(LocalDate.of(2026, 1, 1)))),
        )
    }

    @Test
    fun countIncludesExcludedDays() {
        val excludedJan2 = LocalDate.of(2026, 1, 2).toEpochDay()
        val s = series(LocalDate.of(2026, 1, 1), Recurrence(RepeatType.DAILY, count = 3), setOf(excludedJan2))
        assertEquals(
            listOf(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 3)),
            days(RecurrenceEngine.occurrencesFrom(s, startOf(LocalDate.of(2026, 1, 1)))),
        )
    }

    @Test
    fun selectedWeekdaysRespectUntilDate() {
        // 2026-01-05 is a Monday; until is inclusive, so Jan 14 (a Wednesday) is out of range.
        val rule = Recurrence(
            type = RepeatType.SELECTED_WEEKDAYS,
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
            untilDate = LocalDate.of(2026, 1, 13),
        )
        val s = series(LocalDate.of(2026, 1, 5), rule)
        assertEquals(
            listOf(LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 7), LocalDate.of(2026, 1, 12)),
            days(RecurrenceEngine.occurrencesFrom(s, startOf(LocalDate.of(2026, 1, 5)))),
        )
    }

    @Test
    fun monthlyFromThirtyFirstClampsThenReturnsToThirtyFirst() {
        val s = series(LocalDate.of(2026, 1, 31), Recurrence(RepeatType.MONTHLY, count = 3))
        assertEquals(
            listOf(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31)),
            days(RecurrenceEngine.occurrencesFrom(s, startOf(LocalDate.of(2026, 1, 1)))),
        )
    }

    @Test
    fun occurrencesBeforeFromAreSkipped() {
        val s = series(LocalDate.of(2026, 1, 1), Recurrence(RepeatType.DAILY, count = 5))
        val from = LocalDate.of(2026, 1, 3).atTime(8, 0).atZone(utc).toInstant()
        assertEquals(
            listOf(LocalDate.of(2026, 1, 3), LocalDate.of(2026, 1, 4), LocalDate.of(2026, 1, 5)),
            days(RecurrenceEngine.occurrencesFrom(s, from)),
        )
    }

    @Test
    fun activeOccurrenceSkipsCompletedDay() {
        val s = series(LocalDate.of(2026, 1, 1), Recurrence(RepeatType.DAILY, count = 3))
        val now = LocalDate.of(2026, 1, 1).atTime(10, 0).atZone(utc).toInstant()
        val completed = setOf(LocalDate.of(2026, 1, 1).toEpochDay())
        assertEquals(LocalDate.of(2026, 1, 2), RecurrenceEngine.activeOccurrence(s, completed, now)?.day)
    }

    @Test
    fun oneShotReminderStaysActiveUntilCompleted() {
        val s = series(LocalDate.of(2026, 1, 1), Recurrence())
        val now = LocalDate.of(2026, 3, 1).atStartOfDay(utc).toInstant()
        assertEquals(LocalDate.of(2026, 1, 1), RecurrenceEngine.activeOccurrence(s, emptySet(), now)?.day)
    }

    @Test
    fun nextAlarmIgnoresAlertsAlreadyPassed() {
        val s = series(LocalDate.of(2026, 1, 1), Recurrence(RepeatType.DAILY, count = 2))
        // At 08:55 the 10-minute-before alert (08:50) has passed, but the on-time alert (09:00) has not.
        val now = LocalDate.of(2026, 1, 1).atTime(8, 55).atZone(utc).toInstant()
        val next = RecurrenceEngine.nextAlarmOccurrence(s, emptySet(), now, listOf(0, 10))
        assertEquals(LocalDate.of(2026, 1, 1), next?.day)
    }
}
