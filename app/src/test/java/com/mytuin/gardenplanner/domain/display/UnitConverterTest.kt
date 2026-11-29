package com.mytuin.gardenplanner.domain.display

import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class UnitConverterTest {
    @Test
    fun `length area and volume convert symmetrically between metric and imperial`() {
        val metres = 3.0
        val feet = UnitConverter.lengthToDisplay(metres, UnitSystem.IMPERIAL)
        assertEquals(9.8425, feet, 0.001)
        assertEquals(metres, UnitConverter.lengthToMetres(feet, UnitSystem.IMPERIAL), 0.001)
        assertEquals(metres, UnitConverter.lengthToDisplay(metres, UnitSystem.METRIC), 0.0001)

        val sqM = 4.0
        val sqFt = UnitConverter.areaToDisplay(sqM, UnitSystem.IMPERIAL)
        assertEquals(43.0556, sqFt, 0.01)
        assertEquals(sqM, UnitConverter.areaToSqMetres(sqFt, UnitSystem.IMPERIAL), 0.001)

        val cuM = 2.0
        val cuFt = UnitConverter.volumeToDisplay(cuM, UnitSystem.IMPERIAL)
        assertEquals(70.6293, cuFt, 0.01)
        assertEquals(cuM, UnitConverter.volumeToCuMetres(cuFt, UnitSystem.IMPERIAL), 0.001)
    }

    @Test
    fun `temperature volume and mass convert between celsius litre kg and fahrenheit gallon pound oz`() {
        assertEquals(68.0, UnitConverter.celsiusToFahrenheit(20.0), 0.001)
        assertEquals(20.0, UnitConverter.fahrenheitToCelsius(68.0), 0.001)

        assertEquals(1.0, UnitConverter.litresToGallons(UnitConverter.gallonsToLitres(1.0)), 0.0001)
        assertEquals(1.0, UnitConverter.kgToPounds(UnitConverter.poundsToKg(1.0)), 0.0001)
        assertEquals(1.0, UnitConverter.gramsToOunces(UnitConverter.ouncesToGrams(1.0)), 0.0001)
    }

    @Test
    fun `formatMeasurement renders metric and imperial strings`() {
        assertEquals("20.0 °C", UnitConverter.formatMeasurement(20.0, QuantityUnit.CELSIUS, UnitSystem.METRIC))
        assertEquals("68.0 °F", UnitConverter.formatMeasurement(20.0, QuantityUnit.CELSIUS, UnitSystem.IMPERIAL))
        assertEquals("3.8 L", UnitConverter.formatMeasurement(3.785411784, QuantityUnit.LITRE, UnitSystem.METRIC))
        assertEquals("1.0 gal", UnitConverter.formatMeasurement(3.785411784, QuantityUnit.LITRE, UnitSystem.IMPERIAL))
        assertEquals("6.5 pH", UnitConverter.formatMeasurement(6.5, QuantityUnit.PH, UnitSystem.IMPERIAL))
    }
}
