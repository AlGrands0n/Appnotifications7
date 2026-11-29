package com.momento.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Exports reminder occurrences as an iCalendar (RFC 5545) document.
 * Timed reminders are written as UTC instants; all-day reminders use DATE values.
 * Each occurrence becomes its own VEVENT, and each alert offset becomes a VALARM.
 */
object IcsExporter {

    private const val CRLF = "\r\n"
    private const val MAX_LINE_OCTETS = 75

    private val UTC_STAMP: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)
    private val DATE_STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")

    /**
     * @param exclusions excluded epoch days per reminder id
     * @param from first day included (inclusive)
     * @param to last day included (inclusive)
     * @param now used for DTSTAMP, so the output is deterministic for a given clock
     */
    fun export(
        reminders: List<Reminder>,
        exclusions: Map<Long, Set<Long>>,
        from: LocalDate,
        to: LocalDate,
        zone: ZoneId,
        now: Instant,
    ): String {
        val stamp = UTC_STAMP.format(now)
        val start = from.atStartOfDay(zone).toInstant()
        val lines = mutableListOf("BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//MOMENTO//Reminders//EN", "CALSCALE:GREGORIAN")

        for (reminder in reminders) {
            if (reminder.status != ReminderStatus.ACTIVE || reminder.isPaused) continue
            val series = reminder.toSeries(exclusions[reminder.id].orEmpty(), zone)
            RecurrenceEngine.occurrencesFrom(series, start)
                .takeWhile { !it.day.isAfter(to) }
                .forEach { occurrence -> lines += event(reminder, occurrence, stamp) }
        }

        lines += "END:VCALENDAR"
        return lines.flatMap { fold(it) }.joinToString(separator = CRLF, postfix = CRLF)
    }

    private fun event(reminder: Reminder, occurrence: Occurrence, stamp: String): List<String> {
        val out = mutableListOf(
            "BEGIN:VEVENT",
            "UID:momento-${reminder.id}-${occurrence.epochDay}@momento.app",
            "DTSTAMP:$stamp",
        )
        if (reminder.isAllDay) {
            out += "DTSTART;VALUE=DATE:${DATE_STAMP.format(occurrence.day)}"
        } else {
            out += "DTSTART:${UTC_STAMP.format(occurrence.instant)}"
        }
        out += "SUMMARY:${escape(reminder.title)}"
        if (reminder.description.isNotBlank()) {
            out += "DESCRIPTION:${escape(reminder.description)}"
        }
        reminder.alertOffsetsMinutes.forEach { minutes ->
            out += "BEGIN:VALARM"
            out += "ACTION:DISPLAY"
            out += "DESCRIPTION:${escape(reminder.title)}"
            out += "TRIGGER:-PT${minutes}M"
            out += "END:VALARM"
        }
        out += "END:VEVENT"
        return out
    }

    /** Escapes text values as RFC 5545 requires: backslash, semicolon, comma and newlines. */
    internal fun escape(text: String): String = buildString {
        for (ch in text) {
            when (ch) {
                '\\' -> append("\\\\")
                ';' -> append("\\;")
                ',' -> append("\\,")
                '\n' -> append("\\n")
                '\r' -> Unit
                else -> append(ch)
            }
        }
    }

    /**
     * Folds a content line so no physical line exceeds 75 octets of UTF-8.
     * Continuation lines start with one space, and code points are never split.
     */
    internal fun fold(line: String): List<String> {
        if (line.toByteArray(Charsets.UTF_8).size <= MAX_LINE_OCTETS) return listOf(line)

        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var octets = 0
        var limit = MAX_LINE_OCTETS
        var index = 0
        while (index < line.length) {
            val codePoint = line.codePointAt(index)
            val bytes = String(Character.toChars(codePoint)).toByteArray(Charsets.UTF_8).size
            if (octets + bytes > limit) {
                parts += current.toString()
                current.clear()
                octets = 0
                // The leading space on continuation lines counts toward the 75-octet limit.
                limit = MAX_LINE_OCTETS - 1
            }
            current.appendCodePoint(codePoint)
            octets += bytes
            index += Character.charCount(codePoint)
        }
        parts += current.toString()
        return parts.mapIndexed { i, part -> if (i == 0) part else " $part" }
    }
}
