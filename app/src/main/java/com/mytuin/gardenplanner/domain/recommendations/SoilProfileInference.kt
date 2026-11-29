package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.ObservationStructuredValues
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import com.mytuin.gardenplanner.domain.vocabulary.SoilTexture
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Locale

internal object SoilProfileInference {
    const val MILLIS_PER_DAY = 86_400_000L
    const val STALE_MEASUREMENT_DAYS = 180L
    const val VERY_STALE_MEASUREMENT_DAYS = 365L
    const val AMENDMENT_FRESH_DAYS = 90L
    const val AMENDMENT_MODERATE_DAYS = 270L
    private const val FULL_SUN_HOURS = 6.0
    private const val PARTIAL_SHADE_HOURS = 3.0
    private const val MINUTES_PER_HOUR = 60.0
    private const val VERY_FAST_DRAIN_MIN = 15.0
    private const val FAST_DRAIN_MIN = 45.0
    private const val MODERATE_DRAIN_MAX_MIN = 180.0
    private const val SLOW_DRAIN_MAX_MIN = 360.0
    private const val FAHRENHEIT_OFFSET = 32.0
    private const val FAHRENHEIT_SCALE = 5.0 / 9.0
    private const val PH_CONFLICT_DELTA = 1.0
    private const val DRY_MOISTURE_THRESHOLD = 25.0
    private const val WET_MOISTURE_THRESHOLD = 80.0
    private const val CONFLICT_WINDOW_DAYS = 90L

    private val LIGHT_OBSERVATION_TYPES = setOf(ObservationType.ENVIRONMENT, ObservationType.WEATHER, ObservationType.GENERAL)

    fun daysSinceLocalDate(
        date: LocalDate,
        nowMillis: Long,
        zoneId: ZoneId = ZoneOffset.UTC,
    ): Long {
        val nowDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        return ChronoUnit.DAYS.between(date, nowDate).coerceAtLeast(0L)
    }

    fun daysSinceEpochMillis(
        timestampMillis: Long,
        nowMillis: Long,
    ): Long = ((nowMillis - timestampMillis) / MILLIS_PER_DAY).coerceAtLeast(0L)

    fun decayConfidence(
        base: Confidence,
        ageDays: Long,
    ): Confidence {
        val effective = if (base == Confidence.NOT_ASSESSED) Confidence.HIGH else base
        return when {
            ageDays > VERY_STALE_MEASUREMENT_DAYS -> Confidence.LOW
            ageDays > STALE_MEASUREMENT_DAYS ->
                when (effective) {
                    Confidence.HIGH -> Confidence.MODERATE
                    Confidence.MODERATE -> Confidence.LOW
                    else -> effective
                }
            else -> effective
        }
    }

    fun toCelsiusValue(
        rawValue: Double?,
        measurement: Measurement?,
    ): Double? {
        if (rawValue == null) return null
        return if (measurement?.unit == QuantityUnit.FAHRENHEIT) {
            (rawValue - FAHRENHEIT_OFFSET) * FAHRENHEIT_SCALE
        } else {
            rawValue
        }
    }

    fun sunlightToLightRequirement(hours: Double): LightRequirement =
        when {
            hours >= FULL_SUN_HOURS -> LightRequirement.FULL_SUN
            hours >= PARTIAL_SHADE_HOURS -> LightRequirement.PARTIAL_SHADE
            else -> LightRequirement.FULL_SHADE
        }

    fun drainageMinutesToLevel(
        value: Double,
        unit: QuantityUnit?,
    ): Pair<Double, SoilDrainage> {
        val minutes = if (unit == QuantityUnit.HOUR) value * MINUTES_PER_HOUR else value
        val level =
            when {
                minutes < VERY_FAST_DRAIN_MIN -> SoilDrainage.VERY_FAST
                minutes < FAST_DRAIN_MIN -> SoilDrainage.FAST
                minutes <= MODERATE_DRAIN_MAX_MIN -> SoilDrainage.MODERATE
                minutes <= SLOW_DRAIN_MAX_MIN -> SoilDrainage.SLOW
                else -> SoilDrainage.VERY_SLOW
            }
        return minutes to level
    }

    fun extractLightObservation(obs: Observation): LightRequirement? {
        val structured = ObservationStructuredValues.fromJson(obs.structuredValues)?.lightCondition
        if (structured != null) return structured
        if (obs.observationType !in LIGHT_OBSERVATION_TYPES && obs.notes.isNullOrBlank()) return null
        return inferLightFromText(obs.notes.orEmpty().lowercase())
    }

    fun extractDrainageObservation(obs: Observation): SoilDrainage? =
        ObservationStructuredValues.fromJson(obs.structuredValues)?.soilDrainage
            ?: inferDrainageFromText(obs.notes.orEmpty().lowercase())

    fun extractTextureObservation(obs: Observation): SoilTexture? =
        ObservationStructuredValues.fromJson(obs.structuredValues)?.soilTexture
            ?: inferTextureFromText(obs.notes.orEmpty().lowercase())

    fun extractFertilityObservation(obs: Observation): FertilityRequirement? =
        ObservationStructuredValues.fromJson(obs.structuredValues)?.soilFertility
            ?: inferFertilityFromText(obs.notes.orEmpty().lowercase())

    fun detectAdditionalConflicts(
        measurements: List<Measurement>,
        observations: List<Observation>,
        lightCondition: AssessedValue<LightRequirement>,
        fertility: AssessedValue<FertilityRequirement>,
        nowMillis: Long,
        zoneId: ZoneId = ZoneOffset.UTC,
    ): List<String> {
        val conflicts = mutableListOf<String>()
        detectPhConflict(measurements, nowMillis, zoneId)?.let(conflicts::add)
        detectLightConflict(observations, lightCondition)?.let(conflicts::add)
        detectMoistureConflict(measurements, nowMillis, zoneId)?.let(conflicts::add)
        detectFertilityConflict(observations, fertility)?.let(conflicts::add)
        return conflicts
    }

    private fun detectPhConflict(
        measurements: List<Measurement>,
        nowMillis: Long,
        zoneId: ZoneId,
    ): String? {
        val recentPh =
            measurements
                .filter {
                    it.property == MeasurementProperty.PH &&
                        daysSinceLocalDate(it.measuredAt.date, nowMillis, zoneId) <= CONFLICT_WINDOW_DAYS
                }.sortedByDescending { it.measuredAt.date.toEpochDay() }
        if (recentPh.size < 2) return null
        val minVal = recentPh.minOf { it.value }
        val maxVal = recentPh.maxOf { it.value }
        return if (maxVal - minVal >= PH_CONFLICT_DELTA) {
            "Conflicting recent pH readings (${formatDecimal(minVal)} vs ${formatDecimal(maxVal)}); confirm with a fresh test."
        } else {
            null
        }
    }

    private fun detectLightConflict(
        observations: List<Observation>,
        lightCondition: AssessedValue<LightRequirement>,
    ): String? {
        val primary = lightCondition.value ?: return null
        val obsLights = observations.mapNotNull(::extractLightObservation)
        val hasOpposite =
            obsLights.any {
                (primary == LightRequirement.FULL_SUN && it == LightRequirement.FULL_SHADE) ||
                    (primary == LightRequirement.FULL_SHADE && it == LightRequirement.FULL_SUN)
            }
        return if (hasOpposite) {
            "Conflicting sunlight evidence between sun and shade records; verify bed exposure."
        } else {
            null
        }
    }

    private fun detectMoistureConflict(
        measurements: List<Measurement>,
        nowMillis: Long,
        zoneId: ZoneId,
    ): String? {
        val recentMoisture =
            measurements.filter {
                it.property == MeasurementProperty.MOISTURE &&
                    daysSinceLocalDate(it.measuredAt.date, nowMillis, zoneId) <= CONFLICT_WINDOW_DAYS
            }
        val hasDry = recentMoisture.any { it.value < DRY_MOISTURE_THRESHOLD }
        val hasWet = recentMoisture.any { it.value > WET_MOISTURE_THRESHOLD }
        return if (hasDry && hasWet) {
            "Moisture measurements swing between very dry and saturated."
        } else {
            null
        }
    }

    private fun detectFertilityConflict(
        observations: List<Observation>,
        fertility: AssessedValue<FertilityRequirement>,
    ): String? {
        val primary = fertility.value ?: return null
        val obsFert = observations.mapNotNull(::extractFertilityObservation)
        val lowLevels = setOf(FertilityRequirement.LOW, FertilityRequirement.VERY_LOW)
        val highLevels = setOf(FertilityRequirement.HIGH, FertilityRequirement.VERY_HIGH)
        val hasOpposite =
            obsFert.any {
                (primary in highLevels && it in lowLevels) ||
                    (primary in lowLevels && it in highLevels)
            }
        return if (hasOpposite) {
            "Soil fertility records conflict between rich and depleted readings."
        } else {
            null
        }
    }

    private fun inferLightFromText(text: String): LightRequirement? =
        when {
            "full sun" in text || "all day sun" in text || "sunny" in text -> LightRequirement.FULL_SUN
            "partial shade" in text || "part shade" in text || "filtered sun" in text -> LightRequirement.PARTIAL_SHADE
            "full shade" in text || "heavy shade" in text || "deep shade" in text -> LightRequirement.FULL_SHADE
            "shade" in text -> LightRequirement.PARTIAL_SHADE
            else -> null
        }

    private fun inferDrainageFromText(text: String): SoilDrainage? =
        when {
            "standing water" in text || "water pools" in text || "waterlogged" in text || "boggy" in text -> SoilDrainage.VERY_SLOW
            "soggy" in text || "slow drain" in text || "holds water" in text -> SoilDrainage.SLOW
            "fast drain" in text || "drains fast" in text || "well drained" in text || "well-drained" in text -> SoilDrainage.FAST
            else -> null
        }

    fun isOppositeDrainage(
        a: SoilDrainage,
        b: SoilDrainage,
    ): Boolean {
        val slowSet = setOf(SoilDrainage.SLOW, SoilDrainage.VERY_SLOW)
        val fastSet = setOf(SoilDrainage.FAST, SoilDrainage.VERY_FAST)
        return (a in slowSet && b in fastSet) || (a in fastSet && b in slowSet)
    }

    private fun inferTextureFromText(text: String): SoilTexture? =
        when {
            "sandy loam" in text -> SoilTexture.SANDY_LOAM
            "clay loam" in text -> SoilTexture.CLAY_LOAM
            "silt loam" in text -> SoilTexture.SILT_LOAM
            "loam" in text -> SoilTexture.LOAM
            "clay" in text -> SoilTexture.CLAY
            "sandy" in text || "sand" in text -> SoilTexture.SAND
            "silt" in text -> SoilTexture.SILT
            else -> null
        }

    private fun inferFertilityFromText(text: String): FertilityRequirement? =
        when {
            "compost" in text || "manure" in text || "humus" in text || "rich soil" in text || "fertile" in text ->
                FertilityRequirement.HIGH
            "depleted" in text || "poor soil" in text || "exhausted" in text || "nutrient poor" in text ->
                FertilityRequirement.LOW
            else -> null
        }

    fun formatDecimal(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)
}
