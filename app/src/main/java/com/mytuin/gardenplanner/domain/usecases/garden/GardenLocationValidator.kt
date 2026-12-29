package com.mytuin.gardenplanner.domain.usecases.garden

import com.mytuin.gardenplanner.domain.error.ValidationError
import java.time.DateTimeException
import java.time.ZoneId

/**
 * Shared validation for garden location fields used by both [CreateGarden]
 * and [UpdateGardenLocation].
 */
internal object GardenLocationValidator {
    private val LATITUDE_RANGE = -90.0..90.0
    private val LONGITUDE_RANGE = -180.0..180.0

    fun validate(
        latitude: Double?,
        longitude: Double?,
        timezone: String?,
    ) {
        if ((latitude == null) != (longitude == null)) {
            throw ValidationError(
                field = if (latitude == null) "latitude" else "longitude",
                reason = "Latitude and longitude must both be provided or both be empty",
            )
        }
        if (latitude != null && (!latitude.isFinite() || latitude !in LATITUDE_RANGE)) {
            throw ValidationError(
                field = "latitude",
                reason = "Latitude must be a finite number between -90 and 90",
            )
        }
        if (longitude != null && (!longitude.isFinite() || longitude !in LONGITUDE_RANGE)) {
            throw ValidationError(
                field = "longitude",
                reason = "Longitude must be a finite number between -180 and 180",
            )
        }
        validateTimezone(timezone)
    }

    private fun validateTimezone(timezone: String?) {
        val trimmedZone = timezone?.trim()
        if (!trimmedZone.isNullOrEmpty()) {
            try {
                ZoneId.of(trimmedZone)
            } catch (e: DateTimeException) {
                throw ValidationError(
                    field = "timezone",
                    reason = "Invalid timezone identifier: $trimmedZone",
                    cause = e,
                )
            }
        }
    }
}
