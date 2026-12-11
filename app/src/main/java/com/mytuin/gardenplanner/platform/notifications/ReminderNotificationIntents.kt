package com.mytuin.gardenplanner.platform.notifications

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.mytuin.gardenplanner.domain.reminders.ReminderRouteTarget
import com.mytuin.gardenplanner.ui.MainActivity

object ReminderNotificationIntents {
    private const val EXTRA_ROUTE_TYPE = "mytuin_reminder_route_type"
    private const val EXTRA_ROUTE_ARG = "mytuin_reminder_route_arg"
    private const val TYPE_GARDEN_DETAIL = "garden_detail"
    private const val TYPE_SPACE_DETAIL = "space_detail"
    private const val TYPE_SOIL_DIALOG = "soil_dialog"
    private const val TYPE_PLANTS = "plants"
    private const val TYPE_PLANNER = "planner"
    private const val TYPE_EXPERIMENTS = "experiments"
    private const val TYPE_INBOX = "inbox"

    fun createContentIntent(
        context: Context,
        requestCode: Int,
        target: ReminderRouteTarget,
    ): PendingIntent {
        val intent = createLaunchIntent(context, target)
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun createLaunchIntent(
        context: Context,
        target: ReminderRouteTarget,
    ): Intent =
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putRouteTarget(this, target)
        }

    fun putRouteTarget(
        intent: Intent,
        target: ReminderRouteTarget,
    ) {
        when (target) {
            is ReminderRouteTarget.GardenDetail -> {
                intent.putExtra(EXTRA_ROUTE_TYPE, TYPE_GARDEN_DETAIL)
                intent.putExtra(EXTRA_ROUTE_ARG, target.gardenId)
            }
            is ReminderRouteTarget.SpaceDetail -> {
                intent.putExtra(EXTRA_ROUTE_TYPE, TYPE_SPACE_DETAIL)
                intent.putExtra(EXTRA_ROUTE_ARG, target.spaceId)
            }
            is ReminderRouteTarget.SoilDialog -> {
                intent.putExtra(EXTRA_ROUTE_TYPE, TYPE_SOIL_DIALOG)
                target.spaceId?.let { intent.putExtra(EXTRA_ROUTE_ARG, it) }
            }
            ReminderRouteTarget.Plants -> intent.putExtra(EXTRA_ROUTE_TYPE, TYPE_PLANTS)
            ReminderRouteTarget.Planner -> intent.putExtra(EXTRA_ROUTE_TYPE, TYPE_PLANNER)
            ReminderRouteTarget.Experiments -> intent.putExtra(EXTRA_ROUTE_TYPE, TYPE_EXPERIMENTS)
            ReminderRouteTarget.Inbox -> intent.putExtra(EXTRA_ROUTE_TYPE, TYPE_INBOX)
        }
    }

    fun extractRouteTarget(intent: Intent?): ReminderRouteTarget? {
        val type = intent?.getStringExtra(EXTRA_ROUTE_TYPE) ?: return null
        val arg = intent.getStringExtra(EXTRA_ROUTE_ARG)?.takeIf { it.isNotBlank() }
        return when (type) {
            TYPE_GARDEN_DETAIL -> if (arg != null) ReminderRouteTarget.GardenDetail(arg) else ReminderRouteTarget.Inbox
            TYPE_SPACE_DETAIL -> if (arg != null) ReminderRouteTarget.SpaceDetail(arg) else ReminderRouteTarget.Inbox
            TYPE_SOIL_DIALOG -> ReminderRouteTarget.SoilDialog(arg)
            TYPE_PLANTS -> ReminderRouteTarget.Plants
            TYPE_PLANNER -> ReminderRouteTarget.Planner
            TYPE_EXPERIMENTS -> ReminderRouteTarget.Experiments
            TYPE_INBOX -> ReminderRouteTarget.Inbox
            else -> null
        }
    }
}
