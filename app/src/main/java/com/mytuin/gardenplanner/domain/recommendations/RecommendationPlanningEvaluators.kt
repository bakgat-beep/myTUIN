package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.plant.ResolvedCultivarTraits
import com.mytuin.gardenplanner.domain.rules.AdaptedTemporalWindow
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Suppress("TooManyFunctions")
internal object RecommendationPlanningEvaluators {
    private const val WEIGHT_LOW = 0.5
    private const val WEIGHT_MEDIUM = 1.0
    private const val WEIGHT_HIGH = 1.5
    private const val WEIGHT_CRITICAL = 2.0
    private const val PROTECTED_MONTH_GRACE = 2
    private const val TEMP_MARGINAL_TOLERANCE_C = 3.0
    private const val FAHRENHEIT_OFFSET = 32.0
    private const val FAHRENHEIT_SCALE = 5.0 / 9.0
    private const val RECENT_ROTATION_DAYS = 365.0
    private const val MODERATE_ROTATION_DAYS = 365.0 * 3.0
    private const val DAYS_PER_YEAR = 365.25

    private val FROST_TENDER_LEVELS = setOf(FrostSensitivity.VERY_SENSITIVE, FrostSensitivity.SENSITIVE)
    private val PROTECTED_SPACE_TYPES = setOf(GrowingSpaceType.GREENHOUSE, GrowingSpaceType.POLYTUNNEL)
    private val PAST_LIFECYCLES =
        setOf(
            PlantInstanceLifecycle.HARVESTED,
            PlantInstanceLifecycle.REMOVED,
            PlantInstanceLifecycle.COMPLETED,
            PlantInstanceLifecycle.FAILED,
        )
    private val PLANTING_FACT_KINDS =
        setOf(
            PlantTemporalFactKind.PLANTING_PERIOD,
            PlantTemporalFactKind.SOWING_PERIOD,
            PlantTemporalFactKind.TRANSPLANTING_PERIOD,
        )

    data class TimingOutcome(
        val windowNote: String?,
        val timingDistance: Int?,
    )

    private data class CandidateTimingWindow(
        val kind: PlantTemporalFactKind,
        val adapted: AdaptedTemporalWindow,
        val startMonth: Int,
        val endMonth: Int,
        val inWindow: Boolean,
        val distance: Int,
    )

    fun evaluateTimingFactor(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
    ): TimingOutcome {
        val temporalFacts = bundle.temporalFacts.filter { it.factKind in PLANTING_FACT_KINDS }
        if (temporalFacts.isEmpty()) return TimingOutcome(null, null)

        val candidates =
            temporalFacts.mapNotNull { fact ->
                val adapted = SeasonResolver.adaptWindow(fact, context.garden.hemisphere)
                val start = adapted.startMonth ?: return@mapNotNull null
                val end = adapted.endMonth ?: return@mapNotNull null
                val inWindow = SeasonResolver.isMonthInWindow(condition.evaluatedMonth, start, end)
                val distance = SeasonResolver.monthDistanceToWindow(condition.evaluatedMonth, start, end)
                CandidateTimingWindow(fact.factKind, adapted, start, end, inWindow, distance)
            }
        if (candidates.isEmpty()) {
            val fallbackNote = SeasonResolver.adaptWindow(temporalFacts.first(), context.garden.hemisphere).adaptationSummary
            return TimingOutcome(fallbackNote, null)
        }

        val best = candidates.minWith(compareBy<CandidateTimingWindow>({ if (it.inWindow) 0 else 1 }, { it.distance }))
        val isProtected = condition.space.spaceType in PROTECTED_SPACE_TYPES
        val timingResult = resolveTimingResult(best, isProtected)
        val allWindowsLabel = candidates.joinToString(", ") { SeasonResolver.monthRangeLabel(it.startMonth, it.endMonth) }.distinctLabel()
        factors.add(buildTimingFactor(best, timingResult, allWindowsLabel))
        return TimingOutcome(best.adapted.adaptationSummary ?: "Windows: $allWindowsLabel", best.distance)
    }

    private fun resolveTimingResult(
        best: CandidateTimingWindow,
        isProtected: Boolean,
    ): RecommendationFactorResult =
        when {
            best.inWindow -> RecommendationFactorResult.EXCELLENT
            best.distance <= 1 -> RecommendationFactorResult.MARGINAL
            isProtected && best.distance <= PROTECTED_MONTH_GRACE -> RecommendationFactorResult.MARGINAL
            else -> RecommendationFactorResult.POOR
        }

    private fun buildTimingFactor(
        best: CandidateTimingWindow,
        timingResult: RecommendationFactorResult,
        allWindowsLabel: String,
    ): EvaluatedFactor {
        val bestLabel = SeasonResolver.monthRangeLabel(best.startMonth, best.endMonth)
        val summary =
            if (best.inWindow) {
                "In ${RecommendationSiteEvaluators.label(best.kind.id)} window ($bestLabel)"
            } else {
                "Outside window ($allWindowsLabel)"
            }
        val reasonType =
            if (timingResult == RecommendationFactorResult.EXCELLENT) {
                RecommendationReasonType.TIMING_MATCH
            } else {
                RecommendationReasonType.TIMING_CONSTRAINT
            }
        return EvaluatedFactor(
            dimension = SuitabilityDimension.TIMING,
            result = timingResult,
            confidence = Confidence.HIGH,
            weight = WEIGHT_HIGH,
            reasonType = reasonType,
            shortSummary = summary,
            detailExplanation = best.adapted.adaptationSummary ?: "Recommended window(s): $allWindowsLabel.",
            ruleId = RecommendationRuleRegistry.RULE_SEASONAL_TIMING,
        )
    }

    private fun String.distinctLabel(): String =
        split(", ")
            .distinct()
            .joinToString(", ")

    fun evaluateTemperatureFactor(
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        resolvedTraits: ResolvedCultivarTraits?,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val isProtected = condition.space.spaceType in PROTECTED_SPACE_TYPES
        val frostSensitivity = resolvedTraits?.frostSensitivity?.value ?: bundle.plant.frostSensitivity
        val frostOverridden = resolvedTraits?.frostSensitivity?.isOverridden == true
        val isFrostTender = frostSensitivity in FROST_TENDER_LEVELS
        when {
            condition.frostRiskActive && isFrostTender ->
                addFrostFactor(bundle, frostSensitivity, frostOverridden, condition, factors, conditions)
            bundle.plant.temperatureClass == TemperatureClass.COOL_SEASON && condition.currentSeason == Season.SUMMER ->
                factors.add(
                    EvaluatedFactor(
                        dimension = SuitabilityDimension.TEMPERATURE,
                        result = RecommendationFactorResult.MARGINAL,
                        confidence = Confidence.MODERATE,
                        weight = WEIGHT_MEDIUM,
                        reasonType = RecommendationReasonType.TEMPERATURE_CONSTRAINT,
                        shortSummary = "Summer heat stress risk (bolting)",
                        detailExplanation = "Cool-season crop may bolt in summer warmth; provide shade or wait for cooler weather.",
                        ruleId = RecommendationRuleRegistry.RULE_HEAT_TOLERANCE,
                    ),
                )
            bundle.plant.temperatureClass != null ->
                factors.add(
                    EvaluatedFactor(
                        dimension = SuitabilityDimension.TEMPERATURE,
                        result = RecommendationFactorResult.GOOD,
                        confidence = Confidence.MODERATE,
                        weight = WEIGHT_MEDIUM,
                        reasonType = RecommendationReasonType.TEMPERATURE_MATCH,
                        shortSummary = "Matches ${RecommendationSiteEvaluators.label(condition.currentSeason.id)} climate",
                        detailExplanation =
                            "${RecommendationSiteEvaluators.label(bundle.plant.temperatureClass.id)} crop aligns with " +
                                "${RecommendationSiteEvaluators.label(condition.currentSeason.id)} season.",
                        ruleId = RecommendationRuleRegistry.RULE_TEMPERATURE_RANGE,
                    ),
                )
        }
        evaluateTemperatureBounds(bundle, condition, isProtected, factors, conditions)
    }

    private fun addFrostFactor(
        bundle: PlantKnowledgeBundle,
        frostSensitivity: FrostSensitivity?,
        cultivarSpecific: Boolean,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val sensitivityLabel = RecommendationSiteEvaluators.label(frostSensitivity?.id ?: "tender")
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.FROST,
                result = RecommendationFactorResult.POOR,
                confidence = Confidence.HIGH,
                weight = WEIGHT_CRITICAL,
                reasonType = RecommendationReasonType.TEMPERATURE_CONSTRAINT,
                shortSummary = "Frost risk for $sensitivityLabel crop",
                detailExplanation =
                    "Frost/winter risk in ${RecommendationSiteEvaluators.label(condition.currentSeason.id)} " +
                        "for frost-sensitive ${bundle.plant.canonicalName}.",
                ruleId = RecommendationRuleRegistry.RULE_FROST_RISK,
                cultivarSpecific = cultivarSpecific,
            ),
        )
        conditions.add(
            ConditionRequirement(
                title = "Frost protection",
                detail = "Start indoors, wait until after last frost, or add cloches.",
                mitigatesDimension = SuitabilityDimension.FROST,
            ),
        )
    }

    private fun evaluateTemperatureBounds(
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        isProtected: Boolean,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val tempC = condition.temperatureC.value ?: return
        val minFact = bundle.numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.MINIMUM_TEMPERATURE }
        val maxFact = bundle.numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.MAXIMUM_TEMPERATURE }
        val germFact = bundle.numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.GERMINATION_TEMPERATURE }

        val minC = minFact?.let { toCelsius(it.minValue ?: it.typicalValue, it.unit) }
        val maxC = maxFact?.let { toCelsius(it.maxValue ?: it.typicalValue, it.unit) }
        if (minC != null && tempC < minC) {
            val isSevere = (minC - tempC) > TEMP_MARGINAL_TOLERANCE_C && !isProtected
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.TEMPERATURE,
                    result = if (isSevere) RecommendationFactorResult.POOR else RecommendationFactorResult.MARGINAL,
                    confidence = condition.temperatureC.confidence,
                    weight = if (isSevere) WEIGHT_HIGH else WEIGHT_MEDIUM,
                    reasonType = RecommendationReasonType.TEMPERATURE_CONSTRAINT,
                    shortSummary = "Site ${tempC.toInt()}°C below ${minC.toInt()}°C minimum",
                    detailExplanation = "${bundle.plant.canonicalName} tolerates down to ${minC.toInt()}°C; measured ${tempC.toInt()}°C.",
                    evidenceRefs = condition.temperatureC.sourceEvidence,
                    ruleId = RecommendationRuleRegistry.RULE_TEMPERATURE_RANGE,
                ),
            )
            conditions.add(
                ConditionRequirement(
                    title = "Warmth protection",
                    detail = "Use cold frame, fleece, or delay until soil warms.",
                    mitigatesDimension = SuitabilityDimension.TEMPERATURE,
                ),
            )
            return
        }
        if (maxC != null && tempC > maxC) {
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.TEMPERATURE,
                    result = RecommendationFactorResult.MARGINAL,
                    confidence = condition.temperatureC.confidence,
                    weight = WEIGHT_MEDIUM,
                    reasonType = RecommendationReasonType.TEMPERATURE_CONSTRAINT,
                    shortSummary = "Site ${tempC.toInt()}°C exceeds ${maxC.toInt()}°C ideal max",
                    detailExplanation = "Warm conditions (${tempC.toInt()}°C) may stress ${bundle.plant.canonicalName}.",
                    evidenceRefs = condition.temperatureC.sourceEvidence,
                    ruleId = RecommendationRuleRegistry.RULE_TEMPERATURE_RANGE,
                ),
            )
            return
        }
        evaluateGerminationWindow(tempC, germFact, condition, factors)
    }

    private fun evaluateGerminationWindow(
        tempC: Double,
        germFact: PlantNumericFact?,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
    ) {
        if (germFact == null) return
        val minG = toCelsius(germFact.minValue, germFact.unit) ?: return
        val maxG = toCelsius(germFact.maxValue, germFact.unit) ?: minG
        when {
            tempC in minG..maxG ->
                factors.add(
                    EvaluatedFactor(
                        dimension = SuitabilityDimension.TEMPERATURE,
                        result = RecommendationFactorResult.EXCELLENT,
                        confidence = condition.temperatureC.confidence,
                        weight = WEIGHT_LOW,
                        reasonType = RecommendationReasonType.TEMPERATURE_MATCH,
                        shortSummary = "Soil/site ${tempC.toInt()}°C ideal for germination",
                        detailExplanation = "Germination range is ${minG.toInt()}–${maxG.toInt()}°C.",
                        evidenceRefs = condition.temperatureC.sourceEvidence,
                        ruleId = RecommendationRuleRegistry.RULE_TEMPERATURE_RANGE,
                    ),
                )
            tempC < minG && (minG - tempC) <= TEMP_MARGINAL_TOLERANCE_C ->
                factors.add(
                    EvaluatedFactor(
                        dimension = SuitabilityDimension.TEMPERATURE,
                        result = RecommendationFactorResult.MARGINAL,
                        confidence = condition.temperatureC.confidence,
                        weight = WEIGHT_LOW,
                        reasonType = RecommendationReasonType.TEMPERATURE_CONSTRAINT,
                        shortSummary = "Cool for direct germination (${tempC.toInt()}°C vs ${minG.toInt()}°C)",
                        detailExplanation = "Germination is slower below ${minG.toInt()}°C; pre-sprout indoors or wait.",
                        evidenceRefs = condition.temperatureC.sourceEvidence,
                        ruleId = RecommendationRuleRegistry.RULE_TEMPERATURE_RANGE,
                    ),
                )
        }
    }

    fun evaluateRotationAndRelationships(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        factors: MutableList<EvaluatedFactor>,
    ) {
        evaluateRotationHistory(context, bundle, factors)
        evaluateNeighborRelationships(context, bundle, factors)
    }

    private fun evaluateRotationHistory(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val candidateGroups =
            bundle.multiValues
                .filterIsInstance<PlantMultiValue.Rotation>()
                .map { it.rotationGroupId }
                .toSet()
        val pastInstances = collectPastInstancesInSpace(context)
        val recentConflicts =
            pastInstances
                .mapNotNull { past ->
                    if (!isSameRotationFamily(context, bundle, candidateGroups, past)) return@mapNotNull null
                    val ageDays = instanceAgeDays(past, context.nowMillis, context.garden.resolvedZoneId())
                    if (ageDays > MODERATE_ROTATION_DAYS) null else past to ageDays
                }.sortedBy { it.second }

        val worst = recentConflicts.firstOrNull()
        if (worst != null) {
            val (conflict, ageDays) = worst
            val pastName = context.allPlantsById[conflict.plantId]?.canonicalName ?: "related crop"
            val isRecent = ageDays <= RECENT_ROTATION_DAYS
            val yearsAgo = ageDays / DAYS_PER_YEAR
            val recencyDesc = if (isRecent) "recently grown" else String.format(java.util.Locale.US, "%.1f yr ago", yearsAgo)
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.ROTATION,
                    result = RecommendationFactorResult.MARGINAL,
                    confidence = Confidence.MODERATE,
                    weight = if (isRecent) WEIGHT_HIGH else WEIGHT_LOW,
                    reasonType = RecommendationReasonType.ROTATION_RISK,
                    shortSummary = "Same rotation family $recencyDesc ($pastName)",
                    detailExplanation = "Growing $pastName in this space $recencyDesc increases soil disease/depletion risk.",
                    evidenceRefs =
                        listOf(
                            EvidenceRef(
                                RecommendationEvidenceSourceType.PLANT_INSTANCE,
                                conflict.id,
                                RecommendationEvidenceRole.CONTRADICTS,
                                "Past $pastName in space",
                            ),
                        ),
                    ruleId = RecommendationRuleRegistry.RULE_ROTATION_HISTORY,
                ),
            )
        } else if (pastInstances.isNotEmpty() && candidateGroups.isNotEmpty()) {
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.ROTATION,
                    result = RecommendationFactorResult.GOOD,
                    confidence = Confidence.MODERATE,
                    weight = WEIGHT_LOW,
                    reasonType = RecommendationReasonType.ROTATION_COMPATIBLE,
                    shortSummary = "Good rotation fit after prior crops",
                    detailExplanation = "Distinct or well-rested rotation group for ${context.space.name}.",
                    ruleId = RecommendationRuleRegistry.RULE_ROTATION_HISTORY,
                ),
            )
        }
    }

    private fun collectPastInstancesInSpace(context: GardenContextInput): List<PlantInstance> {
        val inSpace = context.plantInstances.filter { it.growingSpaceId == context.space.id && it.lifecycle in PAST_LIFECYCLES }
        val historical =
            context.plantInstances.filter { inst ->
                context.plantHistoryInSpace.any { it.plantInstanceId == inst.id && it.growingSpaceId == context.space.id }
            }
        return (inSpace + historical).distinctBy { it.id }
    }

    private fun isSameRotationFamily(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        candidateGroups: Set<String>,
        past: PlantInstance,
    ): Boolean {
        val pastGroups =
            context.multiValuesByPlantId[past.plantId]
                .orEmpty()
                .filterIsInstance<PlantMultiValue.Rotation>()
                .map { it.rotationGroupId }
                .toSet()
        val pastPlant = context.allPlantsById[past.plantId]
        return (candidateGroups.isNotEmpty() && candidateGroups.intersect(pastGroups).isNotEmpty()) ||
            (bundle.plant.family != null && bundle.plant.family == pastPlant?.family)
    }

    private fun instanceAgeDays(
        instance: PlantInstance,
        nowMillis: Long,
        zoneId: ZoneId,
    ): Double {
        val nowDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val refDate = instance.removedDate?.date ?: instance.plantedDate?.date
        return if (refDate != null) {
            ChronoUnit.DAYS
                .between(refDate, nowDate)
                .coerceAtLeast(0L)
                .toDouble()
        } else {
            ((nowMillis - instance.updatedAt).coerceAtLeast(0L) / SoilProfileInference.MILLIS_PER_DAY.toDouble())
        }
    }

    private fun evaluateNeighborRelationships(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val activeNeighbors =
            context.plantInstances.filter {
                it.growingSpaceId == context.space.id && it.status == RecordStatus.ACTIVE && it.lifecycle !in PAST_LIFECYCLES
            }
        activeNeighbors.forEach { neighbor ->
            val rel = bundle.relationships.firstOrNull { it.relatedPlantId == neighbor.plantId } ?: return@forEach
            val neighborName = context.allPlantsById[neighbor.plantId]?.canonicalName ?: "neighbor"
            when (rel.relationshipType) {
                PlantRelationshipType.COMPANION, PlantRelationshipType.POLLINATION_PARTNER, PlantRelationshipType.SUPPORTS ->
                    factors.add(
                        EvaluatedFactor(
                            dimension = SuitabilityDimension.RELATIONSHIPS,
                            result = RecommendationFactorResult.GOOD,
                            confidence = rel.confidence ?: Confidence.MODERATE,
                            weight = WEIGHT_LOW,
                            reasonType = RecommendationReasonType.RELATIONSHIP_SUPPORT,
                            shortSummary = "Companion with active $neighborName",
                            detailExplanation = rel.reason ?: "Known beneficial companion for $neighborName.",
                            evidenceRefs =
                                listOf(
                                    EvidenceRef(
                                        RecommendationEvidenceSourceType.PLANT_INSTANCE,
                                        neighbor.id,
                                        RecommendationEvidenceRole.SUPPORTS,
                                        "Active companion $neighborName in bed",
                                    ),
                                ),
                            ruleId = RecommendationRuleRegistry.RULE_ACTIVE_NEIGHBOR,
                        ),
                    )
                PlantRelationshipType.AVOID, PlantRelationshipType.COMPETITIVE ->
                    factors.add(
                        EvaluatedFactor(
                            dimension = SuitabilityDimension.RELATIONSHIPS,
                            result = RecommendationFactorResult.MARGINAL,
                            confidence = rel.confidence ?: Confidence.MODERATE,
                            weight = WEIGHT_MEDIUM,
                            reasonType = RecommendationReasonType.ENVIRONMENTAL_CONSTRAINT,
                            shortSummary = "Avoid planting near active $neighborName",
                            detailExplanation = rel.reason ?: "Known negative interaction with $neighborName in this bed.",
                            evidenceRefs =
                                listOf(
                                    EvidenceRef(
                                        RecommendationEvidenceSourceType.PLANT_INSTANCE,
                                        neighbor.id,
                                        RecommendationEvidenceRole.WEAKLY_CONTRADICTS,
                                        "Active $neighborName nearby",
                                    ),
                                ),
                            ruleId = RecommendationRuleRegistry.RULE_ACTIVE_NEIGHBOR,
                        ),
                    )
                else -> Unit
            }
        }
    }

    private fun toCelsius(
        value: Double?,
        unit: QuantityUnit?,
    ): Double? {
        if (value == null) return null
        return if (unit == QuantityUnit.FAHRENHEIT) (value - FAHRENHEIT_OFFSET) * FAHRENHEIT_SCALE else value
    }
}
