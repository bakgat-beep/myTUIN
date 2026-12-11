package com.mytuin.gardenplanner.domain.display

/**
 * Cadence options for offline background garden reminders.
 */
enum class ReminderFrequency(
    val id: String,
    val intervalDays: Long,
) {
    DAILY("daily", intervalDays = 1L),
    EVERY_THREE_DAYS("every_three_days", intervalDays = 3L),
    WEEKLY("weekly", intervalDays = 7L),
    ;

    companion object {
        val DEFAULT: ReminderFrequency = DAILY

        fun fromId(id: String): ReminderFrequency? = entries.firstOrNull { it.id == id }
    }
}
