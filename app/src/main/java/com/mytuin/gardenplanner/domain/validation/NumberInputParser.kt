package com.mytuin.gardenplanner.domain.validation

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty

object NumberInputParser {
    fun parseFiniteDouble(raw: String): Double? =
        raw
            .trim()
            .replace(',', '.')
            .toDoubleOrNull()
            ?.takeIf { it.isFinite() }

    fun parsePositiveDouble(raw: String): Double? = parseFiniteDouble(raw)?.takeIf { it > 0.0 }

    fun parseNonNegativeDouble(raw: String): Double? = parseFiniteDouble(raw)?.takeIf { it >= 0.0 }

    fun parseDoubleInRange(
        raw: String,
        min: Double,
        max: Double,
    ): Double? = parseFiniteDouble(raw)?.takeIf { it in min..max }

    fun parseInt(raw: String): Int? = raw.trim().toIntOrNull()

    fun parsePositiveInt(raw: String): Int? = parseInt(raw)?.takeIf { it > 0 }

    fun parseIntInRange(
        raw: String,
        min: Int,
        max: Int,
    ): Int? = parseInt(raw)?.takeIf { it in min..max }
}

object MeasurementValidator {
    private const val MIN_PH = 0.0
    private const val MAX_PH = 14.0
    private const val MIN_PERCENT = 0.0
    private const val MAX_PERCENT = 100.0
    private const val MIN_SUNLIGHT_HOURS = 0.0
    private const val MAX_SUNLIGHT_HOURS = 24.0
    private const val MIN_TEMP_C = -60.0
    private const val MAX_TEMP_C = 80.0
    private const val MIN_TEMP_F = -76.0
    private const val MAX_TEMP_F = 176.0

    @StringRes
    fun validateValue(
        property: MeasurementProperty,
        value: Double,
        unitSystem: UnitSystem,
    ): Int? {
        if (!value.isFinite()) return R.string.soil_error_invalid_number
        return when (property) {
            MeasurementProperty.PH -> if (value !in MIN_PH..MAX_PH) R.string.soil_error_invalid_ph else null
            MeasurementProperty.MOISTURE,
            MeasurementProperty.HUMIDITY,
            MeasurementProperty.ORGANIC_MATTER,
            -> if (value !in MIN_PERCENT..MAX_PERCENT) R.string.measurement_error_invalid_percent else null
            MeasurementProperty.SUNLIGHT_HOURS ->
                if (value !in MIN_SUNLIGHT_HOURS..MAX_SUNLIGHT_HOURS) R.string.measurement_error_invalid_sunlight else null
            MeasurementProperty.TEMPERATURE ->
                validateTemperature(value, unitSystem)
            MeasurementProperty.DRAINAGE_TIME ->
                if (value <= 0.0) R.string.measurement_error_must_be_positive else null
            MeasurementProperty.RAINFALL,
            MeasurementProperty.LIGHT_INTENSITY,
            MeasurementProperty.ELECTRICAL_CONDUCTIVITY,
            MeasurementProperty.WIND_SPEED,
            MeasurementProperty.NITROGEN,
            MeasurementProperty.PHOSPHORUS,
            MeasurementProperty.POTASSIUM,
            MeasurementProperty.CALCIUM,
            MeasurementProperty.MAGNESIUM,
            MeasurementProperty.SULFUR,
            -> if (value < 0.0) R.string.measurement_error_non_negative else null
        }
    }

    @StringRes
    private fun validateTemperature(
        value: Double,
        unitSystem: UnitSystem,
    ): Int? =
        if (unitSystem == UnitSystem.IMPERIAL) {
            if (value !in MIN_TEMP_F..MAX_TEMP_F) R.string.measurement_error_invalid_temp_f else null
        } else {
            if (value !in MIN_TEMP_C..MAX_TEMP_C) R.string.measurement_error_invalid_temp_c else null
        }
}
