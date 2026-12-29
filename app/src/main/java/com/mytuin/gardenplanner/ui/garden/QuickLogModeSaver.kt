package com.mytuin.gardenplanner.ui.garden

import androidx.compose.runtime.saveable.Saver
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.ui.activity.QuickLogMode

internal val QuickLogModeSaver: Saver<QuickLogMode?, String> =
    Saver(
        save = { mode ->
            when (mode) {
                null -> ""
                QuickLogMode.Water -> "water"
                QuickLogMode.Harvest -> "harvest"
                QuickLogMode.HarvestLoss -> "harvest_loss"
                QuickLogMode.Observe -> "observe"
                is QuickLogMode.GeneralActivity -> "activity:${mode.activityType.id}"
            }
        },
        restore = { raw ->
            when {
                raw.isEmpty() -> null
                raw == "water" -> QuickLogMode.Water
                raw == "harvest" -> QuickLogMode.Harvest
                raw == "harvest_loss" -> QuickLogMode.HarvestLoss
                raw == "observe" -> QuickLogMode.Observe
                raw.startsWith("activity:") ->
                    ActivityType.fromId(raw.removePrefix("activity:"))?.let { QuickLogMode.GeneralActivity(it) }
                else -> null
            }
        },
    )
