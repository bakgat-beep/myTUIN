package com.mytuin.gardenplanner.domain.usecases.garden

import com.mytuin.gardenplanner.domain.error.ValidationError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class GardenLocationValidatorTest {
    @Test
    fun accepts_valid_coordinates_and_timezone() {
        GardenLocationValidator.validate(
            latitude = -33.9249,
            longitude = 18.4241,
            timezone = "Africa/Johannesburg",
        )
    }

    @Test
    fun accepts_all_null_location_fields() {
        GardenLocationValidator.validate(
            latitude = null,
            longitude = null,
            timezone = null,
        )
    }

    @Test
    fun rejects_partial_coordinate_pair() {
        val error =
            assertThrows(ValidationError::class.java) {
                GardenLocationValidator.validate(latitude = -33.9, longitude = null, timezone = null)
            }
        assertEquals("longitude", error.field)
    }

    @Test
    fun rejects_out_of_range_and_non_finite_coordinates() {
        assertThrows(ValidationError::class.java) {
            GardenLocationValidator.validate(latitude = 91.0, longitude = 0.0, timezone = null)
        }
        assertThrows(ValidationError::class.java) {
            GardenLocationValidator.validate(latitude = 0.0, longitude = 181.0, timezone = null)
        }
        assertThrows(ValidationError::class.java) {
            GardenLocationValidator.validate(latitude = Double.NaN, longitude = 0.0, timezone = null)
        }
        assertThrows(ValidationError::class.java) {
            GardenLocationValidator.validate(latitude = 0.0, longitude = Double.POSITIVE_INFINITY, timezone = null)
        }
    }

    @Test
    fun rejects_invalid_timezone_identifier() {
        val error =
            assertThrows(ValidationError::class.java) {
                GardenLocationValidator.validate(latitude = null, longitude = null, timezone = "Mars/Olympus_Mons")
            }
        assertEquals("timezone", error.field)
    }
}
