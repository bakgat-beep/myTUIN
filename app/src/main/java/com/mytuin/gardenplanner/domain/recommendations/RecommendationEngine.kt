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
                    hemisphere = context.garden.hemisphere,
                    nowMillis = context.nowMillis,
                    targetMonth = context.targetMonth,
                    activities = context.activities,
                    zoneId = context.garden.resolvedZoneId(),
                )
            val capacitySummary = computeBedCapacitySummary(context, candidates)
            val sorted =
                candidates
                    .map { evaluateCandidate(context, spaceCondition, it, capacitySummary = capacitySummary) }
                    .sortedWith(RecommendationSynthesis.evaluationComparator())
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
                    hemisphere = context.garden.hemisphere,
                    nowMillis = context.nowMillis,
                    targetMonth = context.targetMonth,
                    activities = context.activities,
                    zoneId = context.garden.resolvedZoneId(),
                )
            val capacitySummary = computeBedCapacitySummary(context, listOf(bundle))
            return evaluateCandidate(
                context = context,
                condition = spaceCondition,
                bundle = bundle,
                forcedCultivarId = cultivarId,
                capacitySummary = capacitySummary,
            )
        }

        private fun computeBedCapacitySummary(
            context: GardenContextInput,
            candidates: List<PlantKnowledgeBundle>,
        ): BedCapacitySummary {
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
            return BedCapacityCalculator.summarizeBedCapacity(
                space = context.space,
                instances = context.plantInstances,
                plantsById = context.allPlantsById,
                numericFactsByPlantId = factsByPlant,
                cultivarsById = cultivarsById,
                cultivarOverridesById = overridesById,
                fallbackSpacingCmByPlantId = context.spacingCmByPlantId,
            )
        }

        private fun evaluateCandidate(
            context: GardenContextInput,
            condition: SpaceConditionSummary,
            bundle: PlantKnowledgeBundle,
            forcedCultivarId: String? = null,
            capacitySummary: BedCapacitySummary? = null,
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

            factors.add(RecommendationSiteEvaluators.evaluateLightFactor(bundle.plant, condition, cultivarOutcome.resolvedTraits))
            RecommendationSiteEvaluators.evaluateWaterAndDrainage(context, bundle, condition, factors, conditions)
            RecommendationSoilEvaluators.evaluateSoilAndPh(context, bundle, condition, factors, conditions)
            RecommendationPlanningEvaluators.evaluateTemperatureFactor(
                bundle = bundle,
                condition = condition,
                resolvedTraits = cultivarOutcome.resolvedTraits,
                factors = factors,
                conditions = conditions,
            )
            RecommendationSpaceConstraintEvaluators.evaluateSpaceAndSupport(
                context = context,
                bundle = bundle,
                resolvedTraits = cultivarOutcome.resolvedTraits,
                factors = factors,
                conditions = conditions,
                capacitySummary = capacitySummary,
            )
            RecommendationPlanningEvaluators.evaluateRotationAndRelationships(context, bundle, factors)
            val historyOutcome =
                RecommendationSynthesis.evaluatePersonalHistory(context, bundle.plant, cultivarOutcome.selected?.id, factors)
            RecommendationSynthesis.evaluateGardenProblems(context, bundle.plant, factors, conditions)
            val stageOutcome =
                RecommendationGrowthStageEvaluator.evaluate(context, bundle, condition, factors, conditions)
            val experimentNotes = evaluateExperimentsIfEnabled(context, bundle, factors)
            val cropFit = resolveCandidateCropFit(bundle, cultivarOutcome.selected, capacitySummary)

            return buildEvaluationResult(
                context = context,
                condition = condition,
                bundle = bundle,
                factors = filterVisibleFactors(factors, context.includeExperimentalRules),
                conditions = conditions,
                timingOutcome = timingOutcome,
                cultivarOutcome = cultivarOutcome,
                historyOutcome = historyOutcome,
                stageOutcome = stageOutcome,
                experimentNotes = experimentNotes,
                cropFitEstimate = cropFit,
            )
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

        private fun filterVisibleFactors(
            factors: List<EvaluatedFactor>,
            includeExperimentalRules: Boolean,
        ): List<EvaluatedFactor> =
            factors.filter { factor ->
                val status = factor.ruleStatus
                status != RuleStatus.DISABLED && (includeExperimentalRules || status != RuleStatus.EXPERIMENTAL)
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
            val synthesis = RecommendationSynthesis.synthesizeStatusAndConfidence(factors, conditions, condition, conflictNotes)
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
                        .filter { it.dimension == SuitabilityDimension.RELATIONSHIPS && it.result != RecommendationFactorResult.GOOD }
                        .map { it.shortSummary },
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
