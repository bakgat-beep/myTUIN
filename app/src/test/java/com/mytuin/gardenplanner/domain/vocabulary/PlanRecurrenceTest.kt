package com.mytuin.gardenplanner.domain.vocabulary

import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanRecurrenceTest {
    @Test
    fun daily_advances_one_day_per_step() {
        val start = LocalDate.of(2026, 4, 1)
        val dates = PlanRecurrence.DAILY.upcomingDates(start, count = 3)
        assertEquals(
            listOf(
                LocalDate.of(2026, 4, 2),
                LocalDate.of(2026, 4, 3),
                LocalDate.of(2026, 4, 4),
            ),
            dates,
        )
    }

    @Test
    fun everyNDays_clamps_and_advances_by_interval() {
        val start = LocalDate.of(2026, 4, 1)
        assertEquals(LocalDate.of(2026, 4, 6), PlanRecurrence.EVERY_N_DAYS.nextDate(start, intervalDays = 5))
        assertEquals(LocalDate.of(2026, 4, 2), PlanRecurrence.EVERY_N_DAYS.nextDate(start, intervalDays = 0))
        assertEquals(start.plusDays(365), PlanRecurrence.EVERY_N_DAYS.nextDate(start, intervalDays = 999))
    }

    @Test
    fun specificWeekdays_picks_matching_days_across_week_boundary() {
        val mask = PlanRecurrence.maskFromDays(listOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
        assertTrue(PlanRecurrence.isDaySelected(mask, DayOfWeek.MONDAY))
        assertTrue(PlanRecurrence.isDaySelected(mask, DayOfWeek.THURSDAY))
        assertFalse(PlanRecurrence.isDaySelected(mask, DayOfWeek.TUESDAY))

        // 2026-04-02 is Thursday
        val start = LocalDate.of(2026, 4, 2)
        val next = PlanRecurrence.SPECIFIC_WEEKDAYS.upcomingDates(start, count = 3, daysOfWeekMask = mask)
        assertEquals(
            listOf(
                LocalDate.of(2026, 4, 6), // Mon
                LocalDate.of(2026, 4, 9), // Thu
                LocalDate.of(2026, 4, 13), // Mon
            ),
            next,
        )
    }

    @Test
    fun toggleDay_flips_bit_cleanly() {
        val initial = PlanRecurrence.maskFromDays(listOf(DayOfWeek.WEDNESDAY))
        val added = PlanRecurrence.toggleDay(initial, DayOfWeek.FRIDAY)
        assertEquals(listOf(DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY), PlanRecurrence.selectedDays(added))
        val removed = PlanRecurrence.toggleDay(added, DayOfWeek.WEDNESDAY)
        assertEquals(listOf(DayOfWeek.FRIDAY), PlanRecurrence.selectedDays(removed))
    }

    @Test
    fun specificWeekdays_with_empty_mask_falls_back_to_weekly() {
        val start = LocalDate.of(2026, 4, 2)
        assertEquals(start.plusWeeks(1), PlanRecurrence.SPECIFIC_WEEKDAYS.nextDate(start, daysOfWeekMask = 0))
    }
}
