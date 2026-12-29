package com.mytuin.gardenplanner.platform.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.reminders.EvaluateReminderCandidates
import com.mytuin.gardenplanner.domain.reminders.ReminderCandidate
import com.mytuin.gardenplanner.domain.reminders.ReminderNotifier
import com.mytuin.gardenplanner.domain.reminders.ReminderPlan
import com.mytuin.gardenplanner.domain.reminders.ReminderPostResult
import com.mytuin.gardenplanner.domain.reminders.ReminderRouteTarget
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidReminderNotifier
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : ReminderNotifier {
        override fun canPostNotifications(): Boolean {
            val managerCompat = NotificationManagerCompat.from(context)
            if (!managerCompat.areNotificationsEnabled()) return false
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }

        @SuppressLint("MissingPermission")
        override fun notify(
            gardenName: String,
            plan: ReminderPlan,
        ): ReminderPostResult =
            when {
                plan.candidates.isEmpty() -> ReminderPostResult.SkippedNoCandidates
                !canPostNotifications() -> ReminderPostResult.SkippedPermissionDenied
                else ->
                    try {
                        ReminderChannels.ensureReminderChannel(context)
                        val manager = NotificationManagerCompat.from(context)
                        clearStaleSlots(manager)

                        plan.candidates.forEachIndexed { index, candidate ->
                            val notificationId = ReminderChannels.BASE_ITEM_NOTIFICATION_ID + index
                            manager.notify(notificationId, buildCandidateNotification(gardenName, notificationId, candidate))
                        }
                        manager.notify(ReminderChannels.SUMMARY_NOTIFICATION_ID, buildSummaryNotification(gardenName, plan))
                        ReminderPostResult.Posted(deliveredCount = plan.candidates.size)
                    } catch (e: SecurityException) {
                        Log.w(TAG, "Permission error posting reminder notifications", e)
                        ReminderPostResult.Failed(null)
                    } catch (e: IllegalStateException) {
                        Log.w(TAG, "State error posting reminder notifications", e)
                        ReminderPostResult.Failed(null)
                    }
            }

        private companion object {
            const val TAG = "AndroidReminderNotifier"
        }

        private fun buildCandidateNotification(
            gardenName: String,
            notificationId: Int,
            candidate: ReminderCandidate,
        ): android.app.Notification {
            val displayTitle =
                candidate.title.ifBlank { context.getString(fallbackTitleRes(candidate.itemType)) }
            val displayBody = candidate.body.ifBlank { displayTitle }
            return NotificationCompat
                .Builder(context, ReminderChannels.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_garden)
                .setContentTitle(displayTitle)
                .setContentText(displayBody)
                .setStyle(NotificationCompat.BigTextStyle().bigText(displayBody))
                .setSubText(gardenName)
                .setGroup(ReminderChannels.GROUP_KEY)
                .setAutoCancel(true)
                .setContentIntent(
                    ReminderNotificationIntents.createContentIntent(
                        context = context,
                        requestCode = notificationId,
                        target = candidate.routeTarget,
                    ),
                ).setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
        }

        private fun fallbackTitleRes(type: InboxItemType): Int =
            when (type) {
                InboxItemType.ACTION -> R.string.notification_fallback_action
                InboxItemType.WARNING -> R.string.notification_fallback_warning
                InboxItemType.OBSERVATION_REQUEST -> R.string.notification_fallback_observation
                InboxItemType.INFORMATION_REQUEST -> R.string.notification_fallback_information
                InboxItemType.EXPERIMENT -> R.string.notification_fallback_experiment
                InboxItemType.KNOWLEDGE -> R.string.notification_fallback_knowledge
            }

        private fun buildSummaryNotification(
            gardenName: String,
            plan: ReminderPlan,
        ) = NotificationCompat
            .Builder(context, ReminderChannels.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_garden)
            .setContentTitle(context.getString(R.string.notification_summary_title))
            .setContentText(formatSummaryText(gardenName, plan))
            .setGroup(ReminderChannels.GROUP_KEY)
            .setGroupSummary(true)
            .setAutoCancel(true)
            .setContentIntent(
                ReminderNotificationIntents.createContentIntent(
                    context = context,
                    requestCode = ReminderChannels.SUMMARY_NOTIFICATION_ID,
                    target = ReminderRouteTarget.Inbox,
                ),
            ).build()

        private fun formatSummaryText(
            gardenName: String,
            plan: ReminderPlan,
        ): String =
            if (plan.overflowCount > 0) {
                context.getString(
                    R.string.notification_summary_overflow_text,
                    plan.candidates.size,
                    gardenName,
                    plan.overflowCount,
                )
            } else {
                context.getString(
                    R.string.notification_summary_text,
                    plan.candidates.size,
                    gardenName,
                )
            }

        override fun cancelAll() {
            val manager = NotificationManagerCompat.from(context)
            manager.cancel(ReminderChannels.SUMMARY_NOTIFICATION_ID)
            clearStaleSlots(manager)
        }

        private fun clearStaleSlots(manager: NotificationManagerCompat) {
            for (index in 0 until EvaluateReminderCandidates.MAX_NOTIFICATIONS_PER_RUN) {
                manager.cancel(ReminderChannels.BASE_ITEM_NOTIFICATION_ID + index)
            }
        }
    }
