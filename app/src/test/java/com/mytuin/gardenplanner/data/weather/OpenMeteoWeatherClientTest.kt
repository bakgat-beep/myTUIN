package com.mytuin.gardenplanner.data.weather

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class OpenMeteoWeatherClientTest {
    @Test
    fun parseForecastJson_parses_daily_values_and_averages_hourly_soil_metrics() {
        val json =
            """
            {
              "daily": {
                "time": ["2026-04-10", "2026-04-11"],
                "temperature_2m_max": [24.5, 28.0],
                "temperature_2m_min": [11.0, 13.5],
                "precipitation_sum": [3.2, 0.0],
                "precipitation_probability_max": [60, 10]
              },
              "hourly": {
                "time": ["2026-04-10T00:00", "2026-04-10T12:00", "2026-04-11T00:00"],
                "soil_temperature_0cm": [16.0, 22.0, 18.0],
                "soil_moisture_0_to_1cm": [0.20, 0.40, 0.25]
              }
            }
            """.trimIndent()

        val snapshot = OpenMeteoWeatherClient().parseForecastJson("g1", -33.9, 18.4, 999L, json)
        assertEquals(OpenMeteoWeatherClient.ATTRIBUTION, snapshot.attribution)
        assertEquals(2, snapshot.daily.size)
        val day1 = snapshot.daily[0]
        assertEquals(LocalDate.of(2026, 4, 10), day1.date)
        assertEquals(24.5, day1.tempMaxC, 0.001)
        assertEquals(11.0, day1.tempMinC, 0.001)
        assertEquals(3.2, day1.precipitationMm ?: -1.0, 0.001)
        assertEquals(60, day1.precipitationProbabilityPercent)
        assertEquals(19.0, day1.soilTempC ?: 0.0, 0.001)
        assertEquals(0.30, day1.soilMoistureFraction ?: 0.0, 0.001)
    }

    @Test
    fun roundCoordinate_rounds_to_two_decimals_for_privacy() {
        assertEquals(-33.92, OpenMeteoWeatherClient.roundCoordinate(-33.9249), 0.0001)
        assertEquals(18.43, OpenMeteoWeatherClient.roundCoordinate(18.426), 0.0001)
    }

    @Test
    fun parseForecastJson_skips_days_with_missing_temperatures_and_clamps_precip_bounds() {
        val json =
            """
            {
              "daily": {
                "time": ["2026-04-10", "2026-04-11", "bad-date"],
                "temperature_2m_max": [null, 21.0, 22.0],
                "temperature_2m_min": [5.0, 10.0, 12.0],
                "precipitation_sum": [1.0, -3.5, 0.0],
                "precipitation_probability_max": [50, 145, 20]
              }
            }
            """.trimIndent()

        val snapshot = OpenMeteoWeatherClient().parseForecastJson("g1", -33.92, 18.43, 999L, json)
        assertEquals(1, snapshot.daily.size)
        val day = snapshot.daily.single()
        assertEquals(LocalDate.of(2026, 4, 11), day.date)
        assertEquals(0.0, day.precipitationMm ?: -1.0, 0.001)
        assertEquals(100, day.precipitationProbabilityPercent)
    }

    @Test
    fun parseForecastJson_preserves_missing_or_null_precipitation_as_null() {
        val json =
            """
            {
              "daily": {
                "time": ["2026-04-12", "2026-04-13"],
                "temperature_2m_max": [22.0, 23.0],
                "temperature_2m_min": [10.0, 11.0],
                "precipitation_sum": [null, "bad"],
                "precipitation_probability_max": [null, "bad"]
              }
            }
            """.trimIndent()

        val snapshot = OpenMeteoWeatherClient().parseForecastJson("g1", -33.92, 18.43, 999L, json)
        assertEquals(2, snapshot.daily.size)
        snapshot.daily.forEach { day ->
            org.junit.Assert.assertNull(day.precipitationMm)
            org.junit.Assert.assertNull(day.precipitationProbabilityPercent)
        }
    }
}
