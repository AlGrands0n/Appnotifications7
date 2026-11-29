package com.momento.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeekCalendarTest {

    /** Sunday 29 November 2026. */
    private val sunday = LocalDate.of(2026, 11, 29)

    @Test
    fun weekStartsOnTheChosenDay() {
        assertEquals(LocalDate.of(2026, 11, 28), WeekCalendar.startOfWeek(sunday, DayOfWeek.SATURDAY))
        assertEquals(LocalDate.of(2026, 11, 23), WeekCalendar.startOfWeek(sunday, DayOfWeek.MONDAY))
        assertEquals(sunday, WeekCalendar.startOfWeek(sunday, DayOfWeek.SUNDAY))
    }

    @Test
    fun weekDaysAreSevenConsecutiveDaysFromTheStart() {
        val days = WeekCalendar.weekDays(sunday, DayOfWeek.SATURDAY)
        assertEquals(7, days.size)
        assertEquals(LocalDate.of(2026, 11, 28), days.first())
        assertEquals(LocalDate.of(2026, 12, 4), days.last())
        assertEquals(DayOfWeek.SATURDAY, days.first().dayOfWeek)
    }

    @Test
    fun weekdayOrderStartsAtTheFirstDay() {
        assertEquals(DayOfWeek.WEDNESDAY, WeekCalendar.weekdayOrder(DayOfWeek.WEDNESDAY).first())
        assertEquals(DayOfWeek.TUESDAY, WeekCalendar.weekdayOrder(DayOfWeek.WEDNESDAY).last())
    }

    @Test
    fun monthGridPadsToWholeWeeksAndAlignsTheFirstDay() {
        // 1 December 2026 is a Tuesday; with Sunday first, two blank cells come before it.
        val cells = WeekCalendar.monthCells(YearMonth.of(2026, 12), DayOfWeek.SUNDAY)
        assertEquals(35, cells.size)
        assertNull(cells[0])
        assertNull(cells[1])
        assertEquals(LocalDate.of(2026, 12, 1), cells[2])
        assertEquals(LocalDate.of(2026, 12, 31), cells.filterNotNull().last())
        assertEquals(0, cells.size % 7)
    }
}
