package com.mytuin.gardenplanner.domain.reminders

import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.display.ReminderTimeSlot

interface ReminderNotifier {
    fun canPostNotifications(): Boolean

    fun notify(
        gardenName: String,
        plan: ReminderPlan,
    ): ReminderPostResult

    fun cancelAll()
}

interface ReminderScheduler {
    fun syncSchedule(
        enabled: Boolean,
        frequency: ReminderFrequency,
        timeSlot: ReminderTimeSlot = ReminderTimeSlot.DEFAULT,
    )

    fun triggerImmediateCheck()
}
