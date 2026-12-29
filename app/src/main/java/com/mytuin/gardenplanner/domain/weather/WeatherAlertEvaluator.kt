package com.mytuin.gardenplanner.domain.weather

import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.weather.WeatherSnapshot
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import java.time.LocalDate

enum class WeatherAlertKind {
    FROST_RISK,
    HEATWAVE_RISK,
    RAIN_DELAY_WATERING,
}

data class WeatherAlert(
    val kind: WeatherAlertKind,
    val targetDate: LocalDate,
    val triggerValue: Double,
    val affectedCropCount: Int,
    val triggerIsPercent: Boolean = false,
)

object WeatherAlertEvaluator {
    private const val FROST_THRESHOLD_C = 2.0
    private const val HEAT_THRESHOLD_C = 35.0
    private const val RAIN_MM_THRESHOLD = 5.0
    private const val MIN_DISPLAY_MM = 0.5
    private const val RAIN_PROB_THRESHOLD = 70
    private const val LOOKAHEAD_DAYS = 3

    fun evaluate(
        snapshot: WeatherSnapshot,
        activePlants: List<Plant>,
        today: LocalDate = LocalDate.now(),
    ): List<WeatherAlert> {
        val alerts = mutableListOf<WeatherAlert>()
        val nearTerm =
            snapshot.daily
                .filter { !it.date.isBefore(today) }
                .sortedBy { it.date }
                .take(LOOKAHEAD_DAYS)
        if (nearTerm.isEmpty()) return emptyList()

        val frostSensitiveCount =
            activePlants.count {
                it.frostSensitivity == FrostSensitivity.VERY_SENSITIVE ||
                    it.frostSensitivity == FrostSensitivity.SENSITIVE ||
                    it.frostSensitivity == FrostSensitivity.MODERATELY_SENSITIVE
            }
        val heatSensitiveCount =
            activePlants.count {
                it.heatTolerance == HeatTolerance.VERY_SENSITIVE ||
                    it.heatTolerance == HeatTolerance.SENSITIVE
            }

        nearTerm.firstOrNull { it.tempMinC <= FROST_THRESHOLD_C }?.let { coldDay ->
            alerts +=
                WeatherAlert(
                    kind = WeatherAlertKind.FROST_RISK,
                    targetDate = coldDay.date,
                    triggerValue = coldDay.tempMinC,
                    affectedCropCount = frostSensitiveCount,
                )
        }
        nearTerm.firstOrNull { it.tempMaxC >= HEAT_THRESHOLD_C }?.let { hotDay ->
            alerts +=
                WeatherAlert(
                    kind = WeatherAlertKind.HEATWAVE_RISK,
                    targetDate = hotDay.date,
                    triggerValue = hotDay.tempMaxC,
                    affectedCropCount = heatSensitiveCount,
                )
        }
        nearTerm.firstOrNull { it.date == today }?.let { todayForecast ->
            val hasMeasurableRain = todayForecast.precipitationMm >= RAIN_MM_THRESHOLD
            val hasHighProbability = todayForecast.precipitationProbabilityPercent >= RAIN_PROB_THRESHOLD
            if (hasMeasurableRain || hasHighProbability) {
                val usePercent = todayForecast.precipitationMm < MIN_DISPLAY_MM
                alerts +=
                    WeatherAlert(
                        kind = WeatherAlertKind.RAIN_DELAY_WATERING,
                        targetDate = todayForecast.date,
                        triggerValue =
                            if (usePercent) {
                                todayForecast.precipitationProbabilityPercent.toDouble()
                            } else {
                                todayForecast.precipitationMm
                            },
                        affectedCropCount = 0,
                        triggerIsPercent = usePercent,
                    )
            }
        }
        return alerts
    }
}
