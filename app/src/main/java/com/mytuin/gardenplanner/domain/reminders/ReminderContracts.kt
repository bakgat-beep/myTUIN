package com.mytuin.gardenplanner.domain.reminders

import com.mytuin.gardenplanner.domain.display.ReminderFrequency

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
    )

    fun triggerImmediateCheck()
}
