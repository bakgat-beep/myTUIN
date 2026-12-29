package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.effectiveHemisphere
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.plant.ResolvedCultivarTraits
import com.mytuin.gardenplanner.domain.rules.AdaptedTemporalWindow
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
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
    private const val DEFAULT_ROTATION_YEARS = 3.0
    private const val EXTENDED_ROTATION_YEARS = 4.0
    private const val DAYS_PER_YEAR = 365.25
    private val EXTENDED_ROTATION_FAMILIES = setOf("brassicaceae", "cruciferae", "alliaceae", "amaryllidaceae")
    private val EXTENDED_ROTATION_GROUPS = setOf("rotationgroup_brassicaceae", "rotationgroup_amaryllidaceae")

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
                val adapted = SeasonResolver.adaptWindow(fact, context.garden.effectiveHemisphere())
                val start = adapted.startMonth ?: return@mapNotNull null
                val end = adapted.endMonth ?: return@mapNotNull null
                val inWindow = SeasonResolver.isMonthInWindow(condition.evaluatedMonth, start, end)
                val distance = SeasonResolver.monthDistanceToWindow(condition.evaluatedMonth, start, end)
                CandidateTimingWindow(fact.factKind, adapted, start, end, inWindow, distance)
            }
        if (candidates.isEmpty()) {
            val fallbackNote = SeasonResolver.adaptWindow(temporalFacts.first(), context.garden.effectiveHemisphere()).adaptationSummary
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
            bundle.plant.temperatureClass == TemperatureClass.COOL_SEASON &&
                condition.currentSeason == Season.SUMMER &&
                (bundle.plant.heatTolerance == null || bundle.plant.heatTolerance == HeatTolerance.UNKNOWN) ->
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
                mitigatesRuleId = RecommendationRuleRegistry.RULE_FROST_RISK,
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
            addBelowMinTempFactor(bundle, condition, tempC, minC, isProtected, factors, conditions)
            return
        }
        if (maxC != null && tempC > maxC) {
            addAboveMaxTempFactor(bundle, condition, tempC, maxC, isProtected, factors)
            return
        }
        evaluateGerminationWindow(tempC, germFact, condition, factors)
    }

    @Suppress("LongParameterList")
    private fun addBelowMinTempFactor(
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        tempC: Double,
        minC: Double,
        isProtected: Boolean,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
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
                mitigatesRuleId = RecommendationRuleRegistry.RULE_TEMPERATURE_RANGE,
            ),
        )
    }

    @Suppress("LongParameterList")
    private fun addAboveMaxTempFactor(
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        tempC: Double,
        maxC: Double,
        isProtected: Boolean,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val isSevereHeat = (tempC - maxC) > TEMP_MARGINAL_TOLERANCE_C * 2 && !isProtected
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.TEMPERATURE,
                result = if (isSevereHeat) RecommendationFactorResult.POOR else RecommendationFactorResult.MARGINAL,
                confidence = condition.temperatureC.confidence,
                weight = if (isSevereHeat) WEIGHT_HIGH else WEIGHT_MEDIUM,
                reasonType = RecommendationReasonType.TEMPERATURE_CONSTRAINT,
                shortSummary = "Site ${tempC.toInt()}°C exceeds ${maxC.toInt()}°C ideal max",
                detailExplanation = "Warm conditions (${tempC.toInt()}°C) may stress ${bundle.plant.canonicalName}.",
                evidenceRefs = condition.temperatureC.sourceEvidence,
                ruleId = RecommendationRuleRegistry.RULE_TEMPERATURE_RANGE,
            ),
        )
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
            tempC < minG -> {
                val tooCold = (minG - tempC) > TEMP_MARGINAL_TOLERANCE_C
                factors.add(
                    EvaluatedFactor(
                        dimension = SuitabilityDimension.TEMPERATURE,
                        result = RecommendationFactorResult.MARGINAL,
                        confidence = condition.temperatureC.confidence,
                        weight = if (tooCold) WEIGHT_MEDIUM else WEIGHT_LOW,
                        reasonType = RecommendationReasonType.TEMPERATURE_CONSTRAINT,
                        shortSummary =
                            if (tooCold) {
                                "Too cold for direct germination (${tempC.toInt()}°C vs ${minG.toInt()}°C)"
                            } else {
                                "Cool for direct germination (${tempC.toInt()}°C vs ${minG.toInt()}°C)"
                            },
                        detailExplanation = "Germination is unreliable below ${minG.toInt()}°C; pre-sprout indoors or wait.",
                        evidenceRefs = condition.temperatureC.sourceEvidence,
                        ruleId = RecommendationRuleRegistry.RULE_TEMPERATURE_RANGE,
                    ),
                )
            }
        }
    }

    fun evaluateRotationAndRelationships(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        factors: MutableList<EvaluatedFactor>,
        effectiveInstances: List<PlantInstance> = context.plantInstances,
    ) {
        evaluateRotationHistory(context, bundle, effectiveInstances, factors)
        evaluateNeighborRelationships(context, bundle, effectiveInstances, factors)
    }

    private fun evaluateRotationHistory(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        effectiveInstances: List<PlantInstance>,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val candidateGroups =
            bundle.multiValues
                .filterIsInstance<PlantMultiValue.Rotation>()
                .map { it.rotationGroupId }
                .toSet()
        val requiredRotationYears = resolveRotationWindowYears(bundle.plant.family, candidateGroups)
        val requiredRotationDays = requiredRotationYears * DAYS_PER_YEAR
        val pastInstances = collectPastInstancesInSpace(context)
        val historyValidToByInstanceId =
            context.plantHistoryInSpace
                .filter { it.growingSpaceId == context.space.id }
                .groupBy { it.plantInstanceId }
                .mapValues { (_, rows) -> rows.maxOf { it.validTo } }
        val recentConflicts =
            pastInstances
                .mapNotNull { past ->
                    if (!isSameRotationFamily(context, bundle, candidateGroups, past)) return@mapNotNull null
                    val ageDays =
                        instanceAgeDays(
                            instance = past,
                            isCurrentSpace = past.growingSpaceId == context.space.id,
                            historyValidToMillis = historyValidToByInstanceId[past.id],
                            nowMillis = context.nowMillis,
                            zoneId = context.garden.resolvedZoneId(),
                        )
                    if (ageDays > requiredRotationDays) null else past to ageDays
                }.sortedBy { it.second }
        val activeSameFamily =
            effectiveInstances.any { inst ->
                inst.growingSpaceId == context.space.id &&
                    inst.status == RecordStatus.ACTIVE &&
                    inst.lifecycle !in PAST_LIFECYCLES &&
                    isSameRotationFamily(context, bundle, candidateGroups, inst)
            }

        val worst = recentConflicts.firstOrNull()
        if (worst != null) {
            factors.add(buildRotationConflictFactor(context, worst.first, worst.second, requiredRotationYears))
        } else if (pastInstances.isNotEmpty() && candidateGroups.isNotEmpty() && !activeSameFamily) {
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

    private fun buildRotationConflictFactor(
        context: GardenContextInput,
        conflict: PlantInstance,
        ageDays: Double,
        requiredRotationYears: Double,
    ): EvaluatedFactor {
        val pastName = context.allPlantsById[conflict.plantId]?.canonicalName ?: "related crop"
        val isRecent = ageDays <= RECENT_ROTATION_DAYS
        val yearsAgo = ageDays / DAYS_PER_YEAR
        val recencyDesc = if (isRecent) "recently grown" else String.format(java.util.Locale.US, "%.1f yr ago", yearsAgo)
        return EvaluatedFactor(
            dimension = SuitabilityDimension.ROTATION,
            result = RecommendationFactorResult.MARGINAL,
            confidence = Confidence.MODERATE,
            weight = if (isRecent) WEIGHT_HIGH else WEIGHT_LOW,
            reasonType = RecommendationReasonType.ROTATION_RISK,
            shortSummary = "Same rotation family $recencyDesc ($pastName)",
            detailExplanation =
                "Growing $pastName in this space $recencyDesc increases soil disease/depletion risk " +
                    "(recommended break: ${requiredRotationYears.toInt()} years).",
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
        )
    }

    internal fun resolveRotationWindowYears(
        family: String?,
        rotationGroups: Set<String>,
    ): Double {
        val famLower = family?.lowercase()
        val needsExtended =
            (famLower != null && famLower in EXTENDED_ROTATION_FAMILIES) ||
                rotationGroups.any { it.lowercase() in EXTENDED_ROTATION_GROUPS }
        return if (needsExtended) EXTENDED_ROTATION_YEARS else DEFAULT_ROTATION_YEARS
    }

    private fun collectPastInstancesInSpace(context: GardenContextInput): List<PlantInstance> {
        val inSpace = context.plantInstances.filter { it.growingSpaceId == context.space.id && it.lifecycle in PAST_LIFECYCLES }
        val historical =
            context.plantInstances.filter { inst ->
                (inst.lifecycle in PAST_LIFECYCLES || inst.growingSpaceId != context.space.id) &&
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
        isCurrentSpace: Boolean,
        historyValidToMillis: Long?,
        nowMillis: Long,
        zoneId: ZoneId,
    ): Double {
        val nowDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val historyExitDate = historyValidToMillis?.let { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() }
        val refDate =
            if (!isCurrentSpace && historyExitDate != null) {
                historyExitDate
            } else {
                instance.removedDate?.date ?: historyExitDate ?: instance.plantedDate?.date
            }
        return if (refDate != null) {
            ChronoUnit.DAYS
                .between(refDate, nowDate)
                .coerceAtLeast(0L)
                .toDouble()
        } else {
            val fallbackMillis = historyValidToMillis ?: instance.updatedAt
            ((nowMillis - fallbackMillis).coerceAtLeast(0L) / SoilProfileInference.MILLIS_PER_DAY.toDouble())
        }
    }

    private fun evaluateNeighborRelationships(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        effectiveInstances: List<PlantInstance>,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val activeByPlantId =
            effectiveInstances
                .filter {
                    it.growingSpaceId == context.space.id &&
                        it.status == RecordStatus.ACTIVE &&
                        it.lifecycle !in PAST_LIFECYCLES
                }.groupBy { it.plantId }

        activeByPlantId.forEach { (neighborPlantId, instances) ->
            if (neighborPlantId == bundle.plant.id) return@forEach
            val rel = resolveBidirectionalRelationship(bundle, context, neighborPlantId) ?: return@forEach
            val neighborName = context.allPlantsById[neighborPlantId]?.canonicalName ?: "neighbor"
            val totalCount = instances.sumOf { (it.quantity ?: 1).coerceAtLeast(1) }
            val countLabel = if (totalCount > 1) " ($totalCount)" else ""
            val primary = instances.first()
            buildNeighborFactor(rel, neighborName, countLabel, primary.id)?.let(factors::add)
        }
    }

    internal fun resolveBidirectionalRelationship(
        bundle: PlantKnowledgeBundle,
        context: GardenContextInput,
        otherPlantId: String,
    ): com.mytuin.gardenplanner.domain.model.plant.PlantRelationship? {
        val forward = bundle.relationships.filter { it.relatedPlantId == otherPlantId }
        val reverse =
            context.relationshipsByPlantId[otherPlantId]
                .orEmpty()
                .filter { it.relatedPlantId == bundle.plant.id }
        val all = forward + reverse
        if (all.isEmpty()) return null
        return all.minByOrNull { relationshipPriority(it.relationshipType) }
    }

    private val RELATIONSHIP_PRIORITY =
        listOf(
            PlantRelationshipType.AVOID,
            PlantRelationshipType.COMPETITIVE,
            PlantRelationshipType.POLLINATION_PARTNER,
            PlantRelationshipType.SUPPORTS,
            PlantRelationshipType.COMPANION,
        )

    private fun relationshipPriority(type: PlantRelationshipType): Int {
        val idx = RELATIONSHIP_PRIORITY.indexOf(type)
        return if (idx >= 0) idx else RELATIONSHIP_PRIORITY.size
    }

    private fun buildNeighborFactor(
        rel: com.mytuin.gardenplanner.domain.model.plant.PlantRelationship,
        neighborName: String,
        countLabel: String,
        sourceInstanceId: String,
    ): EvaluatedFactor? =
        when (rel.relationshipType) {
            PlantRelationshipType.COMPANION, PlantRelationshipType.POLLINATION_PARTNER, PlantRelationshipType.SUPPORTS ->
                EvaluatedFactor(
                    dimension = SuitabilityDimension.RELATIONSHIPS,
                    result = RecommendationFactorResult.GOOD,
                    confidence = rel.confidence ?: Confidence.MODERATE,
                    weight = WEIGHT_LOW,
                    reasonType = RecommendationReasonType.RELATIONSHIP_SUPPORT,
                    shortSummary = "Companion with active $neighborName$countLabel",
                    detailExplanation = rel.reason ?: "Known beneficial companion for $neighborName.",
                    evidenceRefs =
                        listOf(
                            EvidenceRef(
                                RecommendationEvidenceSourceType.PLANT_INSTANCE,
                                sourceInstanceId,
                                RecommendationEvidenceRole.SUPPORTS,
                                "Active companion $neighborName$countLabel in bed",
                            ),
                        ),
                    ruleId = RecommendationRuleRegistry.RULE_ACTIVE_NEIGHBOR,
                )
            PlantRelationshipType.AVOID, PlantRelationshipType.COMPETITIVE ->
                EvaluatedFactor(
                    dimension = SuitabilityDimension.RELATIONSHIPS,
                    result = RecommendationFactorResult.MARGINAL,
                    confidence = rel.confidence ?: Confidence.MODERATE,
                    weight = if (rel.relationshipType == PlantRelationshipType.AVOID) WEIGHT_HIGH else WEIGHT_MEDIUM,
                    reasonType = RecommendationReasonType.ENVIRONMENTAL_CONSTRAINT,
                    shortSummary = "Avoid planting near active $neighborName$countLabel",
                    detailExplanation = rel.reason ?: "Known negative interaction with $neighborName in this bed.",
                    evidenceRefs =
                        listOf(
                            EvidenceRef(
                                RecommendationEvidenceSourceType.PLANT_INSTANCE,
                                sourceInstanceId,
                                RecommendationEvidenceRole.WEAKLY_CONTRADICTS,
                                "Active $neighborName$countLabel nearby",
                            ),
                        ),
                    ruleId = RecommendationRuleRegistry.RULE_ACTIVE_NEIGHBOR,
                )
            else -> null
        }

    private fun toCelsius(
        value: Double?,
        unit: QuantityUnit?,
    ): Double? {
        if (value == null) return null
        return if (unit == QuantityUnit.FAHRENHEIT) (value - FAHRENHEIT_OFFSET) * FAHRENHEIT_SCALE else value
    }
}
