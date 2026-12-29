package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere

/**
 * Editable location fields shared by garden creation and location editing.
 */
internal data class LocationFieldsDraft(
    val countryCode: String,
    val region: String,
    val locality: String,
    val timezone: String,
    val hemisphere: Hemisphere,
)

/**
 * Shared country-selection and device-location inference rules used by both
 * [CreateGardenViewModel] and [EditGardenLocationSheet].
 */
internal object GardenLocationInference {
    fun applyCountrySelection(
        current: LocationFieldsDraft,
        rawCode: String,
        overwriteExisting: Boolean,
    ): LocationFieldsDraft {
        val normalized = rawCode.trim().uppercase()
        val validRegionsForNew = GardenLocationReference.regionsForCountry(normalized)
        val nextRegion =
            if (overwriteExisting && current.countryCode != normalized && current.region !in validRegionsForNew) {
                ""
            } else {
                current.region
            }
        val nextHemisphere =
            resolveHemisphere(
                normalizedCode = normalized,
                currentHemisphere = current.hemisphere,
                overwriteExisting = overwriteExisting,
            )
        val nextTimezone =
            resolveTimezone(
                normalizedCode = normalized,
                currentTimezone = current.timezone,
                overwriteExisting = overwriteExisting,
            )
        return current.copy(
            countryCode = normalized,
            region = nextRegion,
            hemisphere = nextHemisphere,
            timezone = nextTimezone,
        )
    }

    private fun resolveHemisphere(
        normalizedCode: String,
        currentHemisphere: Hemisphere,
        overwriteExisting: Boolean,
    ): Hemisphere {
        if (normalizedCode.isEmpty()) {
            return if (overwriteExisting) Hemisphere.UNKNOWN else currentHemisphere
        }
        val inferred = GardenLocationReference.hemisphereForCountry(normalizedCode)
        val shouldReplace = overwriteExisting || currentHemisphere == Hemisphere.UNKNOWN
        return if (shouldReplace && inferred != Hemisphere.UNKNOWN) inferred else currentHemisphere
    }

    private fun resolveTimezone(
        normalizedCode: String,
        currentTimezone: String,
        overwriteExisting: Boolean,
    ): String {
        val suggested = GardenLocationReference.defaultTimezoneForCountry(normalizedCode) ?: return currentTimezone
        return if (overwriteExisting || currentTimezone.isBlank()) suggested else currentTimezone
    }

    fun applyDeviceLocation(
        current: LocationFieldsDraft,
        location: DeviceLocationResult,
    ): LocationFieldsDraft {
        val rawCountry =
            location.countryCode
                ?.trim()
                ?.uppercase()
                .orEmpty()
        val nextCountry = if (rawCountry.length == 2) rawCountry else current.countryCode
        val countryChanged = nextCountry.isNotEmpty() && nextCountry != current.countryCode
        val matchedRegion = DeviceLocationMath.matchCuratedRegion(nextCountry, location.region)
        val nextRegion =
            when {
                matchedRegion != null -> matchedRegion
                countryChanged && current.region !in GardenLocationReference.regionsForCountry(nextCountry) -> ""
                else -> current.region
            }
        val nextLocality =
            location.locality
                ?.trim()
                .orEmpty()
                .ifBlank { current.locality }
        val inferredHemisphere = DeviceLocationMath.inferHemisphere(location.latitude)
        val nextHemisphere =
            if (inferredHemisphere != Hemisphere.UNKNOWN) inferredHemisphere else current.hemisphere
        val suggestedZone = GardenLocationReference.defaultTimezoneForCountry(nextCountry)
        val nextTimezone =
            if (countryChanged || current.timezone.isBlank()) {
                suggestedZone ?: current.timezone
            } else {
                current.timezone
            }
        return LocationFieldsDraft(
            countryCode = nextCountry,
            region = nextRegion,
            locality = nextLocality,
            timezone = nextTimezone,
            hemisphere = nextHemisphere,
        )
    }
}
