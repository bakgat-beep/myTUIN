package com.mytuin.gardenplanner.domain.garden

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

object WateringStatusHelper {
    fun daysSinceLastWatering(
        activities: List<Activity>,
        growingSpaceId: String?,
        nowMillis: Long,
        zoneId: ZoneId,
    ): Int? {
        val lastMillis =
            activities
                .asSequence()
                .filter { it.status != RecordStatus.ARCHIVED }
                .filter { it.activityType == ActivityType.WATERING }
                .filter { growingSpaceId == null || it.growingSpaceId == growingSpaceId }
                .maxOfOrNull { it.occurredAt }
                ?: return null
        val lastDate = Instant.ofEpochMilli(lastMillis).atZone(zoneId).toLocalDate()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        return ChronoUnit.DAYS.between(lastDate, today).toInt().coerceAtLeast(0)
    }
}
