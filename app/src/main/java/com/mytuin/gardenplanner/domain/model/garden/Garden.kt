package com.mytuin.gardenplanner.domain.model.garden

import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Garden — domain model.
 *
 * V1_DATABASE_SCHEMA.md §11. DATA_MODEL.md §5.
 * Field names are camelCase — see Plant.kt for the mapping rationale.
 *
 * Location is structured data, not vocabulary (V1_DATABASE_SCHEMA §11;
 * CORE_ARCHITECTURE §22). Exact coordinates are private (V1_DATABASE_SCHEMA
 * §11; CORE_ARCHITECTURE §80).
 */
data class Garden(
    val id: String,
    val name: String,
    val description: String?,
    val countryCode: String?,
    val region: String?,
    val locality: String?,
    val latitude: Double?,
    val longitude: Double?,
    val timezone: String?,
    val hemisphere: Hemisphere,
    val status: RecordStatus,
    val createdAt: Long,
    val updatedAt: Long,
    val lastSpringFrostMonth: Int? = null,
    val lastSpringFrostDay: Int? = null,
    val firstAutumnFrostMonth: Int? = null,
    val firstAutumnFrostDay: Int? = null,
    val hardinessZone: String? = null,
    val frostDatesUserConfirmed: Boolean = false,
)

private const val MIN_LATITUDE = -90.0
private const val MAX_LATITUDE = 90.0
private const val MIN_LONGITUDE = -180.0
private const val MAX_LONGITUDE = 180.0

enum class GardenLocationStatus {
    NONE,
    COUNTRY_OR_REGION_ONLY,
    INCOMPLETE_OR_INVALID_COORDINATES,
    COMPLETE_COORDINATES,
}

data class GardenLocationCompleteness(
    val status: GardenLocationStatus,
    val hasValidCoordinates: Boolean,
    val hasValidCountryOrRegion: Boolean,
    val hasPartialOrInvalidCoordinates: Boolean,
    val isSetupComplete: Boolean,
)

fun Garden.evaluateLocationCompleteness(): GardenLocationCompleteness {
    val hasValidCoords =
        isValidCoordinate(latitude, MIN_LATITUDE, MAX_LATITUDE) &&
            isValidCoordinate(longitude, MIN_LONGITUDE, MAX_LONGITUDE)
    val hasPartialOrInvalidCoords = (latitude != null || longitude != null) && !hasValidCoords
    val hasCountryOrRegion = !countryCode.isNullOrBlank() || !region.isNullOrBlank()

    val status =
        when {
            hasPartialOrInvalidCoords -> GardenLocationStatus.INCOMPLETE_OR_INVALID_COORDINATES
            hasValidCoords -> GardenLocationStatus.COMPLETE_COORDINATES
            hasCountryOrRegion -> GardenLocationStatus.COUNTRY_OR_REGION_ONLY
            else -> GardenLocationStatus.NONE
        }

    return GardenLocationCompleteness(
        status = status,
        hasValidCoordinates = hasValidCoords,
        hasValidCountryOrRegion = hasCountryOrRegion,
        hasPartialOrInvalidCoordinates = hasPartialOrInvalidCoords,
        isSetupComplete = hasValidCoords || (hasCountryOrRegion && !hasPartialOrInvalidCoords),
    )
}

private fun isValidCoordinate(
    value: Double?,
    min: Double,
    max: Double,
): Boolean = value != null && value.isFinite() && value in min..max

fun Garden?.resolvedZoneId(): ZoneId {
    val raw = this?.timezone?.trim()?.takeIf { it.isNotEmpty() } ?: return ZoneOffset.UTC
    return runCatching { ZoneId.of(raw) }.getOrDefault(ZoneOffset.UTC)
}

fun Garden.effectiveHemisphere(): Hemisphere {
    if (hemisphere != Hemisphere.UNKNOWN) return hemisphere
    val lat = latitude ?: return Hemisphere.UNKNOWN
    if (!lat.isFinite() || lat !in MIN_LATITUDE..MAX_LATITUDE) return Hemisphere.UNKNOWN
    return when {
        kotlin.math.abs(lat) < EQUATORIAL_BAND_DEG -> Hemisphere.EQUATORIAL
        lat > 0.0 -> Hemisphere.NORTHERN
        else -> Hemisphere.SOUTHERN
    }
}

private const val EQUATORIAL_BAND_DEG = 10.0

fun Garden.toNewGardenLocation(): NewGardenLocation =
    NewGardenLocation(
        countryCode = countryCode,
        region = region,
        locality = locality,
        latitude = latitude,
        longitude = longitude,
        timezone = timezone,
        hemisphere = hemisphere,
    )
