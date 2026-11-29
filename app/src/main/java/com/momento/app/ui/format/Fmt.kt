package com.momento.app.ui.format

import com.momento.app.domain.Occurrence
import com.momento.app.settings.ClockStyle
import com.momento.app.settings.TimeFormat
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Locale-aware date, time and number formatting. Digits and clock style follow the locale. */
object Fmt {

    fun clock(time: LocalTime, locale: Locale): String =
        time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.MEDIUM).withLocale(locale))

    /** Short time, honouring the user's 12-hour or 24-hour choice (or the device setting). */
    fun time(time: LocalTime, locale: Locale): String = when (ClockStyle.mode) {
        TimeFormat.H24 -> time.format(DateTimeFormatter.ofPattern("HH:mm", locale))
        TimeFormat.H12 -> time.format(DateTimeFormatter.ofPattern("h:mm a", locale))
        TimeFormat.SYSTEM -> time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
    }

    fun dayShort(day: LocalDate, locale: Locale): String =
        day.format(DateTimeFormatter.ofPattern("EEE d MMM", locale))

    fun dayLong(day: LocalDate, locale: Locale): String =
        day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))

    fun occurrence(occurrence: Occurrence, locale: Locale): String =
        dayShort(occurrence.day, locale) + " · " + time(occurrence.at.toLocalTime(), locale)

    /** Hours and minutes until [target], or null when it has already passed. */
    fun remaining(now: Instant, target: Instant): Duration? {
        val diff = Duration.between(now, target)
        return if (diff.isNegative || diff.isZero) null else diff
    }
}
