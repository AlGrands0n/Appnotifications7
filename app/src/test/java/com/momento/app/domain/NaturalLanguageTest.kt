package com.momento.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NaturalLanguageTest {

    /** Sunday, 29 November 2026, 06:00. Every expectation below is derived from this. */
    private val now = LocalDateTime.of(2026, 11, 29, 6, 0)
    private val today: LocalDate = now.toLocalDate()

    private fun parsed(input: String): ParsedReminder =
        requireNotNull(NaturalLanguage.parse(input, now)) { "Expected a reading for: $input" }

    /** First day on or after [from] that satisfies [accept]. */
    private fun firstDay(from: LocalDate, accept: (LocalDate) -> Boolean): LocalDate =
        generateSequence(from) { it.plusDays(1) }.first(accept)

    @Test
    fun englishTomorrowWithTimeAndTitle() {
        val r = parsed("Remind me tomorrow at 8 AM to attend my lecture")
        assertEquals("Attend my lecture", r.title)
        assertEquals(today.plusDays(1), r.startDate)
        assertEquals(LocalTime.of(8, 0), r.time)
        assertEquals(Recurrence(), r.recurrence)
        assertTrue(r.hasExplicitDate)
        assertTrue(r.hasExplicitTime)
    }

    @Test
    fun everyMondayAtNineRepeatsOnMondays() {
        val r = parsed("Remind me every Monday at 9 AM to study")
        assertEquals("Study", r.title)
        assertEquals(RepeatType.SELECTED_WEEKDAYS, r.recurrence.type)
        assertEquals(setOf(DayOfWeek.MONDAY), r.recurrence.weekdays)
        assertEquals(LocalTime.of(9, 0), r.time)
        // 09:00 is still ahead of 06:00 today, but today is a Sunday, so the first Monday counts.
        assertEquals(firstDay(today) { it.dayOfWeek == DayOfWeek.MONDAY }, r.startDate)
    }

    @Test
    fun everyDayListWithCommasAndAndReadsAllDays() {
        val r = parsed("Every Monday, Wednesday and Friday at 8 pm to exercise")
        assertEquals("Exercise", r.title)
        assertEquals(
            setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
            r.recurrence.weekdays,
        )
        assertEquals(LocalTime.of(20, 0), r.time)
    }

    @Test
    fun explicitDateWithoutTimeUsesNineAm() {
        val r = parsed("Remind me on December 15 to pay my bill")
        assertEquals("Pay my bill", r.title)
        assertEquals(LocalDate.of(2026, 12, 15), r.startDate)
        assertEquals(LocalTime.of(9, 0), r.time)
        assertTrue(r.hasExplicitDate)
        assertFalse(r.hasExplicitTime)
    }

    @Test
    fun relativeDaysWithTwentyFourHourTime() {
        val r = parsed("remind me in 3 days to call mom at 18:00")
        assertEquals("Call mom", r.title)
        assertEquals(today.plusDays(3), r.startDate)
        assertEquals(LocalTime.of(18, 0), r.time)
    }

    @Test
    fun everyWeekdayAtHalfPastSevenSkipsTheWeekend() {
        val r = parsed("Every weekday at 7:30 to go to gym")
        assertEquals("Go to gym", r.title)
        assertEquals(RepeatType.WEEKDAYS, r.recurrence.type)
        assertEquals(LocalTime.of(7, 30), r.time)
        assertEquals(firstDay(today) { it.dayOfWeek.value <= 5 }, r.startDate)
    }

    @Test
    fun everyTwoWeeksIsBiweekly() {
        val r = parsed("remind me every two weeks to pay rent")
        assertEquals("Pay rent", r.title)
        assertEquals(RepeatType.BIWEEKLY, r.recurrence.type)
    }

    @Test
    fun timeAlreadyPassedTodayMovesToTomorrow() {
        // 05:00 is before 06:00 now, so the reminder cannot land in the past.
        val r = parsed("remind me at 5 AM to stretch")
        assertEquals("Stretch", r.title)
        assertEquals(LocalTime.of(5, 0), r.time)
        assertEquals(today.plusDays(1), r.startDate)
        assertFalse(r.hasExplicitDate)
    }

    @Test
    fun noTitleReturnsNull() {
        assertNull(NaturalLanguage.parse("remind me tomorrow at 8", now))
        assertNull(NaturalLanguage.parse("Remind me tomorrow", now))
    }

    @Test
    fun impossibleDateReturnsNull() {
        assertNull(NaturalLanguage.parse("Remind me on February 31 to pay", now))
    }

    @Test
    fun arabicTomorrowAtEightInTheMorning() {
        val r = parsed("ذكرني غدًا الساعة 8 صباحًا بحضور المحاضرة")
        assertEquals("بحضور المحاضرة", r.title)
        assertEquals(today.plusDays(1), r.startDate)
        assertEquals(LocalTime.of(8, 0), r.time)
    }

    @Test
    fun arabicIndicDigitsAreRead() {
        val r = parsed("ذكرني غدا الساعة ٨ صباحا بالقراءة")
        assertEquals("بالقراءة", r.title)
        assertEquals(LocalTime.of(8, 0), r.time)
    }

    @Test
    fun arabicEveryThursdayAtSevenInTheEvening() {
        val r = parsed("ذكرني كل خميس الساعة 7 مساء بالمذاكرة")
        assertEquals("بالمذاكرة", r.title)
        assertEquals(RepeatType.SELECTED_WEEKDAYS, r.recurrence.type)
        assertEquals(setOf(DayOfWeek.THURSDAY), r.recurrence.weekdays)
        assertEquals(LocalTime.of(19, 0), r.time)
        assertEquals(firstDay(today) { it.dayOfWeek == DayOfWeek.THURSDAY }, r.startDate)
    }

    @Test
    fun arabicDayAfterTomorrowAtNineInTheMorning() {
        val r = parsed("ذكرني بعد غد الساعة 9 صباحا بشراء الخبز")
        assertEquals("بشراء الخبز", r.title)
        assertEquals(today.plusDays(2), r.startDate)
        assertEquals(LocalTime.of(9, 0), r.time)
    }

    @Test
    fun arabicExplicitDateMonthName() {
        val r = parsed("ذكرني في 15 ديسمبر بدفع الفاتورة")
        assertEquals("بدفع الفاتورة", r.title)
        assertEquals(LocalDate.of(2026, 12, 15), r.startDate)
        assertEquals(LocalTime.of(9, 0), r.time)
    }
}
