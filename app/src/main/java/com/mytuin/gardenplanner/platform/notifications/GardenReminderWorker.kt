package com.mytuin.gardenplanner.platform.notifications

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.reminders.ReminderRunOutcome
import com.mytuin.gardenplanner.domain.reminders.RunReminderCheckUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class GardenReminderWorker
    @AssistedInject
    constructor(
        @Assisted appContext: Context,
        @Assisted workerParams: WorkerParameters,
        private val runReminderCheck: RunReminderCheckUseCase,
    ) : CoroutineWorker(appContext, workerParams) {
        override suspend fun doWork(): Result =
            try {
                val runResult = runReminderCheck()
                if (runResult.outcome == ReminderRunOutcome.FAILED) {
                    Log.w(TAG, "Reminder delivery failed; scheduling retry")
                    Result.retry()
                } else {
                    Result.success()
                }
            } catch (e: DomainError) {
                Log.w(TAG, "Domain error during background reminder evaluation", e)
                Result.retry()
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Transient state error during background reminder evaluation", e)
                Result.retry()
            }

        private companion object {
            const val TAG = "GardenReminderWorker"
        }
    }
