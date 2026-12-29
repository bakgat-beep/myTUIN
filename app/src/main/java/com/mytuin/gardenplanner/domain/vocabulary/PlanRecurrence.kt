package com.mytuin.gardenplanner.domain.vocabulary

import java.time.DayOfWeek
import java.time.LocalDate

enum class PlanRecurrence(
    override val id: String,
) : VocabularyValue {
    DAILY("daily"),
    EVERY_N_DAYS("every_n_days"),
    SPECIFIC_WEEKDAYS("specific_weekdays"),
    WEEKLY("weekly"),
    FORTNIGHTLY("fortnightly"),
    MONTHLY("monthly"),
    SEASONAL("seasonal"),
    ;

    fun nextDate(
        from: LocalDate,
        intervalDays: Int? = null,
        daysOfWeekMask: Int? = null,
    ): LocalDate =
        when (this) {
            DAILY -> from.plusDays(1)
            EVERY_N_DAYS -> from.plusDays((intervalDays ?: DEFAULT_INTERVAL_DAYS).coerceIn(1, MAX_INTERVAL_DAYS).toLong())
            SPECIFIC_WEEKDAYS -> nextMatchingWeekday(from, daysOfWeekMask ?: 0)
            WEEKLY -> from.plusWeeks(1)
            FORTNIGHTLY -> from.plusWeeks(2)
            MONTHLY -> from.plusMonths(1)
            SEASONAL -> from.plusMonths(SEASON_MONTHS)
        }

    fun upcomingDates(
        from: LocalDate,
        count: Int,
        intervalDays: Int? = null,
        daysOfWeekMask: Int? = null,
    ): List<LocalDate> {
        if (count <= 0) return emptyList()
        val result = ArrayList<LocalDate>(count)
        var cursor = from
        repeat(count) {
            cursor = nextDate(cursor, intervalDays, daysOfWeekMask)
            result += cursor
        }
        return result
    }

    private fun nextMatchingWeekday(
        from: LocalDate,
        mask: Int,
    ): LocalDate {
        if (mask and ALL_WEEKDAYS_MASK == 0) return from.plusWeeks(1)
        for (offset in 1..DAYS_IN_WEEK) {
            val candidate = from.plusDays(offset.toLong())
            if (isDaySelected(mask, candidate.dayOfWeek)) {
                return candidate
            }
        }
        return from.plusWeeks(1)
    }

    companion object {
        private const val SEASON_MONTHS = 3L
        private const val DAYS_IN_WEEK = 7
        const val DEFAULT_INTERVAL_DAYS = 3
        const val MAX_INTERVAL_DAYS = 365
        const val ALL_WEEKDAYS_MASK = 0b111_1111

        fun bitFor(day: DayOfWeek): Int = 1 shl (day.value - 1)

        fun isDaySelected(
            mask: Int,
            day: DayOfWeek,
        ): Boolean = (mask and bitFor(day)) != 0

        fun toggleDay(
            mask: Int,
            day: DayOfWeek,
        ): Int = mask xor bitFor(day)

        fun selectedDays(mask: Int): List<DayOfWeek> = DayOfWeek.entries.filter { isDaySelected(mask, it) }

        fun maskFromDays(days: Collection<DayOfWeek>): Int = days.fold(0) { acc, day -> acc or bitFor(day) }

        fun fromId(id: String): PlanRecurrence? = entries.firstOrNull { it.id == id }
    }
}
