package com.mytuin.gardenplanner.domain.validation

import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NumberInputParserTest {
    @Test
    fun parseFiniteDouble_rejectsNonFiniteAndInvalidInputs() {
        assertNull(NumberInputParser.parseFiniteDouble(""))
        assertNull(NumberInputParser.parseFiniteDouble("   "))
        assertNull(NumberInputParser.parseFiniteDouble("NaN"))
        assertNull(NumberInputParser.parseFiniteDouble("Infinity"))
        assertNull(NumberInputParser.parseFiniteDouble("-Infinity"))
        assertNull(NumberInputParser.parseFiniteDouble("abc"))
    }

    @Test
    fun parseFiniteDouble_parsesTrimmedAndCommaDecimals() {
        assertEquals(7.25, NumberInputParser.parseFiniteDouble(" 7,25 ")!!, 0.0001)
        assertEquals(-12.5, NumberInputParser.parseFiniteDouble("-12.5")!!, 0.0001)
    }

    @Test
    fun parsePositiveAndNonNegativeDouble_enforceSignBounds() {
        assertNull(NumberInputParser.parsePositiveDouble("0"))
        assertNull(NumberInputParser.parsePositiveDouble("-0.1"))
        assertNull(NumberInputParser.parsePositiveDouble("Infinity"))
        assertEquals(0.01, NumberInputParser.parsePositiveDouble("0.01")!!, 0.0001)

        assertEquals(0.0, NumberInputParser.parseNonNegativeDouble("0")!!, 0.0001)
        assertNull(NumberInputParser.parseNonNegativeDouble("-0.01"))
    }

    @Test
    fun parseIntAndRanges_enforceInclusiveBounds() {
        assertEquals(12, NumberInputParser.parseInt(" 12 "))
        assertNull(NumberInputParser.parseInt("12.5"))
        assertNull(NumberInputParser.parsePositiveInt("0"))
        assertEquals(1, NumberInputParser.parsePositiveInt("1"))
        assertNull(NumberInputParser.parseIntInRange("0", 1, 12))
        assertNull(NumberInputParser.parseIntInRange("13", 1, 12))
        assertEquals(12, NumberInputParser.parseIntInRange("12", 1, 12))
        assertNull(NumberInputParser.parseDoubleInRange("14.1", 0.0, 14.0))
        assertEquals(14.0, NumberInputParser.parseDoubleInRange("14", 0.0, 14.0)!!, 0.0001)
    }

    @Test
    fun measurementValidator_enforcesPhysicalAndScaleBounds() {
        assertEquals(
            R.string.soil_error_invalid_number,
            MeasurementValidator.validateValue(MeasurementProperty.PH, Double.NaN, UnitSystem.METRIC),
        )
        assertEquals(
            R.string.soil_error_invalid_number,
            MeasurementValidator.validateValue(MeasurementProperty.TEMPERATURE, Double.POSITIVE_INFINITY, UnitSystem.METRIC),
        )
        assertEquals(
            R.string.soil_error_invalid_ph,
            MeasurementValidator.validateValue(MeasurementProperty.PH, 14.5, UnitSystem.METRIC),
        )
        assertNull(MeasurementValidator.validateValue(MeasurementProperty.PH, 6.5, UnitSystem.METRIC))

        assertEquals(
            R.string.measurement_error_invalid_percent,
            MeasurementValidator.validateValue(MeasurementProperty.MOISTURE, 101.0, UnitSystem.METRIC),
        )
        assertNull(MeasurementValidator.validateValue(MeasurementProperty.ORGANIC_MATTER, 100.0, UnitSystem.METRIC))

        assertEquals(
            R.string.measurement_error_invalid_sunlight,
            MeasurementValidator.validateValue(MeasurementProperty.SUNLIGHT_HOURS, 25.0, UnitSystem.METRIC),
        )
        assertNull(MeasurementValidator.validateValue(MeasurementProperty.SUNLIGHT_HOURS, 24.0, UnitSystem.METRIC))

        assertEquals(
            R.string.measurement_error_invalid_temp_c,
            MeasurementValidator.validateValue(MeasurementProperty.TEMPERATURE, 81.0, UnitSystem.METRIC),
        )
        assertNull(MeasurementValidator.validateValue(MeasurementProperty.TEMPERATURE, 81.0, UnitSystem.IMPERIAL))
        assertEquals(
            R.string.measurement_error_invalid_temp_f,
            MeasurementValidator.validateValue(MeasurementProperty.TEMPERATURE, -80.0, UnitSystem.IMPERIAL),
        )

        assertEquals(
            R.string.measurement_error_must_be_positive,
            MeasurementValidator.validateValue(MeasurementProperty.DRAINAGE_TIME, 0.0, UnitSystem.METRIC),
        )
        assertNull(MeasurementValidator.validateValue(MeasurementProperty.DRAINAGE_TIME, 0.5, UnitSystem.METRIC))

        assertEquals(
            R.string.measurement_error_non_negative,
            MeasurementValidator.validateValue(MeasurementProperty.NITROGEN, -0.1, UnitSystem.METRIC),
        )
        assertNull(MeasurementValidator.validateValue(MeasurementProperty.NITROGEN, 0.0, UnitSystem.METRIC))
    }
}
