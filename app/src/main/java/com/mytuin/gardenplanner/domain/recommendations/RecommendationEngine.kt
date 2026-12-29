package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.garden.BedCapacityCalculator
import com.mytuin.gardenplanner.domain.garden.BedCapacitySummary
import com.mytuin.gardenplanner.domain.garden.CropFitEstimate
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GardenPlantPreference
import com.mytuin.gardenplanner.domain.model.garden.GardenPreference
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.effectiveHemisphere
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantProblemRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.model.plant.RotationGroup
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantingMethod
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import javax.inject.Inject

data class PlantKnowledgeBundle(
    val plant: Plant,
    val cultivars: List<Cultivar> = emptyList(),
    val cultivarOverrides: Map<String, CultivarTraitOverride> = emptyMap(),
    val numericFacts: List<PlantNumericFact> = emptyList(),
    val temporalFacts: List<PlantTemporalFact> = emptyList(),
    val multiValues: List<PlantMultiValue> = emptyList(),
    val relationships: List<PlantRelationship> = emptyList(),
    val problemRelationships: List<PlantProblemRelationship> = emptyList(),
    val rotationGroupNames: List<String> = emptyList(),
)

data class GardenContextInput(
    val garden: Garden,
    val space: GrowingSpace,
    val nowMillis: Long,
    val measurements: List<Measurement> = emptyList(),
    val observations: List<Observation> = emptyList(),
    val soilRecords: List<SoilRecord> = emptyList(),
    val plantInstances: List<PlantInstance> = emptyList(),
    val plantHistoryInSpace: List<PlantInstanceHistory> = emptyList(),
    val allPlantsById: Map<String, Plant> = emptyMap(),
    val multiValuesByPlantId: Map<String, List<PlantMultiValue>> = emptyMap(),
    val rotationGroupsById: Map<String, RotationGroup> = emptyMap(),
    val spacingCmByPlantId: Map<String, Double> = emptyMap(),
    val harvests: List<Harvest> = emptyList(),
    val harvestLosses: List<HarvestLoss> = emptyList(),
    val problems: List<Problem> = emptyList(),
    val spatialObjects: List<SpatialObject> = emptyList(),
    val preferences: List<GardenPreference> = emptyList(),
    val plantPreferences: List<GardenPlantPreference> = emptyList(),
    val targetMonth: Int? = null,
    val activities: List<Activity> = emptyList(),
    val experiments: List<Experiment> = emptyList(),
    val experimentLinks: Map<String, List<ExperimentLink>> = emptyMap(),
    val knowledgeVersion: String = PLANT_KNOWLEDGE_VERSION,
    val latestDecisionsByPlantId: Map<String, UserDecision> = emptyMap(),
    val latestRecommendationsByPlantId: Map<String, Recommendation> = emptyMap(),
    val includeExperimentalRules: Boolean = true,
    val numericFactsByPlantId: Map<String, List<PlantNumericFact>> = emptyMap(),
    val cultivarsById: Map<String, Cultivar> = emptyMap(),
    val cultivarOverridesById: Map<String, CultivarTraitOverride> = emptyMap(),
    val relationshipsByPlantId: Map<String, List<PlantRelationship>> = emptyMap(),
    val allSpacesInGarden: List<GrowingSpace> = emptyList(),
    val temporalFactsByPlantId: Map<String, List<PlantTemporalFact>> = emptyMap(),
    val preferredPlantingMethod: PlantingMethod? = null,
)

/**
 * Pure deterministic suitability evaluation engine following RECOMMENDATION_ENGINE.md.
 * Separates biological suitability, confidence, missing info, personal history, and preferences.
 */
class RecommendationEngine
    @Inject
    constructor(
        private val soilProfileEstimator: SoilProfileEstimator,
    ) {
        fun evaluateSpace(
            context: GardenContextInput,
            candidates: List<PlantKnowledgeBundle>,
        ): SpaceEvaluationReport {
            val spaceCondition =
                soilProfileEstimator.summarize(
                    space = context.space,
                    measurements = context.measurements,
                    observations = context.observations,
                    soilRecords = context.soilRecords,
                    hemisphere = context.garden.effectiveHemisphere(),
                    nowMillis = context.nowMillis,
                    targetMonth = context.targetMonth,
                    activities = context.activities,
                    zoneId = context.garden.resolvedZoneId(),
                )
            val (capacitySummary, effectiveInstances) = computeBedCapacityAndEffectiveInstances(context, candidates)
            val sorted =
                candidates
                    .map {
                        evaluateCandidate(
                            context = context,
                            condition = spaceCondition,
                            bundle = it,
                            capacitySummary = capacitySummary,
                            effectiveInstances = effectiveInstances,
                        )
                    }.sortedWith(RecommendationSynthesis.evaluationComparator())
            val suitableCount = sorted.count { it.status in READY_OR_VIABLE_STATUSES }
            val blockingReasons =
                sorted
                    .flatMap { eval -> eval.factors.filter { it.result == RecommendationFactorResult.POOR } }
                    .map { it.shortSummary }
                    .distinct()
                    .take(TOP_BLOCKER_LIMIT)
            return SpaceEvaluationReport(
                garden = context.garden,
                space = context.space,
                spaceCondition = spaceCondition,
                evaluatedAtMillis = context.nowMillis,
                ruleVersion = RECOMMENDATION_RULE_VERSION,
                knowledgeVersion = context.knowledgeVersion,
                evaluations = sorted,
                nothingSuitableRightNow = suitableCount == 0,
                topBlockingReasons = blockingReasons,
                bedCapacitySummary = capacitySummary,
            )
        }

        fun evaluateForCultivar(
            context: GardenContextInput,
            bundle: PlantKnowledgeBundle,
            cultivarId: String,
        ): PlantRecommendationEvaluation {
            val spaceCondition =
                soilProfileEstimator.summarize(
                    space = context.space,
                    measurements = context.measurements,
                    observations = context.observations,
                    soilRecords = context.soilRecords,
                    hemisphere = context.garden.effectiveHemisphere(),
                    nowMillis = context.nowMillis,
                    targetMonth = context.targetMonth,
                    activities = context.activities,
                    zoneId = context.garden.resolvedZoneId(),
                )
            val (capacitySummary, effectiveInstances) = computeBedCapacityAndEffectiveInstances(context, listOf(bundle))
            return evaluateCandidate(
                context = context,
                condition = spaceCondition,
                bundle = bundle,
                forcedCultivarId = cultivarId,
                capacitySummary = capacitySummary,
                effectiveInstances = effectiveInstances,
            )
        }

        private fun computeBedCapacityAndEffectiveInstances(
            context: GardenContextInput,
            candidates: List<PlantKnowledgeBundle>,
        ): Pair<BedCapacitySummary, List<PlantInstance>> {
            val factsByPlant =
                buildMap {
                    putAll(context.numericFactsByPlantId)
                    candidates.forEach { if (it.plant.id !in this) put(it.plant.id, it.numericFacts) }
                }
            val cultivarsById =
                buildMap {
                    putAll(context.cultivarsById)
                    candidates.forEach { b -> b.cultivars.forEach { putIfAbsent(it.id, it) } }
                }
            val overridesById =
                buildMap {
                    putAll(context.cultivarOverridesById)
                    candidates.forEach { b -> b.cultivarOverrides.forEach { (id, ov) -> putIfAbsent(id, ov) } }
                }
            val activeInstances =
                RecommendationSuccessionAndTimingEvaluator.effectiveInstancesForOccupancy(
                    context = context,
                    numericFactsByPlantId = factsByPlant,
                    temporalFactsByPlantId =
                        buildMap {
                            putAll(context.temporalFactsByPlantId)
                            candidates.forEach { if (it.plant.id !in this) put(it.plant.id, it.temporalFacts) }
                        },
                    cultivarOverridesById = overridesById,
                )
            val summary =
                BedCapacityCalculator.summarizeBedCapacity(
                    space = context.space,
                    instances = activeInstances,
                    plantsById = context.allPlantsById,
                    numericFactsByPlantId = factsByPlant,
                    cultivarsById = cultivarsById,
                    cultivarOverridesById = overridesById,
                    fallbackSpacingCmByPlantId = context.spacingCmByPlantId,
                )
            return summary to activeInstances
        }

        @Suppress("LongParameterList")
        private fun evaluateCandidate(
            context: GardenContextInput,
            condition: SpaceConditionSummary,
            bundle: PlantKnowledgeBundle,
            forcedCultivarId: String? = null,
            capacitySummary: BedCapacitySummary? = null,
            effectiveInstances: List<PlantInstance> = context.plantInstances,
        ): PlantRecommendationEvaluation {
            val factors = mutableListOf<EvaluatedFactor>()
            val conditions = mutableListOf<ConditionRequirement>()

            val timingOutcome = RecommendationPlanningEvaluators.evaluateTimingFactor(context, bundle, condition, factors)
            val cultivarOutcome =
                RecommendationExperimentAndCultivarEvaluator.selectCultivar(
                    context = context,
                    bundle = bundle,
                    condition = condition,
                    cultivarOverrides = bundle.cultivarOverrides,
                    timingDistance = timingOutcome.timingDistance,
                    forcedCultivarId = forcedCultivarId,
                )
            if (cultivarOutcome.requestedCultivarUnavailable) {
                val unavailableNote =
                    cultivarOutcome.matchNote
                        ?: "Requested cultivar '${cultivarOutcome.requestedCultivarId}' is unavailable."
                return PlantRecommendationEvaluation(
                    plant = bundle.plant,
                    matchedCultivar = null,
                    availableCultivars = cultivarOutcome.activeCultivars,
                    cultivarMatchNote = unavailableNote,
                    status = RecommendationStatus.INSUFFICIENT_INFORMATION,
                    confidence = Confidence.LOW,
                    summaryLine = unavailableNote,
                    factors = emptyList(),
                    conditionsRequired = emptyList(),
                    missingInformation = listOf(unavailableNote),
                    preferenceEffect = PreferenceEffectType.NEUTRAL,
                    preferenceNotes = null,
                    personalHistoryEffect = PersonalHistoryEffectType.NONE,
                    personalHistoryNotes = null,
                    rotationGroupNames = bundle.rotationGroupNames,
                    companionNotes = emptyList(),
                    avoidConflictNotes = emptyList(),
                    seasonalWindowNote = null,
                    evidenceRefs = emptyList(),
                    timingByMethod = timingOutcome.methodWindows,
                    requestedCultivarId = cultivarOutcome.requestedCultivarId,
                    requestedCultivarUnavailable = true,
                )
            }
            val cropFit = resolveCandidateCropFit(bundle, cultivarOutcome.selected, capacitySummary)

            evaluateSiteSuitability(
                context = context,
                bundle = bundle,
                condition = condition,
                resolvedTraits = cultivarOutcome.resolvedTraits,
                capacitySummary = capacitySummary,
                effectiveInstances = effectiveInstances,
                factors = factors,
                conditions = conditions,
            )
            val (historyOutcome, stageOutcome, experimentNotes) =
                evaluateSpaceDynamics(
                    context = context,
                    bundle = bundle,
                    condition = condition,
                    selectedCultivarId = cultivarOutcome.selected?.id,
                    resolvedTraits = cultivarOutcome.resolvedTraits,
                    capacitySummary = capacitySummary,
                    effectiveInstances = effectiveInstances,
                    candidateFootprintSqM = cropFit?.candidateAreaSqM,
                    factors = factors,
                    conditions = conditions,
                )

            val (visibleFactors, visibleConditions) =
                resolveAndFilterFactorsAndConditions(
                    factors = factors,
                    conditions = conditions,
                    includeExperimentalRules = context.includeExperimentalRules,
                )

            return buildEvaluationResult(
                context = context,
                condition = condition,
                bundle = bundle,
                factors = visibleFactors,
                conditions = visibleConditions,
                timingOutcome = timingOutcome,
                cultivarOutcome = cultivarOutcome,
                historyOutcome = historyOutcome,
                stageOutcome = stageOutcome,
                experimentNotes = experimentNotes,
                cropFitEstimate = cropFit,
            )
        }

        @Suppress("LongParameterList")
        private fun evaluateSiteSuitability(
            context: GardenContextInput,
            bundle: PlantKnowledgeBundle,
            condition: SpaceConditionSummary,
            resolvedTraits: com.mytuin.gardenplanner.domain.plant.ResolvedCultivarTraits?,
            capacitySummary: BedCapacitySummary?,
            effectiveInstances: List<PlantInstance>,
            factors: MutableList<EvaluatedFactor>,
            conditions: MutableList<ConditionRequirement>,
        ) {
            factors.add(RecommendationSiteEvaluators.evaluateLightFactor(bundle.plant, condition, resolvedTraits))
            RecommendationSiteEvaluators.evaluateWaterAndDrainage(context, bundle, condition, factors, conditions)
            RecommendationSoilEvaluators.evaluateSoilAndPh(context, bundle, condition, factors, conditions)
            RecommendationPlanningEvaluators.evaluateTemperatureFactor(bundle, condition, resolvedTraits, factors, conditions)
            RecommendationSpaceConstraintEvaluators.evaluateSpaceAndSupport(
                context = context,
                bundle = bundle,
                resolvedTraits = resolvedTraits,
                factors = factors,
                conditions = conditions,
                capacitySummary = capacitySummary,
                effectiveInstances = effectiveInstances,
            )
            RecommendationSuccessionAndTimingEvaluator.evaluateMaturityWindow(
                context = context,
                bundle = bundle,
                condition = condition,
                resolvedTraits = resolvedTraits,
                factors = factors,
                conditions = conditions,
            )
        }

        private data class SpaceDynamicsOutcome(
            val historyOutcome: RecommendationSynthesis.HistoryOutcome,
            val stageOutcome: RecommendationGrowthStageEvaluator.GrowthStageOutcome,
            val experimentNotes: String?,
        )

        @Suppress("LongParameterList")
        private fun evaluateSpaceDynamics(
            context: GardenContextInput,
            bundle: PlantKnowledgeBundle,
            condition: SpaceConditionSummary,
            selectedCultivarId: String?,
            resolvedTraits: com.mytuin.gardenplanner.domain.plant.ResolvedCultivarTraits?,
            capacitySummary: BedCapacitySummary?,
            effectiveInstances: List<PlantInstance>,
            candidateFootprintSqM: Double?,
            factors: MutableList<EvaluatedFactor>,
            conditions: MutableList<ConditionRequirement>,
        ): SpaceDynamicsOutcome {
            RecommendationPlanningEvaluators.evaluateRotationAndRelationships(
                context = context,
                bundle = bundle,
                factors = factors,
                effectiveInstances = effectiveInstances,
            )
            RecommendationSuccessionAndTimingEvaluator.evaluateSuccessionFit(
                context = context,
                bundle = bundle,
                factors = factors,
                resolvedTraits = resolvedTraits,
            )
            RecommendationAdjacencyEvaluator.evaluateNearbySpaces(
                context = context,
                bundle = bundle,
                condition = condition,
                factors = factors,
                conditions = conditions,
                effectiveInstances = effectiveInstances,
            )
            RecommendationStructureEvaluator.evaluateNearbyStructures(
                context = context,
                bundle = bundle,
                condition = condition,
                factors = factors,
                conditions = conditions,
            )
            val historyOutcome = RecommendationSynthesis.evaluatePersonalHistory(context, bundle.plant, selectedCultivarId, factors)
            RecommendationDiseaseEvaluator.evaluate(
                context = context,
                bundle = bundle,
                condition = condition,
                capacitySummary = capacitySummary,
                factors = factors,
                conditions = conditions,
                candidateFootprintSqM = candidateFootprintSqM,
            )
            val stageOutcome =
                RecommendationGrowthStageEvaluator.evaluate(
                    context = context,
                    bundle = bundle,
                    condition = condition,
                    factors = factors,
                    conditions = conditions,
                    resolvedTraits = resolvedTraits,
                    effectiveInstances = effectiveInstances,
                )
            val experimentNotes = evaluateExperimentsIfEnabled(context, bundle, factors)
            return SpaceDynamicsOutcome(historyOutcome, stageOutcome, experimentNotes)
        }

        private fun resolveCandidateCropFit(
            bundle: PlantKnowledgeBundle,
            selectedCultivar: Cultivar?,
            capacitySummary: BedCapacitySummary?,
        ): CropFitEstimate? {
            if (capacitySummary == null) return null
            val candidateSpec =
                BedCapacityCalculator.resolveSpacingSpec(
                    plant = bundle.plant,
                    numericFacts = bundle.numericFacts,
                    cultivar = selectedCultivar,
                    cultivarOverride = selectedCultivar?.id?.let { bundle.cultivarOverrides[it] },
                )
            return BedCapacityCalculator.estimateCropFit(capacitySummary, candidateSpec)
        }

        private fun evaluateExperimentsIfEnabled(
            context: GardenContextInput,
            bundle: PlantKnowledgeBundle,
            factors: MutableList<EvaluatedFactor>,
        ): String? =
            if (context.includeExperimentalRules &&
                RecommendationRuleRegistry.statusOf(RecommendationRuleRegistry.RULE_EXPERIMENT_FINDING) != RuleStatus.DISABLED
            ) {
                RecommendationExperimentAndCultivarEvaluator.evaluateExperiments(context, bundle, factors)
            } else {
                null
            }

        internal fun resolveAndFilterFactorsAndConditions(
            factors: List<EvaluatedFactor>,
            conditions: List<ConditionRequirement>,
            includeExperimentalRules: Boolean,
            statusResolver: (String?) -> RuleStatus = RecommendationRuleRegistry::statusOf,
        ): Pair<List<EvaluatedFactor>, List<ConditionRequirement>> {
            fun isVisible(status: RuleStatus): Boolean =
                status != RuleStatus.DISABLED && (includeExperimentalRules || status != RuleStatus.EXPERIMENTAL)

            val visibleFactors =
                factors.mapNotNull { factor ->
                    val resolvedStatus = factor.ruleId?.let(statusResolver) ?: factor.ruleStatus
                    if (isVisible(resolvedStatus)) factor.copy(ruleStatus = resolvedStatus) else null
                }
            val visibleConditions =
                conditions.filter { condition ->
                    val ruleId = condition.mitigatesRuleId ?: return@filter true
                    isVisible(statusResolver(ruleId))
                }
            return visibleFactors to visibleConditions
        }

        @Suppress("LongParameterList")
        private fun buildEvaluationResult(
            context: GardenContextInput,
            condition: SpaceConditionSummary,
            bundle: PlantKnowledgeBundle,
            factors: List<EvaluatedFactor>,
            conditions: List<ConditionRequirement>,
            timingOutcome: RecommendationPlanningEvaluators.TimingOutcome,
            cultivarOutcome: CultivarMatchOutcome,
            historyOutcome: RecommendationSynthesis.HistoryOutcome,
            stageOutcome: RecommendationGrowthStageEvaluator.GrowthStageOutcome,
            experimentNotes: String?,
            cropFitEstimate: CropFitEstimate? = null,
        ): PlantRecommendationEvaluation {
            val conflictNotes = RecommendationSynthesis.detectConflicts(factors, condition, historyOutcome)
            val isTemperatureRelevant =
                bundle.plant.temperatureClass != null ||
                    bundle.numericFacts.any {
                        it.factKind == PlantNumericFactKind.MINIMUM_TEMPERATURE ||
                            it.factKind == PlantNumericFactKind.MAXIMUM_TEMPERATURE ||
                            it.factKind == PlantNumericFactKind.GERMINATION_TEMPERATURE
                    }
            val synthesis =
                RecommendationSynthesis.synthesizeStatusAndConfidence(
                    factors = factors,
                    conditions = conditions,
                    condition = condition,
                    conflictNotes = conflictNotes,
                    isTemperatureRelevant = isTemperatureRelevant,
                )
            val prefOutcome = RecommendationSynthesis.evaluatePreferenceEffects(context, bundle, synthesis.status)
            val latestDecision = context.latestDecisionsByPlantId[bundle.plant.id]
            return PlantRecommendationEvaluation(
                plant = bundle.plant,
                matchedCultivar = cultivarOutcome.selected,
                availableCultivars = cultivarOutcome.activeCultivars,
                cultivarMatchNote = cultivarOutcome.matchNote,
                resolvedCultivarTraits = cultivarOutcome.resolvedTraits,
                cultivarRuleApplied = cultivarOutcome.hasOverrideApplied || factors.any { it.cultivarSpecific },
                status = synthesis.status,
                confidence = synthesis.confidence,
                summaryLine = RecommendationSynthesis.buildSummaryLine(synthesis.status, prefOutcome, factors, bundle.plant),
                factors = factors,
                conditionsRequired = conditions,
                missingInformation = factors.mapNotNull { it.missingInfoHint }.distinct(),
                preferenceEffect = prefOutcome.effect,
                preferenceNotes = prefOutcome.note,
                personalHistoryEffect = historyOutcome.effect,
                personalHistoryNotes = historyOutcome.note,
                experimentNotes = experimentNotes,
                rotationGroupNames = bundle.rotationGroupNames,
                companionNotes =
                    factors
                        .filter { it.dimension == SuitabilityDimension.RELATIONSHIPS && it.result == RecommendationFactorResult.GOOD }
                        .map { it.shortSummary },
                avoidConflictNotes =
                    factors
                        .filter {
                            it.dimension == SuitabilityDimension.RELATIONSHIPS &&
                                it.result != RecommendationFactorResult.GOOD &&
                                it.ruleId != RecommendationRuleRegistry.RULE_POLLINATION_PARTNER
                        }.map { it.shortSummary },
                seasonalWindowNote = timingOutcome.windowNote,
                evidenceRefs = factors.flatMap { it.evidenceRefs }.distinctBy { "${it.sourceType.id}:${it.sourceId}" },
                latestDecisionType = latestDecision?.decisionType,
                latestDecisionAtMillis = latestDecision?.decidedAt,
                latestDecisionExpired = isRecommendationExpired(context.latestRecommendationsByPlantId[bundle.plant.id], context.nowMillis),
                evaluatedGrowthStage = stageOutcome.evaluatedStage,
                conflictNotes = conflictNotes,
                rankingScore =
                    RecommendationSynthesis.computeRankingScore(
                        factors = factors,
                        preferenceEffect = prefOutcome.effect,
                        historyEffect = historyOutcome.effect,
                        timingDistance = timingOutcome.timingDistance,
                    ),
                cropFitEstimate = cropFitEstimate,
                dimensionCoverage = synthesis.coverage,
                timingByMethod = timingOutcome.methodWindows,
                requestedCultivarId = cultivarOutcome.requestedCultivarId,
                requestedCultivarUnavailable = false,
                cultivarSelectionReasons = cultivarOutcome.selectionReasons,
                cultivarComparisons = cultivarOutcome.comparisons,
            )
        }

        private fun isRecommendationExpired(
            latestRec: com.mytuin.gardenplanner.domain.model.recommendation.Recommendation?,
            nowMillis: Long,
        ): Boolean {
            if (latestRec == null) return false
            val expiresAt = latestRec.expiresAt
            return latestRec.status == RecommendationStatus.EXPIRED || (expiresAt != null && expiresAt < nowMillis)
        }

        private companion object {
            const val TOP_BLOCKER_LIMIT = 3
            val READY_OR_VIABLE_STATUSES =
                setOf(RecommendationStatus.RECOMMENDED, RecommendationStatus.CONDITIONAL, RecommendationStatus.POSSIBLE)
        }
    }
