package com.mytuin.gardenplanner.testdoubles

import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.display.ReminderTimeSlot
import com.mytuin.gardenplanner.domain.reminders.ReminderNotifier
import com.mytuin.gardenplanner.domain.reminders.ReminderPlan
import com.mytuin.gardenplanner.domain.reminders.ReminderPostResult
import com.mytuin.gardenplanner.domain.reminders.ReminderScheduler

class FakeReminderNotifier(
    var canPost: Boolean = true,
    var forcedResult: ReminderPostResult? = null,
) : ReminderNotifier {
    val deliveredPlans = mutableListOf<Pair<String, ReminderPlan>>()
    var cancelledCount: Int = 0

    override fun canPostNotifications(): Boolean = canPost

    override fun notify(
        gardenName: String,
        plan: ReminderPlan,
    ): ReminderPostResult {
        val override = forcedResult
        return when {
            override != null -> {
                if (override is ReminderPostResult.Posted) {
                    deliveredPlans.add(gardenName to plan)
                }
                override
            }
            plan.candidates.isEmpty() -> ReminderPostResult.SkippedNoCandidates
            !canPost -> ReminderPostResult.SkippedPermissionDenied
            else -> {
                deliveredPlans.add(gardenName to plan)
                ReminderPostResult.Posted(deliveredCount = plan.candidates.size)
            }
        }
    }

    override fun cancelAll() {
        cancelledCount += 1
    }
}

class FakeReminderScheduler : ReminderScheduler {
    val syncedSchedules = mutableListOf<Pair<Boolean, ReminderFrequency>>()
    val syncedTimeSlots = mutableListOf<ReminderTimeSlot>()
    var immediateTriggerCount: Int = 0

    override fun syncSchedule(
        enabled: Boolean,
        frequency: ReminderFrequency,
        timeSlot: ReminderTimeSlot,
    ) {
        syncedSchedules.add(enabled to frequency)
        syncedTimeSlots.add(timeSlot)
    }

    override fun triggerImmediateCheck() {
        immediateTriggerCount += 1
    }
}
