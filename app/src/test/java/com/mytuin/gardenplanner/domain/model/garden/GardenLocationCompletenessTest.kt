package com.mytuin.gardenplanner.domain.model.garden

import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GardenLocationCompletenessTest {
    private fun garden(
        countryCode: String? = null,
        region: String? = null,
        locality: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
    ) = Garden(
        id = "garden_loc_test",
        name = "Test Garden",
        description = null,
        countryCode = countryCode,
        region = region,
        locality = locality,
        latitude = latitude,
        longitude = longitude,
        timezone = null,
        hemisphere = Hemisphere.SOUTHERN,
        status = RecordStatus.ACTIVE,
        createdAt = 1L,
        updatedAt = 1L,
    )

    @Test
    fun `empty or locality-only garden evaluates as NONE and incomplete`() {
        val empty = garden().evaluateLocationCompleteness()
        assertEquals(GardenLocationStatus.NONE, empty.status)
        assertFalse(empty.hasValidCoordinates)
        assertFalse(empty.hasValidCountryOrRegion)
        assertFalse(empty.hasPartialOrInvalidCoordinates)
        assertFalse(empty.isSetupComplete)

        val blankCountry = garden(countryCode = "  ", region = "", locality = "Stellenbosch").evaluateLocationCompleteness()
        assertEquals(GardenLocationStatus.NONE, blankCountry.status)
        assertFalse(blankCountry.isSetupComplete)
    }

    @Test
    fun `country or region without coordinates evaluates as COUNTRY_OR_REGION_ONLY and complete`() {
        val countryOnly = garden(countryCode = "ZA").evaluateLocationCompleteness()
        assertEquals(GardenLocationStatus.COUNTRY_OR_REGION_ONLY, countryOnly.status)
        assertFalse(countryOnly.hasValidCoordinates)
        assertTrue(countryOnly.hasValidCountryOrRegion)
        assertFalse(countryOnly.hasPartialOrInvalidCoordinates)
        assertTrue(countryOnly.isSetupComplete)

        val regionOnly = garden(region = "Western Cape").evaluateLocationCompleteness()
        assertEquals(GardenLocationStatus.COUNTRY_OR_REGION_ONLY, regionOnly.status)
        assertTrue(regionOnly.isSetupComplete)
    }

    @Test
    fun `valid coordinate pair evaluates as COMPLETE_COORDINATES including boundaries`() {
        val valid = garden(latitude = -33.9249, longitude = 18.4241).evaluateLocationCompleteness()
        assertEquals(GardenLocationStatus.COMPLETE_COORDINATES, valid.status)
        assertTrue(valid.hasValidCoordinates)
        assertFalse(valid.hasPartialOrInvalidCoordinates)
        assertTrue(valid.isSetupComplete)

        val minBounds = garden(latitude = -90.0, longitude = -180.0).evaluateLocationCompleteness()
        assertEquals(GardenLocationStatus.COMPLETE_COORDINATES, minBounds.status)
        assertTrue(minBounds.hasValidCoordinates)

        val maxBounds = garden(latitude = 90.0, longitude = 180.0).evaluateLocationCompleteness()
        assertEquals(GardenLocationStatus.COMPLETE_COORDINATES, maxBounds.status)
        assertTrue(maxBounds.hasValidCoordinates)

        val zeroZero = garden(latitude = 0.0, longitude = 0.0).evaluateLocationCompleteness()
        assertEquals(GardenLocationStatus.COMPLETE_COORDINATES, zeroZero.status)
        assertTrue(zeroZero.hasValidCoordinates)
    }

    @Test
    fun `partial or non-finite or out-of-range coordinates evaluate as INCOMPLETE_OR_INVALID_COORDINATES`() {
        val cases =
            listOf(
                garden(countryCode = "ZA", latitude = -33.92, longitude = null),
                garden(countryCode = "ZA", latitude = null, longitude = 18.42),
                garden(countryCode = "ZA", latitude = Double.NaN, longitude = 18.42),
                garden(countryCode = "ZA", latitude = -33.92, longitude = Double.POSITIVE_INFINITY),
                garden(countryCode = "ZA", latitude = Double.NEGATIVE_INFINITY, longitude = 18.42),
                garden(countryCode = "ZA", latitude = 90.001, longitude = 18.42),
                garden(countryCode = "ZA", latitude = -90.001, longitude = 18.42),
                garden(countryCode = "ZA", latitude = -33.92, longitude = 180.001),
                garden(countryCode = "ZA", latitude = -33.92, longitude = -180.001),
            )

        cases.forEach { invalidGarden ->
            val result = invalidGarden.evaluateLocationCompleteness()
            assertEquals(GardenLocationStatus.INCOMPLETE_OR_INVALID_COORDINATES, result.status)
            assertFalse(result.hasValidCoordinates)
            assertTrue(result.hasPartialOrInvalidCoordinates)
            assertFalse(result.isSetupComplete)
        }
    }
}
