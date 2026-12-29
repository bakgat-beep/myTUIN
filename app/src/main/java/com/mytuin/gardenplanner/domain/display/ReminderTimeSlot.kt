package com.mytuin.gardenplanner.domain.display

enum class ReminderTimeSlot(
    val id: String,
    val preferredHour: Int?,
) {
    ANY_TIME("any_time", null),
    MORNING("morning", 7),
    EVENING("evening", 18),
    ;

    companion object {
        val DEFAULT: ReminderTimeSlot = ANY_TIME

        fun fromId(id: String): ReminderTimeSlot? = entries.firstOrNull { it.id == id }
    }
}
