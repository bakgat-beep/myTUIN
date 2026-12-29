package com.mytuin.gardenplanner.domain.model.weather

import java.time.LocalDate

data class DailyWeatherForecast(
    val date: LocalDate,
    val tempMinC: Double,
    val tempMaxC: Double,
    val precipitationMm: Double?,
    val precipitationProbabilityPercent: Int?,
    val soilTempC: Double? = null,
    val soilMoistureFraction: Double? = null,
)

data class WeatherSnapshot(
    val gardenId: String,
    val fetchedAtMillis: Long,
    val latitude: Double,
    val longitude: Double,
    val daily: List<DailyWeatherForecast>,
    val attribution: String = "Weather data by Open-Meteo.com",
)
