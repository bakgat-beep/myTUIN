package com.mytuin.gardenplanner.domain.weather

import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.weather.DailyWeatherForecast
import com.mytuin.gardenplanner.domain.model.weather.WeatherSnapshot
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherAlertEvaluatorTest {
    private fun plant(
        id: String,
        frost: FrostSensitivity? = null,
        heat: HeatTolerance? = null,
    ) = Plant(
        id = id,
        canonicalName = id,
        scientificName = null,
        genus = null,
        species = null,
        family = null,
        lifecycle = null,
        description = null,
        status = RecordStatus.ACTIVE,
        createdAt = 1L,
        updatedAt = 1L,
        growthRate = null,
        supportRequirement = null,
        lightRequirement = null,
        shadeTolerance = null,
        temperatureClass = null,
        frostSensitivity = frost,
        heatTolerance = heat,
        droughtTolerance = null,
        salinityTolerance = null,
        waterloggingTolerance = null,
        maturity = null,
        maintenanceDemand = null,
        pollinationRequirement = null,
        containerSuitable = null,
        fertilityRequirement = null,
        toxicity = null,
    )

    @Test
    fun evaluates_frost_heat_and_rain_delay_alerts_with_crop_counts() {
        val today = LocalDate.of(2026, 4, 10)
        val snapshot =
            WeatherSnapshot(
                gardenId = "g1",
                fetchedAtMillis = 1000L,
                latitude = -33.9,
                longitude = 18.4,
                daily =
                    listOf(
                        DailyWeatherForecast(today, tempMinC = 1.0, tempMaxC = 22.0, precipitationMm = 8.0, precipitationProbabilityPercent = 80),
                        DailyWeatherForecast(today.plusDays(1), tempMinC = 14.0, tempMaxC = 37.0, precipitationMm = 0.0, precipitationProbabilityPercent = 5),
                    ),
                attribution = "Weather data by Open-Meteo.com",
            )
        val plants =
            listOf(
                plant("tomato", frost = FrostSensitivity.SENSITIVE, heat = HeatTolerance.TOLERANT),
                plant("lettuce", frost = FrostSensitivity.TOLERANT, heat = HeatTolerance.SENSITIVE),
            )

        val alerts = WeatherAlertEvaluator.evaluate(snapshot, plants, today)
        assertEquals(3, alerts.size)
        val frost = alerts.first { it.kind == WeatherAlertKind.FROST_RISK }
        val heat = alerts.first { it.kind == WeatherAlertKind.HEATWAVE_RISK }
        val rain = alerts.first { it.kind == WeatherAlertKind.RAIN_DELAY_WATERING }
        assertEquals(1, frost.affectedCropCount)
        assertEquals(1, heat.affectedCropCount)
        assertEquals(8.0, rain.triggerValue, 0.001)
        assertEquals(false, rain.triggerIsPercent)
    }

    @Test
    fun rain_delay_triggered_by_probability_only_marks_triggerIsPercent_true() {
        val today = LocalDate.of(2026, 4, 10)
        val snapshot =
            WeatherSnapshot(
                gardenId = "g1",
                fetchedAtMillis = 1000L,
                latitude = -33.9,
                longitude = 18.4,
                daily =
                    listOf(
                        DailyWeatherForecast(
                            date = today,
                            tempMinC = 14.0,
                            tempMaxC = 22.0,
                            precipitationMm = 0.2,
                            precipitationProbabilityPercent = 75,
                        ),
                    ),
                attribution = "Weather data by Open-Meteo.com",
            )

        val alerts = WeatherAlertEvaluator.evaluate(snapshot, emptyList(), today)
        assertEquals(1, alerts.size)
        val rain = alerts.single()
        assertEquals(WeatherAlertKind.RAIN_DELAY_WATERING, rain.kind)
        assertEquals(true, rain.triggerIsPercent)
        assertEquals(75.0, rain.triggerValue, 0.001)
    }

    @Test
    fun missing_precipitation_values_do_not_emit_spurious_alerts_or_crash() {
        val today = LocalDate.of(2026, 4, 10)
        val bothNull =
            WeatherSnapshot(
                gardenId = "g1",
                fetchedAtMillis = 1000L,
                latitude = -33.9,
                longitude = 18.4,
                daily =
                    listOf(
                        DailyWeatherForecast(
                            date = today,
                            tempMinC = 14.0,
                            tempMaxC = 22.0,
                            precipitationMm = null,
                            precipitationProbabilityPercent = null,
                        ),
                    ),
            )
        assertEquals(0, WeatherAlertEvaluator.evaluate(bothNull, emptyList(), today).size)

        val probOnly =
            bothNull.copy(
                daily = listOf(bothNull.daily.single().copy(precipitationProbabilityPercent = 80)),
            )
        val probAlert = WeatherAlertEvaluator.evaluate(probOnly, emptyList(), today).single()
        assertEquals(WeatherAlertKind.RAIN_DELAY_WATERING, probAlert.kind)
        assertEquals(true, probAlert.triggerIsPercent)
        assertEquals(80.0, probAlert.triggerValue, 0.001)

        val mmOnly =
            bothNull.copy(
                daily = listOf(bothNull.daily.single().copy(precipitationMm = 8.0)),
            )
        val mmAlert = WeatherAlertEvaluator.evaluate(mmOnly, emptyList(), today).single()
        assertEquals(WeatherAlertKind.RAIN_DELAY_WATERING, mmAlert.kind)
        assertEquals(false, mmAlert.triggerIsPercent)
        assertEquals(8.0, mmAlert.triggerValue, 0.001)
    }
}
