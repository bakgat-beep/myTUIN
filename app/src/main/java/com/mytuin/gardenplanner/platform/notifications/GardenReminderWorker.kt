package com.mytuin.gardenplanner.platform.notifications

import android.content.Context
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.reminders.ReminderRunOutcome
import com.mytuin.gardenplanner.domain.reminders.RunReminderCheckUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.IOException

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
                    Log.w(TAG, "Reminder delivery failed; handling retry")
                    retryOrFail()
                } else {
                    Result.success()
                }
            } catch (e: DomainError) {
                Log.w(TAG, "Domain error during background reminder evaluation", e)
                retryOrFail()
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Transient state error during background reminder evaluation", e)
                retryOrFail()
            } catch (e: SQLiteException) {
                Log.w(TAG, "Transient database error during background reminder evaluation", e)
                retryOrFail()
            } catch (e: IOException) {
                Log.w(TAG, "Transient IO error during background reminder evaluation", e)
                retryOrFail()
            }

        private fun retryOrFail(): Result =
            if (runAttemptCount >= MAX_RETRY_ATTEMPTS) {
                Log.e(TAG, "Reminder worker reached max retry attempts ($MAX_RETRY_ATTEMPTS); failing")
                Result.failure()
            } else {
                Result.retry()
            }

        private companion object {
            const val TAG = "GardenReminderWorker"
            const val MAX_RETRY_ATTEMPTS = 3
        }
    }
