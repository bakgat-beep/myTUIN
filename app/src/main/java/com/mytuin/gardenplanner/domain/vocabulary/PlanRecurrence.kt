package com.mytuin.gardenplanner.domain.vocabulary

import java.time.LocalDate

enum class PlanRecurrence(
    override val id: String,
) : VocabularyValue {
    WEEKLY("weekly"),
    FORTNIGHTLY("fortnightly"),
    MONTHLY("monthly"),
    SEASONAL("seasonal"),
    ;

    fun nextDate(from: LocalDate): LocalDate =
        when (this) {
            WEEKLY -> from.plusWeeks(1)
            FORTNIGHTLY -> from.plusWeeks(2)
            MONTHLY -> from.plusMonths(1)
            SEASONAL -> from.plusMonths(SEASON_MONTHS)
        }

    companion object {
        private const val SEASON_MONTHS = 3L

        fun fromId(id: String): PlanRecurrence? = entries.firstOrNull { it.id == id }
    }
}
