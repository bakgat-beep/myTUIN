package com.mytuin.gardenplanner.platform.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.reminders.ReminderScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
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
            val request =
                PeriodicWorkRequestBuilder<GardenReminderWorker>(
                    frequency.intervalDays,
                    TimeUnit.DAYS,
                ).setConstraints(constraints)
                    .build()
            workManager.enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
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
        }
    }
