package com.mytuin.gardenplanner.platform.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.mytuin.gardenplanner.R

object ReminderChannels {
    const val CHANNEL_ID = "garden_reminders"
    const val GROUP_KEY = "com.mytuin.gardenplanner.REMINDERS"
    const val SUMMARY_NOTIFICATION_ID = 7000
    const val BASE_ITEM_NOTIFICATION_ID = 7001

    fun ensureReminderChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_description)
            }
        manager.createNotificationChannel(channel)
    }
}
