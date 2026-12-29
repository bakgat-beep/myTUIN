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
import java.util.concurrent.ConcurrentHashMap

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
    private const val PH_CONFLICT_WINDOW_DAYS = 30L
    private const val DRY_MOISTURE_THRESHOLD = 25.0
    private const val WET_MOISTURE_THRESHOLD = 80.0
    private const val CONFLICT_WINDOW_DAYS = 90L
    private const val PHRASE_LOOKBEHIND_CHARS = 20
    private const val PHRASE_LOOKAHEAD_CHARS = 10

    private val PHRASE_REGEX_CACHE = ConcurrentHashMap<String, Regex>()
    private val FERTILITY_DEFICIT_REGEX = Regex("(?<![a-z])(needs?|add|apply|lacks?)\\s+(compost|manure)")
    private val SLOW_DRAINAGE = setOf(SoilDrainage.SLOW, SoilDrainage.VERY_SLOW)
    private val FAST_DRAINAGE = setOf(SoilDrainage.FAST, SoilDrainage.VERY_FAST)
    private val LIGHT_OBSERVATION_TYPES = setOf(ObservationType.ENVIRONMENT, ObservationType.WEATHER, ObservationType.GENERAL)
    private val SPECIFIC_LIGHTS =
        setOf(LightRequirement.FULL_SUN, LightRequirement.PARTIAL_SHADE, LightRequirement.FULL_SHADE)
    private val NEGATION_PREFIXES = listOf("no ", "not ", "without ", "free of ", "free ", "non-", "non ")
    private val DEFICIT_PREFIXES = listOf("needs ", "need ", "add ", "apply ", "lacks ", "lack ", "low ", "missing ")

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
        activities: List<com.mytuin.gardenplanner.domain.model.garden.Activity> = emptyList(),
    ): List<String> {
        val conflicts = mutableListOf<String>()
        detectPhConflict(measurements, activities, nowMillis, zoneId)?.let(conflicts::add)
        detectLightConflict(observations, lightCondition)?.let(conflicts::add)
        detectMoistureConflict(measurements, activities, nowMillis, zoneId)?.let(conflicts::add)
        detectFertilityConflict(observations, fertility)?.let(conflicts::add)
        return conflicts
    }

    private fun detectPhConflict(
        measurements: List<Measurement>,
        activities: List<com.mytuin.gardenplanner.domain.model.garden.Activity>,
        nowMillis: Long,
        zoneId: ZoneId,
    ): String? {
        val recentPh =
            measurements
                .filter {
                    it.property == MeasurementProperty.PH &&
                        daysSinceLocalDate(it.measuredAt.date, nowMillis, zoneId) <= PH_CONFLICT_WINDOW_DAYS
                }.sortedBy { it.measuredAt.date.toEpochDay() }
        if (recentPh.size < 2) return null
        val earliestDate = recentPh.first().measuredAt.date
        val latestDate = recentPh.last().measuredAt.date
        val amendedBetween =
            activities.any { act ->
                val actDate = Instant.ofEpochMilli(act.occurredAt).atZone(zoneId).toLocalDate()
                (
                    act.activityType == com.mytuin.gardenplanner.domain.vocabulary.ActivityType.SOIL_WORK ||
                        act.activityType == com.mytuin.gardenplanner.domain.vocabulary.ActivityType.FEEDING
                ) &&
                    !actDate.isBefore(earliestDate) &&
                    !actDate.isAfter(latestDate)
            }
        if (amendedBetween) return null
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
        if (primary !in SPECIFIC_LIGHTS) return null
        val obsLights = observations.mapNotNull(::extractLightObservation)
        val hasConflict = obsLights.any { it in SPECIFIC_LIGHTS && it != primary }
        return if (hasConflict) {
            "Conflicting sunlight evidence across bed records; verify bed exposure."
        } else {
            null
        }
    }

    private fun detectMoistureConflict(
        measurements: List<Measurement>,
        activities: List<com.mytuin.gardenplanner.domain.model.garden.Activity>,
        nowMillis: Long,
        zoneId: ZoneId,
    ): String? {
        val recentMoisture =
            measurements
                .filter {
                    it.property == MeasurementProperty.MOISTURE &&
                        daysSinceLocalDate(it.measuredAt.date, nowMillis, zoneId) <= CONFLICT_WINDOW_DAYS
                }.sortedBy { it.measuredAt.date.toEpochDay() }
        val dry = recentMoisture.firstOrNull { it.value < DRY_MOISTURE_THRESHOLD }
        val wet = recentMoisture.lastOrNull { it.value > WET_MOISTURE_THRESHOLD }
        if (dry == null || wet == null) return null
        val start = minOf(dry.measuredAt.date, wet.measuredAt.date)
        val end = maxOf(dry.measuredAt.date, wet.measuredAt.date)
        val wateredBetween =
            activities.any { act ->
                val actDate = Instant.ofEpochMilli(act.occurredAt).atZone(zoneId).toLocalDate()
                act.activityType == com.mytuin.gardenplanner.domain.vocabulary.ActivityType.WATERING &&
                    !actDate.isBefore(start) &&
                    !actDate.isAfter(end)
            }
        return if (!wateredBetween) {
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

    fun matchesAffirmativePhrase(
        text: String,
        phrase: String,
        rejectDeficit: Boolean = false,
    ): Boolean {
        val pattern =
            PHRASE_REGEX_CACHE.getOrPut(phrase) {
                Regex("(?<![a-z0-9])${Regex.escape(phrase)}(?![a-z0-9])")
            }
        return pattern.findAll(text).any { match ->
            val before = text.substring(0, match.range.first).trimEnd().takeLast(PHRASE_LOOKBEHIND_CHARS)
            val after = text.substring((match.range.last + 1).coerceAtMost(text.length)).take(PHRASE_LOOKAHEAD_CHARS)
            val negatedBefore = NEGATION_PREFIXES.any { prefix -> endsWithPrefixWord(before, prefix.trimEnd()) }
            val negatedAfter = after.startsWith("-free") || after.startsWith(" free")
            val deficitBefore = rejectDeficit && DEFICIT_PREFIXES.any { prefix -> endsWithPrefixWord(before, prefix.trimEnd()) }
            !negatedBefore && !negatedAfter && !deficitBefore
        }
    }

    private fun endsWithPrefixWord(
        before: String,
        prefix: String,
    ): Boolean {
        if (!before.endsWith(prefix)) return false
        val startIndex = before.length - prefix.length
        return startIndex == 0 || !before[startIndex - 1].isLetterOrDigit()
    }

    private fun inferLightFromText(text: String): LightRequirement? =
        when {
            matchesAffirmativePhrase(text, "full sun") ||
                matchesAffirmativePhrase(text, "all day sun") ||
                matchesAffirmativePhrase(text, "sunny") -> LightRequirement.FULL_SUN
            matchesAffirmativePhrase(text, "partial shade") ||
                matchesAffirmativePhrase(text, "part shade") ||
                matchesAffirmativePhrase(text, "filtered sun") -> LightRequirement.PARTIAL_SHADE
            matchesAffirmativePhrase(text, "full shade") ||
                matchesAffirmativePhrase(text, "heavy shade") ||
                matchesAffirmativePhrase(text, "deep shade") -> LightRequirement.FULL_SHADE
            matchesAffirmativePhrase(text, "shade") -> LightRequirement.PARTIAL_SHADE
            else -> null
        }

    private fun inferDrainageFromText(text: String): SoilDrainage? =
        when {
            matchesAffirmativePhrase(text, "standing water") ||
                matchesAffirmativePhrase(text, "water pools") ||
                matchesAffirmativePhrase(text, "waterlogged") ||
                matchesAffirmativePhrase(text, "boggy") -> SoilDrainage.VERY_SLOW
            matchesAffirmativePhrase(text, "soggy") ||
                matchesAffirmativePhrase(text, "slow drain") ||
                matchesAffirmativePhrase(text, "holds water") -> SoilDrainage.SLOW
            matchesAffirmativePhrase(text, "fast drain") ||
                matchesAffirmativePhrase(text, "drains fast") ||
                matchesAffirmativePhrase(text, "well drained") ||
                matchesAffirmativePhrase(text, "well-drained") -> SoilDrainage.FAST
            else -> null
        }

    fun isOppositeDrainage(
        a: SoilDrainage,
        b: SoilDrainage,
    ): Boolean = (a in SLOW_DRAINAGE && b in FAST_DRAINAGE) || (a in FAST_DRAINAGE && b in SLOW_DRAINAGE)

    private fun inferTextureFromText(text: String): SoilTexture? =
        when {
            "sandy loam" in text -> SoilTexture.SANDY_LOAM
            "clay loam" in text -> SoilTexture.CLAY_LOAM
            "silt loam" in text -> SoilTexture.SILT_LOAM
            "loam" in text -> SoilTexture.LOAM
            "clay" in text -> SoilTexture.CLAY
            "sandy" in text || matchesAffirmativePhrase(text, "sand") -> SoilTexture.SAND
            "silt" in text -> SoilTexture.SILT
            else -> null
        }

    private fun inferFertilityFromText(text: String): FertilityRequirement? =
        when {
            matchesAffirmativePhrase(text, "compost", rejectDeficit = true) ||
                matchesAffirmativePhrase(text, "manure", rejectDeficit = true) ||
                matchesAffirmativePhrase(text, "humus", rejectDeficit = true) ||
                matchesAffirmativePhrase(text, "rich soil", rejectDeficit = true) ||
                matchesAffirmativePhrase(text, "fertile", rejectDeficit = true) ->
                FertilityRequirement.HIGH
            matchesAffirmativePhrase(text, "depleted") ||
                matchesAffirmativePhrase(text, "poor soil") ||
                matchesAffirmativePhrase(text, "exhausted") ||
                matchesAffirmativePhrase(text, "nutrient poor") ||
                FERTILITY_DEFICIT_REGEX.containsMatchIn(text) ->
                FertilityRequirement.LOW
            else -> null
        }

    fun formatDecimal(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)
}
