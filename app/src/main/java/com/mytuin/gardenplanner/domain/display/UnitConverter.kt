package com.mytuin.gardenplanner.domain.display

import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import java.util.Locale

private const val METRES_PER_FOOT = 0.3048
private const val SQ_METRES_PER_SQ_FOOT = METRES_PER_FOOT * METRES_PER_FOOT
private const val CU_METRES_PER_CU_FOOT = METRES_PER_FOOT * METRES_PER_FOOT * METRES_PER_FOOT
private const val CM_PER_INCH = 2.54
private const val LITRES_PER_US_GALLON = 3.785411784
private const val KG_PER_POUND = 0.45359237
private const val GRAMS_PER_OUNCE = 28.349523125
private const val FAHRENHEIT_SCALE = 9.0 / 5.0
private const val FAHRENHEIT_OFFSET = 32.0
private const val IMPERIAL_WHOLE_INCHES_THRESHOLD = 10.0

/**
 * Pure presentation-layer unit conversion & formatting helpers (DEC-042).
 *
 * Canonical metric values remain unchanged in Room/backups; conversion
 * happens solely for display and converting Imperial user inputs back to
 * canonical metric before saving.
 */
@Suppress("TooManyFunctions")
object UnitConverter {
    fun lengthToDisplay(
        metres: Double,
        unitSystem: UnitSystem,
    ): Double =
        when (unitSystem) {
            UnitSystem.METRIC -> metres
            UnitSystem.IMPERIAL -> metres / METRES_PER_FOOT
        }

    fun lengthToMetres(
        displayValue: Double,
        unitSystem: UnitSystem,
    ): Double =
        when (unitSystem) {
            UnitSystem.METRIC -> displayValue
            UnitSystem.IMPERIAL -> displayValue * METRES_PER_FOOT
        }

    fun areaToDisplay(
        sqMetres: Double,
        unitSystem: UnitSystem,
    ): Double =
        when (unitSystem) {
            UnitSystem.METRIC -> sqMetres
            UnitSystem.IMPERIAL -> sqMetres / SQ_METRES_PER_SQ_FOOT
        }

    fun areaToSqMetres(
        displayValue: Double,
        unitSystem: UnitSystem,
    ): Double =
        when (unitSystem) {
            UnitSystem.METRIC -> displayValue
            UnitSystem.IMPERIAL -> displayValue * SQ_METRES_PER_SQ_FOOT
        }

    fun volumeToDisplay(
        cuMetres: Double,
        unitSystem: UnitSystem,
    ): Double =
        when (unitSystem) {
            UnitSystem.METRIC -> cuMetres
            UnitSystem.IMPERIAL -> cuMetres / CU_METRES_PER_CU_FOOT
        }

    fun volumeToCuMetres(
        displayValue: Double,
        unitSystem: UnitSystem,
    ): Double =
        when (unitSystem) {
            UnitSystem.METRIC -> displayValue
            UnitSystem.IMPERIAL -> displayValue * CU_METRES_PER_CU_FOOT
        }

    fun celsiusToFahrenheit(celsius: Double): Double = celsius * FAHRENHEIT_SCALE + FAHRENHEIT_OFFSET

    fun fahrenheitToCelsius(fahrenheit: Double): Double = (fahrenheit - FAHRENHEIT_OFFSET) / FAHRENHEIT_SCALE

    fun litresToGallons(litres: Double): Double = litres / LITRES_PER_US_GALLON

    fun gallonsToLitres(gallons: Double): Double = gallons * LITRES_PER_US_GALLON

    fun kgToPounds(kg: Double): Double = kg / KG_PER_POUND

    fun poundsToKg(pounds: Double): Double = pounds * KG_PER_POUND

    fun gramsToOunces(grams: Double): Double = grams / GRAMS_PER_OUNCE

    fun ouncesToGrams(ounces: Double): Double = ounces * GRAMS_PER_OUNCE

    fun cmToInches(cm: Double): Double = cm / CM_PER_INCH

    fun inchesToCm(inches: Double): Double = inches * CM_PER_INCH

    fun lengthUnitLabel(unitSystem: UnitSystem): String =
        when (unitSystem) {
            UnitSystem.METRIC -> "m"
            UnitSystem.IMPERIAL -> "ft"
        }

    fun areaUnitLabel(unitSystem: UnitSystem): String =
        when (unitSystem) {
            UnitSystem.METRIC -> "m²"
            UnitSystem.IMPERIAL -> "ft²"
        }

    fun volumeUnitLabel(unitSystem: UnitSystem): String =
        when (unitSystem) {
            UnitSystem.METRIC -> "m³"
            UnitSystem.IMPERIAL -> "ft³"
        }

    fun convertForDisplay(
        value: Double,
        unit: QuantityUnit,
        unitSystem: UnitSystem,
    ): Pair<Double, String> =
        when (unitSystem) {
            UnitSystem.METRIC -> value to metricLabel(unit)
            UnitSystem.IMPERIAL ->
                when (unit) {
                    QuantityUnit.CELSIUS -> celsiusToFahrenheit(value) to "°F"
                    QuantityUnit.LITRE -> litresToGallons(value) to "gal"
                    QuantityUnit.KILOGRAM -> kgToPounds(value) to "lb"
                    QuantityUnit.GRAM -> gramsToOunces(value) to "oz"
                    QuantityUnit.METRE -> lengthToDisplay(value, UnitSystem.IMPERIAL) to "ft"
                    QuantityUnit.CENTIMETRE -> cmToInches(value) to "in"
                    QuantityUnit.SQUARE_METRE -> areaToDisplay(value, UnitSystem.IMPERIAL) to "ft²"
                    else -> value to metricLabel(unit)
                }
        }

    fun formatMeasurement(
        value: Double,
        unit: QuantityUnit,
        unitSystem: UnitSystem,
    ): String {
        val (converted, label) = convertForDisplay(value, unit, unitSystem)
        return "${formatNumber(converted)} $label"
    }

    fun formatSpacingCm(
        spacingCm: Double,
        unitSystem: UnitSystem,
    ): String =
        when (unitSystem) {
            UnitSystem.METRIC -> "${kotlin.math.round(spacingCm).toInt()} cm"
            UnitSystem.IMPERIAL -> {
                val inches = cmToInches(spacingCm)
                if (inches >= IMPERIAL_WHOLE_INCHES_THRESHOLD) {
                    "${kotlin.math.round(inches).toInt()} in"
                } else {
                    "${formatNumber(inches)} in"
                }
            }
        }

    fun formatArea(
        sqMetres: Double,
        unitSystem: UnitSystem,
    ): String = "${formatNumber(areaToDisplay(sqMetres, unitSystem))} ${areaUnitLabel(unitSystem)}"

    fun formatNumber(value: Double): String = "%.1f".format(Locale.US, value)

    fun metricLabel(unit: QuantityUnit): String =
        when (unit) {
            QuantityUnit.CELSIUS -> "°C"
            QuantityUnit.FAHRENHEIT -> "°F"
            QuantityUnit.LITRE -> "L"
            QuantityUnit.MILLILITRE -> "mL"
            QuantityUnit.KILOGRAM -> "kg"
            QuantityUnit.GRAM -> "g"
            QuantityUnit.METRE -> "m"
            QuantityUnit.CENTIMETRE -> "cm"
            QuantityUnit.SQUARE_METRE -> "m²"
            QuantityUnit.PERCENT -> "%"
            QuantityUnit.PH -> "pH"
            QuantityUnit.INCHES -> "in"
            else -> unit.id.replace('_', ' ')
        }
}
