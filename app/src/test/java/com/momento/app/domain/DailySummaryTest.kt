package com.momento.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class DailySummaryTest {

    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 11, 29)
    private val now: Instant = Instant.parse("2026-11-29T12:00:00Z")

    private fun reminder(id: Long, day: LocalDate, time: String) = Reminder(
        id = id,
        title = "R$id",
        categoryId = 1L,
        colorArgb = 0xFF2EC4B6.toInt(),
        startDate = day,
        time = LocalTime.parse(time),
    )

    @Test
    fun countsTodayDoneMissedAndTomorrow() {
        val reminders = listOf(
            reminder(1, today, "09:00"),          // today, completed
            reminder(2, today, "18:00"),          // today, still pending
            reminder(3, today.minusDays(1), "08:00"), // yesterday, never done: missed
            reminder(4, today.plusDays(1), "10:00"),  // tomorrow
        )
        val completions = mapOf(1L to setOf(today.toEpochDay()))
        val items = Planner.items(reminders, completions, emptyMap(), now, zone)

        val summary = DailySummaries.forDay(items, today, now, zone)

        assertEquals(2, summary.total)
        assertEquals(1, summary.done)
        assertEquals(1, summary.pending)
        assertEquals(1, summary.missed)
        assertEquals(1, summary.tomorrow)
    }

    @Test
    fun nextTriggerIsTodayWhenStillAheadOtherwiseTomorrow() {
        val evening = ZonedDateTime.of(2026, 11, 29, 20, 0, 0, 0, zone)
        assertEquals(
            ZonedDateTime.of(2026, 11, 30, 8, 0, 0, 0, zone),
            DailySummaries.nextTrigger(evening, 8 * 60),
        )

        val early = ZonedDateTime.of(2026, 11, 29, 7, 0, 0, 0, zone)
        assertEquals(
            ZonedDateTime.of(2026, 11, 29, 8, 0, 0, 0, zone),
            DailySummaries.nextTrigger(early, 8 * 60),
        )

        // Exactly on the trigger time counts as passed, so the alarm cannot re-fire at once.
        val exact = ZonedDateTime.of(2026, 11, 29, 8, 0, 0, 0, zone)
        assertEquals(
            ZonedDateTime.of(2026, 11, 30, 8, 0, 0, 0, zone),
            DailySummaries.nextTrigger(exact, 8 * 60),
        )
    }

    @Test
    fun emptyDayIsAllZeros() {
        val items = Planner.items(emptyList(), emptyMap(), emptyMap(), now, zone)
        val summary = DailySummaries.forDay(items, today, now, zone)
        assertEquals(0, summary.total + summary.done + summary.pending + summary.missed + summary.tomorrow)
    }
}
