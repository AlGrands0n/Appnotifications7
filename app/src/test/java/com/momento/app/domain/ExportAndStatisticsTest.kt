package com.momento.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportAndStatisticsTest {

    private val utc = ZoneId.of("UTC")
    private val jan1 = LocalDate.of(2026, 1, 1)
    private val epoch = Instant.parse("2026-01-01T00:00:00Z")

    private fun daily(
        id: Long,
        title: String = "Task",
        count: Int? = 3,
        paused: Boolean = false,
    ) = Reminder(
        id = id,
        title = title,
        categoryId = 1L,
        colorArgb = 0xFF00FFFF.toInt(),
        startDate = jan1,
        time = LocalTime.of(9, 0),
        recurrence = Recurrence(RepeatType.DAILY, count = count),
        isPaused = paused,
    )

    @Test
    fun exportsOneEventPerOccurrenceInUtc() {
        val ics = IcsExporter.export(
            reminders = listOf(daily(1L, count = 2)),
            exclusions = emptyMap(),
            from = jan1,
            to = LocalDate.of(2026, 1, 31),
            zone = utc,
            now = epoch,
        )
        assertTrue(ics.startsWith("BEGIN:VCALENDAR"))
        assertEquals(2, ics.lines().count { it == "BEGIN:VEVENT" })
        assertTrue(ics.contains("DTSTART:20260101T090000Z"))
        assertTrue(ics.contains("DTSTART:20260102T090000Z"))
    }

    @Test
    fun escapesSeparatorsAndNewlinesInText() {
        val reminder = daily(1L, title = "Pay, bills; now", count = 1).copy(description = "line1\nline2")
        val ics = IcsExporter.export(
            reminders = listOf(reminder),
            exclusions = emptyMap(),
            from = jan1,
            to = jan1,
            zone = utc,
            now = epoch,
        )
        assertTrue(ics.contains("SUMMARY:Pay\\, bills\\; now"))
        assertTrue(ics.contains("DESCRIPTION:line1\\nline2"))
    }

    @Test
    fun foldsLongLinesWithoutSplittingCharacters() {
        // Each Arabic letter is two UTF-8 octets, so the fold must land between letters.
        val long = "DESCRIPTION:" + "ا".repeat(60)
        val parts = IcsExporter.fold(long)
        assertTrue(parts.size > 1)
        parts.forEach { assertTrue(it.toByteArray(Charsets.UTF_8).size <= 75) }
        val rebuilt = parts.mapIndexed { i, part -> if (i == 0) part else part.substring(1) }.joinToString("")
        assertEquals(long, rebuilt)
    }

    @Test
    fun shortLinesAreNotFolded() {
        assertEquals(listOf("SUMMARY:Short"), IcsExporter.fold("SUMMARY:Short"))
    }

    @Test
    fun statisticsCountCompletedAndMissedBeforeToday() {
        val stats = Statistics.compute(
            reminders = listOf(daily(1L, count = 3)),
            completions = mapOf(1L to setOf(jan1.toEpochDay())),
            exclusions = emptyMap(),
            from = jan1,
            to = LocalDate.of(2026, 1, 3),
            today = LocalDate.of(2026, 1, 3),
            zone = utc,
        )
        // Jan 1 is done, Jan 2 is open before today (missed), Jan 3 is today and still open.
        assertEquals(RangeStats(scheduled = 3, completed = 1, missed = 1, completionPercent = 33), stats)
    }

    @Test
    fun excludedDaysAndPausedRemindersAreNotScheduled() {
        val excludedJan2 = LocalDate.of(2026, 1, 2).toEpochDay()
        val stats = Statistics.compute(
            reminders = listOf(daily(1L, count = 3), daily(2L, count = 3, paused = true)),
            completions = emptyMap(),
            exclusions = mapOf(1L to setOf(excludedJan2)),
            from = jan1,
            to = LocalDate.of(2026, 1, 3),
            today = LocalDate.of(2026, 1, 4),
            zone = utc,
        )
        // Reminder 1 keeps Jan 1 and Jan 3 (Jan 2 is excluded); reminder 2 is paused.
        assertEquals(RangeStats(scheduled = 2, completed = 0, missed = 2, completionPercent = 0), stats)
    }
}
