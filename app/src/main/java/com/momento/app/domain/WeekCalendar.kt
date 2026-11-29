package com.momento.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** Calendar layout that depends on the user's chosen first day of the week. */
object WeekCalendar {

    /** The first day of the week (per [firstDay]) that contains [date]. */
    fun startOfWeek(date: LocalDate, firstDay: DayOfWeek): LocalDate {
        val back = (date.dayOfWeek.value - firstDay.value + 7) % 7
        return date.minusDays(back.toLong())
    }

    /** The seven days of the week that contains [date], starting at [firstDay]. */
    fun weekDays(date: LocalDate, firstDay: DayOfWeek): List<LocalDate> {
        val start = startOfWeek(date, firstDay)
        return (0L..6L).map { start.plusDays(it) }
    }

    /** Column headers in order, starting at [firstDay]. */
    fun weekdayOrder(firstDay: DayOfWeek): List<DayOfWeek> = (0L..6L).map { firstDay.plus(it) }

    /**
     * Cells for a month grid: null for the blank cells before the 1st and after
     * the last day, so the result always holds complete weeks.
     */
    fun monthCells(month: YearMonth, firstDay: DayOfWeek): List<LocalDate?> {
        val leading = (month.atDay(1).dayOfWeek.value - firstDay.value + 7) % 7
        val days = month.lengthOfMonth()
        val total = ((leading + days + 6) / 7) * 7
        return (0 until total).map { index ->
            val dayNumber = index - leading + 1
            if (dayNumber in 1..days) month.atDay(dayNumber) else null
        }
    }
}
