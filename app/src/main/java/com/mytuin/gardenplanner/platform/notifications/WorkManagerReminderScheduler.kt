package com.mytuin.gardenplanner.platform.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.display.ReminderTimeSlot
import com.mytuin.gardenplanner.domain.reminders.ReminderScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkManagerReminderScheduler
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : ReminderScheduler {
        override fun syncSchedule(
            enabled: Boolean,
            frequency: ReminderFrequency,
            timeSlot: ReminderTimeSlot,
        ) {
            val workManager = WorkManager.getInstance(context)
            if (!enabled) {
                workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK_NAME)
                return
            }
            val constraints =
                Constraints
                    .Builder()
                    .setRequiresBatteryNotLow(true)
                    .build()
            val initialDelayMillis = computeInitialDelayMillis(ZonedDateTime.now(), timeSlot)
            val requestBuilder =
                PeriodicWorkRequestBuilder<GardenReminderWorker>(
                    frequency.intervalDays,
                    TimeUnit.DAYS,
                ).setConstraints(constraints)
            if (initialDelayMillis > 0L) {
                requestBuilder.setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
            }
            val policy =
                if (timeSlot.preferredHour != null) {
                    ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE
                } else {
                    ExistingPeriodicWorkPolicy.UPDATE
                }
            workManager.enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK_NAME,
                policy,
                requestBuilder.build(),
            )
        }

        override fun triggerImmediateCheck() {
            val request = OneTimeWorkRequestBuilder<GardenReminderWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_ONE_TIME_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }

        companion object {
            const val UNIQUE_PERIODIC_WORK_NAME = "mytuin_periodic_garden_reminders"
            const val UNIQUE_ONE_TIME_WORK_NAME = "mytuin_immediate_garden_reminder_check"

            internal fun computeInitialDelayMillis(
                now: ZonedDateTime,
                timeSlot: ReminderTimeSlot,
            ): Long {
                val targetHour = timeSlot.preferredHour ?: return 0L
                val todayTarget = now.withHour(targetHour).withMinute(0).withSecond(0).withNano(0)
                val nextTarget = if (todayTarget.isAfter(now)) todayTarget else todayTarget.plusDays(1)
                return Duration.between(now, nextTarget).toMillis().coerceAtLeast(0L)
            }
        }
    }
