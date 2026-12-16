package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.effectiveHemisphere
import com.mytuin.gardenplanner.domain.plant.ResolvedCultivarTraits
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.GrowthStage
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import java.time.temporal.ChronoUnit

@Suppress("TooManyFunctions")
internal object RecommendationGrowthStageEvaluator {
    private const val WEIGHT_LOW = 0.5
    private const val WEIGHT_MEDIUM = 1.0
    private const val SEEDLING_WINDOW_DAYS = 14L
    private const val ESTABLISHMENT_DAYS = 21L
    private const val REPRODUCTIVE_RATIO = 0.70
    private const val DRY_ESTABLISHMENT_MOISTURE = 35.0

    private val PAST_LIFECYCLES =
        setOf(
            PlantInstanceLifecycle.HARVESTED,
            PlantInstanceLifecycle.REMOVED,
            PlantInstanceLifecycle.COMPLETED,
            PlantInstanceLifecycle.FAILED,
        )
    private val REPRODUCTIVE_STAGES = setOf(GrowthStage.FLOWERING, GrowthStage.FRUITING, GrowthStage.BUD_FORMATION)
    private val EARLY_STAGES = setOf(GrowthStage.SEED, GrowthStage.GERMINATION, GrowthStage.SEEDLING, GrowthStage.ESTABLISHMENT)

    data class GrowthStageOutcome(
        val evaluatedStage: GrowthStage?,
    )

    @Suppress("LongParameterList")
    fun evaluate(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
        resolvedTraits: ResolvedCultivarTraits? = null,
        effectiveInstances: List<PlantInstance> = context.plantInstances,
    ): GrowthStageOutcome {
        val activeInstances =
            effectiveInstances.filter {
                it.plantId == bundle.plant.id &&
                    it.growingSpaceId == context.space.id &&
                    it.status == RecordStatus.ACTIVE &&
                    it.lifecycle !in PAST_LIFECYCLES
            }
        val primaryInstance = activeInstances.maxByOrNull { it.updatedAt }
        val resolvedStage =
            if (primaryInstance != null) {
                inferActiveStage(primaryInstance, context, bundle, condition, resolvedTraits)
            } else {
                inferCandidateStage(bundle, condition)
            }

        if (resolvedStage == GrowthStage.UNKNOWN && primaryInstance != null) {
            handleUnknownActiveStage(primaryInstance, context, bundle, condition, factors)
            return GrowthStageOutcome(GrowthStage.UNKNOWN)
        }

        if (resolvedStage != null) {
            val dtmDays = RecommendationSuccessionAndTimingEvaluator.resolveCandidateMaturityDays(bundle, resolvedTraits)
            if (primaryInstance != null && dtmDays == null) {
                factors.add(
                    EvaluatedFactor(
                        dimension = SuitabilityDimension.TIMING,
                        result = RecommendationFactorResult.UNKNOWN,
                        confidence = Confidence.LOW,
                        weight = WEIGHT_LOW,
                        reasonType = RecommendationReasonType.MISSING_INFORMATION,
                        shortSummary = "Growth stage estimated (${RecommendationSiteEvaluators.label(resolvedStage.id)})",
                        detailExplanation = "Days to maturity missing for ${bundle.plant.canonicalName}; stage cannot be confirmed.",
                        missingInfoHint = "Add days to maturity for ${bundle.plant.canonicalName}",
                        ruleId = RecommendationRuleRegistry.RULE_GROWTH_STAGE,
                    ),
                )
            }
            evaluateStageSpecificRisks(resolvedStage, primaryInstance, context, bundle, condition, factors, conditions)
        }
        return GrowthStageOutcome(resolvedStage)
    }

    private fun inferActiveStage(
        instance: PlantInstance,
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        resolvedTraits: ResolvedCultivarTraits?,
    ): GrowthStage =
        when (instance.lifecycle) {
            PlantInstanceLifecycle.DORMANT -> GrowthStage.DORMANCY
            PlantInstanceLifecycle.PLANNED ->
                if (instance.plantingStock == PlantingStockType.SEED) GrowthStage.SEED else GrowthStage.ESTABLISHMENT
            else -> inferElapsedGrowthStage(instance, context, bundle, condition, resolvedTraits)
        }

    private fun inferElapsedGrowthStage(
        instance: PlantInstance,
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        resolvedTraits: ResolvedCultivarTraits?,
    ): GrowthStage {
        val plantedDate = instance.plantedDate?.date ?: return GrowthStage.UNKNOWN
        val targetDate = RecommendationSuccessionAndTimingEvaluator.resolveEvaluationStartDate(context)
        val daysElapsed = ChronoUnit.DAYS.between(plantedDate, targetDate).coerceAtLeast(0L)
        if (instance.plantingStock == PlantingStockType.SEED) {
            inferSeedlingStage(daysElapsed, bundle)?.let { return it }
        }
        return inferMaturityOrSeasonalStage(daysElapsed, bundle, context, condition, resolvedTraits)
    }

    private fun inferSeedlingStage(
        daysElapsed: Long,
        bundle: PlantKnowledgeBundle,
    ): GrowthStage? {
        val germDays = factDays(bundle, PlantNumericFactKind.GERMINATION_TIME) ?: return null
        return when {
            daysElapsed <= germDays -> GrowthStage.GERMINATION
            daysElapsed <= germDays + SEEDLING_WINDOW_DAYS -> GrowthStage.SEEDLING
            else -> null
        }
    }

    private fun inferMaturityOrSeasonalStage(
        daysElapsed: Long,
        bundle: PlantKnowledgeBundle,
        context: GardenContextInput,
        condition: SpaceConditionSummary,
        resolvedTraits: ResolvedCultivarTraits?,
    ): GrowthStage {
        val dtmDays =
            RecommendationSuccessionAndTimingEvaluator
                .resolveCandidateMaturityDays(bundle, resolvedTraits)
                ?.toDouble()
        if (daysElapsed <= ESTABLISHMENT_DAYS) return GrowthStage.ESTABLISHMENT
        return if (dtmDays != null && dtmDays > 0.0) {
            when {
                daysElapsed >= dtmDays.toLong() -> GrowthStage.HARVESTABLE
                daysElapsed >= (dtmDays * REPRODUCTIVE_RATIO).toLong() -> GrowthStage.FRUITING
                isMonthInTemporalKind(bundle, context, condition, PlantTemporalFactKind.FLOWERING_PERIOD) ->
                    GrowthStage.FLOWERING
                else -> GrowthStage.VEGETATIVE
            }
        } else {
            when {
                isMonthInTemporalKind(bundle, context, condition, PlantTemporalFactKind.FLOWERING_PERIOD) ->
                    GrowthStage.FLOWERING
                else -> GrowthStage.VEGETATIVE
            }
        }
    }

    private fun inferCandidateStage(
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
    ): GrowthStage? {
        if (bundle.plant.lifecycle == PlantLifecycle.PERENNIAL && condition.currentSeason == Season.WINTER) {
            return GrowthStage.DORMANCY
        }
        val hasSowing = bundle.temporalFacts.any { it.factKind == PlantTemporalFactKind.SOWING_PERIOD }
        val hasPlanting =
            bundle.temporalFacts.any {
                it.factKind == PlantTemporalFactKind.PLANTING_PERIOD || it.factKind == PlantTemporalFactKind.TRANSPLANTING_PERIOD
            }
        return when {
            hasSowing && !hasPlanting -> GrowthStage.GERMINATION
            hasSowing || hasPlanting -> GrowthStage.ESTABLISHMENT
            else -> null
        }
    }

    private fun handleUnknownActiveStage(
        instance: PlantInstance,
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val stageSusceptibilities = bundle.problemRelationships.any { it.growthStage != null }
        val measuredMoisture = condition.moisturePercent.value
        val isMeasuredDry = measuredMoisture != null && measuredMoisture < DRY_ESTABLISHMENT_MOISTURE
        if (!condition.frostRiskActive && !isMeasuredDry && !stageSusceptibilities) return
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.TIMING,
                result = RecommendationFactorResult.UNKNOWN,
                confidence = Confidence.LOW,
                weight = WEIGHT_LOW,
                reasonType = RecommendationReasonType.MISSING_INFORMATION,
                shortSummary = "Growth stage unknown in ${context.space.name}",
                detailExplanation =
                    "Active planting lacks a planted date while frost, moisture, or stage susceptibility applies.",
                evidenceRefs =
                    listOf(
                        EvidenceRef(
                            sourceType = RecommendationEvidenceSourceType.PLANT_INSTANCE,
                            sourceId = instance.id,
                            role = RecommendationEvidenceRole.WEAKLY_CONTRADICTS,
                            summary = "Active planting missing planted date",
                        ),
                    ),
                missingInfoHint =
                    "Add planted date for ${bundle.plant.canonicalName} in ${context.space.name} to confirm growth stage",
                ruleId = RecommendationRuleRegistry.RULE_GROWTH_STAGE,
            ),
        )
    }

    @Suppress("LongParameterList")
    private fun evaluateStageSpecificRisks(
        stage: GrowthStage,
        instance: PlantInstance?,
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val evidence = buildStageEvidence(instance, stage)
        if (stage == GrowthStage.DORMANCY) {
            addDormancyStageFactor(bundle, evidence, factors)
            return
        }
        evaluateDryAndFrostStageRisks(stage, instance, context, condition, evidence, factors, conditions)
        evaluateStageProblemSusceptibility(stage, bundle, evidence, factors)
    }

    private fun addDormancyStageFactor(
        bundle: PlantKnowledgeBundle,
        evidence: List<EvidenceRef>,
        factors: MutableList<EvaluatedFactor>,
    ) {
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.TIMING,
                result = RecommendationFactorResult.GOOD,
                confidence = Confidence.MODERATE,
                weight = WEIGHT_LOW,
                reasonType = RecommendationReasonType.TIMING_MATCH,
                shortSummary = "Dormant stage lowers active stress",
                detailExplanation = "${bundle.plant.canonicalName} is dormant or overwinters with lower water and feeding needs.",
                evidenceRefs = evidence,
                ruleId = RecommendationRuleRegistry.RULE_GROWTH_STAGE,
            ),
        )
    }

    @Suppress("LongParameterList")
    private fun evaluateDryAndFrostStageRisks(
        stage: GrowthStage,
        instance: PlantInstance?,
        context: GardenContextInput,
        condition: SpaceConditionSummary,
        evidence: List<EvidenceRef>,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val moisture = condition.moisturePercent.value
        val hasWaterDemandWarning =
            instance == null &&
                factors.any {
                    it.ruleId == RecommendationRuleRegistry.RULE_WATER_DEMAND &&
                        (it.result == RecommendationFactorResult.MARGINAL || it.result == RecommendationFactorResult.POOR)
                }
        val hasDryUnirrigatedSoil =
            moisture != null &&
                moisture < DRY_ESTABLISHMENT_MOISTURE &&
                !RecommendationSiteEvaluators.hasWaterSupport(context) &&
                !hasWaterDemandWarning
        val stageLabel = RecommendationSiteEvaluators.label(stage.id)
        if (stage in EARLY_STAGES && hasDryUnirrigatedSoil) {
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.TIMING,
                    result = RecommendationFactorResult.MARGINAL,
                    confidence = Confidence.MODERATE,
                    weight = WEIGHT_LOW,
                    reasonType = RecommendationReasonType.WATER_CONSTRAINT,
                    shortSummary = "Moisture sensitivity during $stageLabel",
                    detailExplanation = "Early $stageLabel growth requires steady topsoil moisture until roots establish.",
                    evidenceRefs = evidence,
                    ruleId = RecommendationRuleRegistry.RULE_GROWTH_STAGE,
                ),
            )
            conditions.add(
                ConditionRequirement(
                    title = "Consistent moisture at $stageLabel",
                    detail = "Keep topsoil evenly damp during germination and early establishment.",
                    mitigatesDimension = SuitabilityDimension.TIMING,
                    mitigatesRuleId = RecommendationRuleRegistry.RULE_GROWTH_STAGE,
                ),
            )
        }

        if (stage in REPRODUCTIVE_STAGES && (hasDryUnirrigatedSoil || condition.frostRiskActive)) {
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.TIMING,
                    result = RecommendationFactorResult.MARGINAL,
                    confidence = Confidence.MODERATE,
                    weight = WEIGHT_MEDIUM,
                    reasonType = RecommendationReasonType.TIMING_CONSTRAINT,
                    shortSummary = "Vulnerable at $stageLabel stage",
                    detailExplanation = "Cold snaps or dry soil during $stageLabel can reduce bloom and fruit set.",
                    evidenceRefs = evidence,
                    ruleId = RecommendationRuleRegistry.RULE_GROWTH_STAGE,
                ),
            )
        }
    }

    private fun evaluateStageProblemSusceptibility(
        stage: GrowthStage,
        bundle: PlantKnowledgeBundle,
        evidence: List<EvidenceRef>,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val matches =
            bundle.problemRelationships.filter {
                it.growthStage == stage && it.relationshipType == PlantProblemRelationshipType.SUSCEPTIBLE_TO
            }
        if (matches.isEmpty()) return
        val stageLabel = RecommendationSiteEvaluators.label(stage.id)
        val detail =
            matches.mapNotNull { it.notes?.takeIf(String::isNotBlank) }.firstOrNull()
                ?: "Monitor closely for stage-linked pest or disease pressure during $stageLabel."
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.TIMING,
                result = RecommendationFactorResult.MARGINAL,
                confidence = matches.first().confidence ?: Confidence.MODERATE,
                weight = WEIGHT_LOW,
                reasonType = RecommendationReasonType.ENVIRONMENTAL_CONSTRAINT,
                shortSummary = "Stage susceptibility ($stageLabel)",
                detailExplanation = detail,
                evidenceRefs = evidence,
                ruleId = RecommendationRuleRegistry.RULE_GROWTH_STAGE,
            ),
        )
    }

    private fun buildStageEvidence(
        instance: PlantInstance?,
        stage: GrowthStage,
    ): List<EvidenceRef> =
        if (instance == null) {
            emptyList()
        } else {
            listOf(
                EvidenceRef(
                    sourceType = RecommendationEvidenceSourceType.PLANT_INSTANCE,
                    sourceId = instance.id,
                    role = RecommendationEvidenceRole.SUPPORTS,
                    summary = "Active instance inferred stage: ${stage.id}",
                ),
            )
        }

    private fun factDays(
        bundle: PlantKnowledgeBundle,
        kind: PlantNumericFactKind,
    ): Long? {
        val fact = bundle.numericFacts.firstOrNull { it.factKind == kind } ?: return null
        return (fact.typicalValue ?: fact.maxValue ?: fact.minValue)?.toLong()
    }

    private fun isMonthInTemporalKind(
        bundle: PlantKnowledgeBundle,
        context: GardenContextInput,
        condition: SpaceConditionSummary,
        kind: PlantTemporalFactKind,
    ): Boolean =
        bundle.temporalFacts
            .filter { it.factKind == kind }
            .any { fact ->
                val adapted = SeasonResolver.adaptWindow(fact, context.garden.effectiveHemisphere())
                val start = adapted.startMonth ?: return@any false
                val end = adapted.endMonth ?: return@any false
                SeasonResolver.isMonthInWindow(condition.evaluatedMonth, start, end)
            }
}
