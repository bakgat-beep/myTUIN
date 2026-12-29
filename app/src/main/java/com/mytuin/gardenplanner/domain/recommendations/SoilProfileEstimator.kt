package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.ObservationStructuredValues
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import com.mytuin.gardenplanner.domain.vocabulary.SoilTexture
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject

enum class ValueProvenance {
    MEASURED,
    ESTIMATED,
    UNKNOWN,
}

data class EvidenceRef(
    val sourceType: RecommendationEvidenceSourceType,
    val sourceId: String,
    val role: RecommendationEvidenceRole,
    val summary: String,
)

data class AssessedValue<T>(
    val value: T?,
    val provenance: ValueProvenance,
    val confidence: Confidence,
    val summary: String?,
    val sourceEvidence: List<EvidenceRef> = emptyList(),
)

data class SpaceConditionSummary(
    val space: GrowingSpace,
    val evaluatedMonth: Int,
    val currentSeason: Season,
    val soilRecordPresent: Boolean,
    val ph: AssessedValue<Double>,
    val moisturePercent: AssessedValue<Double>,
    val sunlightHours: AssessedValue<Double>,
    val lightCondition: AssessedValue<LightRequirement>,
    val temperatureC: AssessedValue<Double>,
    val drainage: AssessedValue<SoilDrainage>,
    val soilTexture: AssessedValue<SoilTexture>,
    val soilFertility: AssessedValue<FertilityRequirement> =
        AssessedValue(null, ValueProvenance.UNKNOWN, Confidence.NOT_ASSESSED, null),
    val humidityPercent: AssessedValue<Double> =
        AssessedValue(null, ValueProvenance.UNKNOWN, Confidence.NOT_ASSESSED, null),
    val frostRiskActive: Boolean,
    val hasConflict: Boolean,
    val conflictNote: String?,
    val conflictNotes: List<String> = emptyList(),
)

/**
 * Interprets measured site values separately from conservative proxy estimates
 * derived from site observations, amendments, and space types.
 * Prefers space-scoped records over area-level records, applies recency decay,
 * and flags multi-dimension evidence conflicts.
 */
class SoilProfileEstimator
    @Inject
    constructor() {
        @Suppress("LongMethod")
        fun summarize(
            space: GrowingSpace,
            measurements: List<Measurement>,
            observations: List<Observation>,
            soilRecords: List<SoilRecord>,
            hemisphere: Hemisphere,
            nowMillis: Long,
            targetMonth: Int? = null,
            activities: List<Activity> = emptyList(),
            zoneId: ZoneId = ZoneOffset.UTC,
        ): SpaceConditionSummary {
            val currentMonth = SeasonResolver.currentMonth(nowMillis, zoneId)
            val evaluatedMonth = targetMonth ?: currentMonth
            val currentSeason = SeasonResolver.resolveSeason(evaluatedMonth, hemisphere)

            val isTargetFutureOverride = targetMonth != null && targetMonth != currentMonth
            val scopedMeasurements = scopePreferredMeasurements(space, measurements, nowMillis, zoneId)
            val scopedObservations = scopePreferredObservations(space, observations)
            val scopedActivities = scopePreferredActivities(space, activities)
            val hasSoilRecord =
                soilRecords.any {
                    it.status == RecordStatus.ACTIVE &&
                        (
                            it.growingSpaceId == space.id ||
                                (it.growingSpaceId == null && space.areaId != null && it.areaId == space.areaId) ||
                                (it.growingSpaceId == null && it.areaId == null)
                        )
                }

            val unknownDouble = AssessedValue<Double>(null, ValueProvenance.UNKNOWN, Confidence.NOT_ASSESSED, null)
            val ph = latestDoubleMeasurement(scopedMeasurements, MeasurementProperty.PH, "pH", nowMillis, zoneId)
            val moisture =
                if (isTargetFutureOverride) {
                    unknownDouble
                } else {
                    latestDoubleMeasurement(scopedMeasurements, MeasurementProperty.MOISTURE, "moisture %", nowMillis, zoneId)
                }
            val sunlight =
                latestDoubleMeasurement(scopedMeasurements, MeasurementProperty.SUNLIGHT_HOURS, "sunlight hrs", nowMillis, zoneId)
            val tempCAssessed =
                if (isTargetFutureOverride) {
                    unknownDouble
                } else {
                    latestTemperatureCelsius(scopedMeasurements, nowMillis, zoneId)
                }
            val humidity =
                if (isTargetFutureOverride) {
                    unknownDouble
                } else {
                    latestDoubleMeasurement(scopedMeasurements, MeasurementProperty.HUMIDITY, "humidity %", nowMillis, zoneId)
                }
            val light = deriveLightCondition(sunlight, scopedObservations, nowMillis)
            val drainageOutcome = deriveDrainage(space, scopedMeasurements, scopedObservations, nowMillis, zoneId)
            val texture = deriveSoilTexture(scopedObservations)
            val fertility = deriveSoilFertility(scopedMeasurements, scopedObservations, scopedActivities, nowMillis, zoneId)

            val frostRisk =
                detectFrostRisk(
                    tempC = tempCAssessed.value,
                    observations = scopedObservations,
                    season = currentSeason,
                    spaceType = space.spaceType,
                    isTargetOverride = isTargetFutureOverride,
                    nowMillis = nowMillis,
                )

            val allConflicts =
                buildList {
                    drainageOutcome.conflictNote?.let(::add)
                    addAll(
                        SoilProfileInference.detectAdditionalConflicts(
                            measurements = scopedMeasurements,
                            observations = scopedObservations,
                            lightCondition = light,
                            fertility = fertility,
                            nowMillis = nowMillis,
                            zoneId = zoneId,
                            activities = scopedActivities,
                        ),
                    )
                }.distinct()

            return SpaceConditionSummary(
                space = space,
                evaluatedMonth = evaluatedMonth,
                currentSeason = currentSeason,
                soilRecordPresent = hasSoilRecord,
                ph = ph,
                moisturePercent = moisture,
                sunlightHours = sunlight,
                lightCondition = light,
                temperatureC = tempCAssessed,
                drainage = drainageOutcome.assessed,
                soilTexture = texture,
                soilFertility = fertility,
                humidityPercent = humidity,
                frostRiskActive = frostRisk,
                hasConflict = allConflicts.isNotEmpty(),
                conflictNote = allConflicts.takeIf { it.isNotEmpty() }?.joinToString(" "),
                conflictNotes = allConflicts,
            )
        }

        private fun scopePreferredActivities(
            space: GrowingSpace,
            activities: List<Activity>,
        ): List<Activity> {
            val spaceOnly = activities.filter { it.growingSpaceId == space.id && it.status == RecordStatus.ACTIVE }
            if (space.areaId == null) return spaceOnly
            val areaOnly = activities.filter { it.growingSpaceId == null && it.areaId == space.areaId && it.status == RecordStatus.ACTIVE }
            return spaceOnly + areaOnly
        }

        private fun latestDoubleMeasurement(
            measurements: List<Measurement>,
            property: MeasurementProperty,
            label: String,
            nowMillis: Long,
            zoneId: ZoneId,
        ): AssessedValue<Double> {
            val latest =
                measurements
                    .filter { it.property == property }
                    .maxWithOrNull(LATEST_MEASUREMENT_COMPARATOR)
                    ?: return AssessedValue(null, ValueProvenance.UNKNOWN, Confidence.NOT_ASSESSED, null)

            val ageDays = SoilProfileInference.daysSinceLocalDate(latest.measuredAt.date, nowMillis, zoneId)
            val decayedConfidence = SoilProfileInference.decayConfidence(latest.confidence, ageDays)
            val ageSuffix = if (ageDays > SoilProfileInference.STALE_MEASUREMENT_DAYS) " (older reading)" else ""

            return AssessedValue(
                value = latest.value,
                provenance = ValueProvenance.MEASURED,
                confidence = decayedConfidence,
                summary = "$label ${SoilProfileInference.formatDecimal(latest.value)} (measured$ageSuffix)",
                sourceEvidence =
                    listOf(
                        EvidenceRef(
                            sourceType = RecommendationEvidenceSourceType.MEASUREMENT,
                            sourceId = latest.id,
                            role = RecommendationEvidenceRole.SUPPORTS,
                            summary = "$label measured as ${SoilProfileInference.formatDecimal(latest.value)}",
                        ),
                    ),
            )
        }

        private fun latestTemperatureCelsius(
            measurements: List<Measurement>,
            nowMillis: Long,
            zoneId: ZoneId,
        ): AssessedValue<Double> {
            val latest =
                measurements
                    .filter { it.property == MeasurementProperty.TEMPERATURE }
                    .maxWithOrNull(LATEST_MEASUREMENT_COMPARATOR)
                    ?: return AssessedValue(null, ValueProvenance.UNKNOWN, Confidence.NOT_ASSESSED, null)
            val tempC =
                SoilProfileInference.toCelsiusValue(latest.value, latest) ?: return AssessedValue(
                    null,
                    ValueProvenance.UNKNOWN,
                    Confidence.NOT_ASSESSED,
                    null,
                )
            val ageDays = SoilProfileInference.daysSinceLocalDate(latest.measuredAt.date, nowMillis, zoneId)
            val decayedConfidence = SoilProfileInference.decayConfidence(latest.confidence, ageDays)
            val ageSuffix = if (ageDays > SoilProfileInference.STALE_MEASUREMENT_DAYS) " (older reading)" else ""
            val formatted = "${SoilProfileInference.formatDecimal(tempC)}°C"
            return AssessedValue(
                value = tempC,
                provenance = ValueProvenance.MEASURED,
                confidence = decayedConfidence,
                summary = "temp $formatted (measured$ageSuffix)",
                sourceEvidence =
                    listOf(
                        EvidenceRef(
                            sourceType = RecommendationEvidenceSourceType.MEASUREMENT,
                            sourceId = latest.id,
                            role = RecommendationEvidenceRole.SUPPORTS,
                            summary = "temp measured as $formatted",
                        ),
                    ),
            )
        }

        private fun deriveLightCondition(
            sunlight: AssessedValue<Double>,
            observations: List<Observation>,
            nowMillis: Long,
        ): AssessedValue<LightRequirement> {
            val hours = sunlight.value
            if (hours != null) {
                val req = SoilProfileInference.sunlightToLightRequirement(hours)
                return AssessedValue(
                    value = req,
                    provenance = ValueProvenance.MEASURED,
                    confidence = sunlight.confidence,
                    summary = "${req.id.replace('_', ' ')} (${SoilProfileInference.formatDecimal(hours)}h sunlight)",
                    sourceEvidence = sunlight.sourceEvidence,
                )
            }

            val relevantObs =
                observations
                    .filter {
                        (it.observationType in LIGHT_OBSERVATION_TYPES && !it.notes.isNullOrBlank()) ||
                            !it.structuredValues.isNullOrBlank()
                    }.sortedByDescending { it.observedAt }

            for (obs in relevantObs) {
                val inferred = SoilProfileInference.extractLightObservation(obs)
                if (inferred != null) {
                    val ageDays = SoilProfileInference.daysSinceEpochMillis(obs.observedAt, nowMillis)
                    val baseConf = if (obs.confidence == Confidence.NOT_ASSESSED) Confidence.LOW else obs.confidence
                    return AssessedValue(
                        value = inferred,
                        provenance = ValueProvenance.ESTIMATED,
                        confidence = SoilProfileInference.decayConfidence(baseConf, ageDays),
                        summary = "${inferred.id.replace('_', ' ')} (estimated from observation)",
                        sourceEvidence =
                            listOf(
                                EvidenceRef(
                                    sourceType = RecommendationEvidenceSourceType.OBSERVATION,
                                    sourceId = obs.id,
                                    role = RecommendationEvidenceRole.WEAKLY_SUPPORTS,
                                    summary = "Observation noted light conditions",
                                ),
                            ),
                    )
                }
            }
            return AssessedValue(null, ValueProvenance.UNKNOWN, Confidence.NOT_ASSESSED, null)
        }

        private data class DrainageOutcome(
            val assessed: AssessedValue<SoilDrainage>,
            val conflictNote: String?,
        )

        private fun deriveDrainage(
            space: GrowingSpace,
            measurements: List<Measurement>,
            observations: List<Observation>,
            nowMillis: Long,
            zoneId: ZoneId,
        ): DrainageOutcome {
            val drainMeasure =
                measurements
                    .filter { it.property == MeasurementProperty.DRAINAGE_TIME }
                    .maxWithOrNull(LATEST_MEASUREMENT_COMPARATOR)
            val obsMatches =
                observations
                    .sortedByDescending { it.observedAt }
                    .mapNotNull { obs -> SoilProfileInference.extractDrainageObservation(obs)?.let { obs to it } }
            return when {
                drainMeasure != null -> drainageFromMeasurement(drainMeasure, obsMatches, nowMillis, zoneId)
                obsMatches.isNotEmpty() -> drainageFromObservations(obsMatches)
                else -> DrainageOutcome(proxyDrainageForSpace(space), conflictNote = null)
            }
        }

        private fun drainageFromMeasurement(
            drainMeasure: Measurement,
            obsMatches: List<Pair<Observation, SoilDrainage>>,
            nowMillis: Long,
            zoneId: ZoneId,
        ): DrainageOutcome {
            val (minutes, level) = SoilProfileInference.drainageMinutesToLevel(drainMeasure.value, drainMeasure.unit)
            val obsConflict = obsMatches.firstOrNull { SoilProfileInference.isOppositeDrainage(level, it.second) }
            val ageDays = SoilProfileInference.daysSinceLocalDate(drainMeasure.measuredAt.date, nowMillis, zoneId)
            val conf = SoilProfileInference.decayConfidence(drainMeasure.confidence, ageDays)
            return DrainageOutcome(
                assessed =
                    AssessedValue(
                        value = level,
                        provenance = ValueProvenance.MEASURED,
                        confidence = conf,
                        summary = "${level.id.replace('_', ' ')} drainage (measured)",
                        sourceEvidence =
                            listOf(
                                EvidenceRef(
                                    sourceType = RecommendationEvidenceSourceType.MEASUREMENT,
                                    sourceId = drainMeasure.id,
                                    role = RecommendationEvidenceRole.SUPPORTS,
                                    summary = "Drainage time measured (${SoilProfileInference.formatDecimal(minutes)} min)",
                                ),
                            ),
                    ),
                conflictNote = obsConflict?.let { "Measured drainage (${level.id}) conflicts with observation (${it.second.id})." },
            )
        }

        private fun drainageFromObservations(obsMatches: List<Pair<Observation, SoilDrainage>>): DrainageOutcome {
            val latest = obsMatches.first()
            val secondOpposite = obsMatches.firstOrNull { SoilProfileInference.isOppositeDrainage(latest.second, it.second) }
            return DrainageOutcome(
                assessed =
                    AssessedValue(
                        value = latest.second,
                        provenance = ValueProvenance.ESTIMATED,
                        confidence = Confidence.LOW,
                        summary = "${latest.second.id.replace('_', ' ')} drainage (estimated from observation)",
                        sourceEvidence =
                            listOf(
                                EvidenceRef(
                                    sourceType = RecommendationEvidenceSourceType.OBSERVATION,
                                    sourceId = latest.first.id,
                                    role = RecommendationEvidenceRole.WEAKLY_SUPPORTS,
                                    summary = "Soil/water observation suggests ${latest.second.id} drainage",
                                ),
                            ),
                    ),
                conflictNote =
                    secondOpposite?.let {
                        "Conflicting drainage observations (${latest.second.id} vs ${it.second.id}); confirm with a drainage test."
                    },
            )
        }

        private fun proxyDrainageForSpace(space: GrowingSpace): AssessedValue<SoilDrainage> =
            when (space.spaceType) {
                GrowingSpaceType.RAISED_BED, GrowingSpaceType.CONTAINER, GrowingSpaceType.POT, GrowingSpaceType.PLANTER ->
                    AssessedValue(
                        value = SoilDrainage.FAST,
                        provenance = ValueProvenance.ESTIMATED,
                        confidence = Confidence.VERY_LOW,
                        summary = "Fast/well-draining (typical proxy for ${space.spaceType.id.replace('_', ' ')})",
                    )
                else -> AssessedValue<SoilDrainage>(null, ValueProvenance.UNKNOWN, Confidence.NOT_ASSESSED, null)
            }

        private fun deriveSoilTexture(observations: List<Observation>): AssessedValue<SoilTexture> {
            val obs = observations.sortedByDescending { it.observedAt }
            for (item in obs) {
                val inferred = SoilProfileInference.extractTextureObservation(item)
                if (inferred != null) {
                    return AssessedValue(
                        value = inferred,
                        provenance = ValueProvenance.ESTIMATED,
                        confidence = Confidence.LOW,
                        summary = "${inferred.id.replace('_', ' ')} (estimated from observation)",
                        sourceEvidence =
                            listOf(
                                EvidenceRef(
                                    sourceType = RecommendationEvidenceSourceType.OBSERVATION,
                                    sourceId = item.id,
                                    role = RecommendationEvidenceRole.WEAKLY_SUPPORTS,
                                    summary = "Observation mentions ${inferred.id.replace('_', ' ')} soil",
                                ),
                            ),
                    )
                }
            }
            return AssessedValue(null, ValueProvenance.UNKNOWN, Confidence.NOT_ASSESSED, null)
        }

        private fun deriveSoilFertility(
            measurements: List<Measurement>,
            observations: List<Observation>,
            activities: List<Activity>,
            nowMillis: Long,
            zoneId: ZoneId,
        ): AssessedValue<FertilityRequirement> =
            fertilityFromOrganicMatter(measurements, nowMillis, zoneId)
                ?: fertilityFromAmendment(activities, nowMillis)
                ?: fertilityFromObservations(observations)
                ?: AssessedValue(null, ValueProvenance.UNKNOWN, Confidence.NOT_ASSESSED, null)

        private fun fertilityFromOrganicMatter(
            measurements: List<Measurement>,
            nowMillis: Long,
            zoneId: ZoneId,
        ): AssessedValue<FertilityRequirement>? {
            val organicMatter =
                measurements
                    .filter { it.property == MeasurementProperty.ORGANIC_MATTER }
                    .maxWithOrNull(LATEST_MEASUREMENT_COMPARATOR)
                    ?: return null
            val level =
                when {
                    organicMatter.value >= HIGH_ORGANIC_MATTER_PERCENT -> FertilityRequirement.HIGH
                    organicMatter.value >= MODERATE_ORGANIC_MATTER_PERCENT -> FertilityRequirement.MODERATE
                    else -> FertilityRequirement.LOW
                }
            val ageDays = SoilProfileInference.daysSinceLocalDate(organicMatter.measuredAt.date, nowMillis, zoneId)
            val conf = SoilProfileInference.decayConfidence(organicMatter.confidence, ageDays)
            return AssessedValue(
                value = level,
                provenance = ValueProvenance.MEASURED,
                confidence = conf,
                summary = "${level.id.replace('_', ' ')} fertility (${SoilProfileInference.formatDecimal(organicMatter.value)}% OM)",
                sourceEvidence =
                    listOf(
                        EvidenceRef(
                            sourceType = RecommendationEvidenceSourceType.MEASUREMENT,
                            sourceId = organicMatter.id,
                            role = RecommendationEvidenceRole.SUPPORTS,
                            summary = "Organic matter measured at ${SoilProfileInference.formatDecimal(organicMatter.value)}%",
                        ),
                    ),
            )
        }

        private fun fertilityFromAmendment(
            activities: List<Activity>,
            nowMillis: Long,
        ): AssessedValue<FertilityRequirement>? {
            val recentAmendment =
                activities
                    .filter { it.activityType == ActivityType.FEEDING || it.activityType == ActivityType.SOIL_WORK }
                    .maxWithOrNull(compareBy<Activity> { it.occurredAt }.thenBy { it.createdAt })
                    ?: return null
            val ageDays = SoilProfileInference.daysSinceEpochMillis(recentAmendment.occurredAt, nowMillis)
            if (ageDays > SoilProfileInference.AMENDMENT_MODERATE_DAYS) return null

            val level =
                if (ageDays <= SoilProfileInference.AMENDMENT_FRESH_DAYS) {
                    FertilityRequirement.HIGH
                } else {
                    FertilityRequirement.MODERATE
                }
            val conf =
                if (ageDays <= SoilProfileInference.AMENDMENT_FRESH_DAYS) {
                    Confidence.MODERATE
                } else {
                    Confidence.LOW
                }
            return AssessedValue(
                value = level,
                provenance = ValueProvenance.ESTIMATED,
                confidence = conf,
                summary = "Amended (${recentAmendment.activityType.id.replace('_', ' ')})",
                sourceEvidence =
                    listOf(
                        EvidenceRef(
                            sourceType = RecommendationEvidenceSourceType.ACTIVITY,
                            sourceId = recentAmendment.id,
                            role = RecommendationEvidenceRole.SUPPORTS,
                            summary = "Recent ${recentAmendment.activityType.id.replace('_', ' ')} recorded in space",
                        ),
                    ),
            )
        }

        private fun fertilityFromObservations(observations: List<Observation>): AssessedValue<FertilityRequirement>? {
            val obsMatch =
                observations
                    .sortedByDescending { it.observedAt }
                    .firstNotNullOfOrNull { obs ->
                        SoilProfileInference.extractFertilityObservation(obs)?.let { obs to it }
                    } ?: return null
            val (obs, level) = obsMatch
            return AssessedValue(
                value = level,
                provenance = ValueProvenance.ESTIMATED,
                confidence = Confidence.LOW,
                summary = "${level.id.replace('_', ' ')} fertility (from observation)",
                sourceEvidence =
                    listOf(
                        EvidenceRef(
                            sourceType = RecommendationEvidenceSourceType.OBSERVATION,
                            sourceId = obs.id,
                            role = RecommendationEvidenceRole.WEAKLY_SUPPORTS,
                            summary = "Observation noted ${level.id.replace('_', ' ')} soil fertility",
                        ),
                    ),
            )
        }

        private fun detectFrostRisk(
            tempC: Double?,
            observations: List<Observation>,
            season: Season,
            spaceType: GrowingSpaceType,
            isTargetOverride: Boolean,
            nowMillis: Long,
        ): Boolean {
            val isProtected = spaceType == GrowingSpaceType.GREENHOUSE || spaceType == GrowingSpaceType.POLYTUNNEL
            if (isProtected) return false
            if (!isTargetOverride && tempC != null && tempC <= FROST_THRESHOLD_C) return true
            val recentFrostNote =
                !isTargetOverride &&
                    observations
                        .filter { SoilProfileInference.daysSinceEpochMillis(it.observedAt, nowMillis) <= RECENT_FROST_OBS_DAYS }
                        .sortedByDescending { it.observedAt }
                        .take(RECENT_OBS_LIMIT)
                        .any { obs ->
                            ObservationStructuredValues.fromJson(obs.structuredValues)?.frostRisk == true ||
                                SoilProfileInference.matchesAffirmativePhrase(obs.notes.orEmpty().lowercase(), "frost")
                        }
            return recentFrostNote || season == Season.WINTER
        }

        companion object {
            private const val HIGH_ORGANIC_MATTER_PERCENT = 5.0
            private const val MODERATE_ORGANIC_MATTER_PERCENT = 2.5
            private const val FROST_THRESHOLD_C = 2.0
            private const val RECENT_OBS_LIMIT = 5
            private const val RECENT_FROST_OBS_DAYS = 30L
            private const val RANK_VERY_HIGH = 5
            private const val RANK_HIGH = 4
            private const val RANK_MODERATE = 3
            private const val RANK_LOW = 2
            private const val RANK_VERY_LOW = 1
            private val LIGHT_OBSERVATION_TYPES = setOf(ObservationType.ENVIRONMENT, ObservationType.WEATHER, ObservationType.GENERAL)
            private val LATEST_MEASUREMENT_COMPARATOR: Comparator<Measurement> =
                compareBy<Measurement> { it.measuredAt.date }
                    .thenBy { confidenceRank(it.confidence) }
                    .thenBy { it.createdAt }

            internal fun scopePreferredMeasurements(
                space: GrowingSpace,
                measurements: List<Measurement>,
                nowMillis: Long,
                zoneId: ZoneId,
                includeGardenFallback: Boolean = false,
            ): List<Measurement> {
                val spaceOnly = measurements.filter { it.growingSpaceId == space.id }
                val areaOnly =
                    if (space.areaId != null) {
                        measurements.filter { it.growingSpaceId == null && it.areaId == space.areaId }
                    } else {
                        emptyList()
                    }
                val spaceByProp = spaceOnly.groupBy { it.property }
                val areaKeep =
                    areaOnly.filter { areaReading ->
                        val spaceReadings = spaceByProp[areaReading.property]
                        if (spaceReadings.isNullOrEmpty()) {
                            true
                        } else {
                            val newestSpace = spaceReadings.maxWithOrNull(LATEST_MEASUREMENT_COMPARATOR)
                            val spaceAge =
                                newestSpace?.let { SoilProfileInference.daysSinceLocalDate(it.measuredAt.date, nowMillis, zoneId) }
                                    ?: Long.MAX_VALUE
                            val areaAge = SoilProfileInference.daysSinceLocalDate(areaReading.measuredAt.date, nowMillis, zoneId)
                            spaceAge > SoilProfileInference.VERY_STALE_MEASUREMENT_DAYS && areaAge < spaceAge
                        }
                    }
                val shadowedSpaceProps = areaKeep.mapTo(HashSet()) { it.property }
                val scoped = spaceOnly.filter { it.property !in shadowedSpaceProps } + areaKeep
                if (!includeGardenFallback) return scoped
                val coveredProps = scoped.mapTo(HashSet()) { it.property }
                val gardenOnly =
                    measurements.filter {
                        it.growingSpaceId == null && it.areaId == null && it.property !in coveredProps
                    }
                return scoped + gardenOnly
            }

            internal fun scopePreferredObservations(
                space: GrowingSpace,
                observations: List<Observation>,
                includeGardenFallback: Boolean = false,
            ): List<Observation> {
                val spaceOnly = observations.filter { it.growingSpaceId == space.id }
                val areaOnly =
                    if (space.areaId != null) {
                        observations.filter { it.growingSpaceId == null && it.areaId == space.areaId }
                    } else {
                        emptyList()
                    }
                val gardenOnly =
                    if (includeGardenFallback && spaceOnly.isEmpty() && areaOnly.isEmpty()) {
                        observations.filter { it.growingSpaceId == null && it.areaId == null }
                    } else {
                        emptyList()
                    }
                return spaceOnly + areaOnly + gardenOnly
            }

            private fun confidenceRank(confidence: Confidence): Int =
                when (confidence) {
                    Confidence.VERY_HIGH -> RANK_VERY_HIGH
                    Confidence.HIGH -> RANK_HIGH
                    Confidence.MODERATE -> RANK_MODERATE
                    Confidence.LOW -> RANK_LOW
                    Confidence.VERY_LOW -> RANK_VERY_LOW
                    Confidence.NOT_ASSESSED -> 0
                }
        }
    }
