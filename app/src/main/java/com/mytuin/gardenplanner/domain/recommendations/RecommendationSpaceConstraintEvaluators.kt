package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.garden.BedCapacityCalculator
import com.mytuin.gardenplanner.domain.garden.BedCapacitySummary
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.plant.ResolvedCultivarTraits
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.GrowingMethod
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PollinationRequirement
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.SupportRequirement

@Suppress("TooManyFunctions")
internal object RecommendationSpaceConstraintEvaluators {
    private const val WEIGHT_LOW = 0.5
    private const val WEIGHT_MEDIUM = 1.0
    private const val WEIGHT_CRITICAL = 2.0
    private const val CM_PER_METRE = 100.0
    private const val CM_PER_INCH = 2.54
    private const val MM_PER_CM = 10.0
    private const val LITRES_PER_CUBIC_METRE = 1000.0
    private const val DEFAULT_PLANT_FOOTPRINT_SQ_M = 0.09
    private const val NEAR_FULL_CAPACITY_RATIO = 0.85
    private const val OVER_CAPACITY_RATIO = 1.05
    private const val ROOT_DEPTH_SEVERE_DEFICIT_CM = 10.0
    private const val PERENNIAL_ROTATION_HISTORY_LIMIT = 2

    private val PROTECTED_SPACE_TYPES = setOf(GrowingSpaceType.GREENHOUSE, GrowingSpaceType.POLYTUNNEL)
    private val INDOOR_METHODS = setOf(GrowingMethod.INDOORS, GrowingMethod.HYDROPONIC, GrowingMethod.AQUAPONIC)
    private val OUTDOOR_BED_TYPES =
        setOf(
            GrowingSpaceType.GARDEN_BED,
            GrowingSpaceType.IN_GROUND_BED,
            GrowingSpaceType.ROW,
            GrowingSpaceType.BORDER,
            GrowingSpaceType.ORCHARD,
        )
    private val PAST_LIFECYCLES =
        setOf(
            PlantInstanceLifecycle.HARVESTED,
            PlantInstanceLifecycle.REMOVED,
            PlantInstanceLifecycle.COMPLETED,
            PlantInstanceLifecycle.FAILED,
        )

    fun evaluateSpaceAndSupport(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        resolvedTraits: ResolvedCultivarTraits?,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
        capacitySummary: BedCapacitySummary? = null,
    ) {
        evaluateGrowingMethod(context, bundle, factors)
        evaluateContainerAndSpacing(context, bundle, resolvedTraits, factors, conditions, capacitySummary)
        evaluateSupportStructure(context, bundle, factors, conditions)
        evaluatePollinationAndPerennial(context, bundle, factors, conditions)
    }

    private fun evaluateGrowingMethod(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val methods =
            bundle.multiValues
                .filterIsInstance<PlantMultiValue.Growing>()
                .map { it.method }
                .filter { it != GrowingMethod.UNKNOWN }
                .toSet()
        if (methods.isEmpty()) return
        val match = resolveGrowingMethodMatch(context.space.spaceType, methods) ?: return
        addMethodFactor(match.first, match.second, factors)
    }

    private fun resolveGrowingMethodMatch(
        spaceType: GrowingSpaceType,
        methods: Set<GrowingMethod>,
    ): Pair<RecommendationFactorResult, String>? {
        if (RecommendationSiteEvaluators.isContainerSpace(spaceType)) {
            return resolveContainerMethodMatch(methods)
        }
        val isProtected = spaceType in PROTECTED_SPACE_TYPES
        val isOutdoorBed = spaceType in OUTDOOR_BED_TYPES || spaceType == GrowingSpaceType.RAISED_BED
        return when {
            spaceType == GrowingSpaceType.RAISED_BED && GrowingMethod.RAISED_BED in methods ->
                RecommendationFactorResult.GOOD to "Matches raised bed cultivation"
            isProtected && (GrowingMethod.GREENHOUSE in methods || GrowingMethod.PROTECTED_CULTURE in methods) ->
                RecommendationFactorResult.GOOD to "Thrives in protected culture"
            isOutdoorBed && methods.all { it in INDOOR_METHODS } ->
                RecommendationFactorResult.MARGINAL to "Knowledge base marks crop for indoor/hydroponic growing"
            else -> null
        }
    }

    private fun resolveContainerMethodMatch(methods: Set<GrowingMethod>): Pair<RecommendationFactorResult, String>? =
        when {
            GrowingMethod.CONTAINER in methods ->
                RecommendationFactorResult.GOOD to "Suited to container cultivation"
            GrowingMethod.IN_GROUND in methods ->
                RecommendationFactorResult.MARGINAL to "Primarily recommended for in-ground planting"
            else -> null
        }

    private fun addMethodFactor(
        result: RecommendationFactorResult,
        summary: String,
        factors: MutableList<EvaluatedFactor>,
    ) {
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.SPACE,
                result = result,
                confidence = Confidence.MODERATE,
                weight = WEIGHT_LOW,
                reasonType =
                    if (result == RecommendationFactorResult.GOOD) {
                        RecommendationReasonType.SPACE_AVAILABLE
                    } else {
                        RecommendationReasonType.SPACE_CONSTRAINT
                    },
                shortSummary = summary,
                detailExplanation = summary,
                ruleId = RecommendationRuleRegistry.RULE_GROWING_METHOD,
            ),
        )
    }

    private fun evaluateContainerAndSpacing(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        resolvedTraits: ResolvedCultivarTraits?,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
        capacitySummary: BedCapacitySummary?,
    ) {
        val isContainer = RecommendationSiteEvaluators.isContainerSpace(context.space.spaceType)
        val containerSuitable = resolvedTraits?.containerSuitable?.value ?: bundle.plant.containerSuitable
        val containerOverridden = resolvedTraits?.containerSuitable?.isOverridden == true
        if (isContainer && containerSuitable == false) {
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.SPACE,
                    result = RecommendationFactorResult.POOR,
                    confidence = Confidence.HIGH,
                    weight = WEIGHT_CRITICAL,
                    reasonType = RecommendationReasonType.SPACE_CONSTRAINT,
                    shortSummary = "Not suited to container depth/spread",
                    detailExplanation = "${bundle.plant.canonicalName} is marked unsuitable for containers or pots.",
                    ruleId = RecommendationRuleRegistry.RULE_CONTAINER_FIT,
                    cultivarSpecific = containerOverridden,
                ),
            )
            return
        }
        evaluateRootDepth(context, bundle, isContainer, factors, conditions)
        evaluateContainerVolume(context, bundle, isContainer, factors, capacitySummary)
        evaluateSpacingAndOccupancy(context, bundle, resolvedTraits, factors, conditions, capacitySummary)
    }

    private fun evaluateRootDepth(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        isContainer: Boolean,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val heightMetres = context.space.heightMetres?.takeIf { it > 0.0 } ?: return
        val rootFact = bundle.numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.ROOT_DEPTH }
        val reqRootCm = rootFact?.let { toCentimetres(it.typicalValue ?: it.minValue, it.unit) } ?: return
        val spaceDepthCm = heightMetres * CM_PER_METRE
        val deficitCm = reqRootCm - spaceDepthCm
        if (deficitCm <= 0.0) return
        val isPoor = isContainer && deficitCm > ROOT_DEPTH_SEVERE_DEFICIT_CM
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.SPACE,
                result = if (isPoor) RecommendationFactorResult.POOR else RecommendationFactorResult.MARGINAL,
                confidence = Confidence.HIGH,
                weight = WEIGHT_MEDIUM,
                reasonType = RecommendationReasonType.SPACE_CONSTRAINT,
                shortSummary = "Shallow depth (${spaceDepthCm.toInt()}cm vs ${reqRootCm.toInt()}cm root depth)",
                detailExplanation = "${bundle.plant.canonicalName} prefers ~${reqRootCm.toInt()}cm soil depth.",
                ruleId = RecommendationRuleRegistry.RULE_CONTAINER_FIT,
            ),
        )
        conditions.add(
            ConditionRequirement(
                title = "Use deeper soil",
                detail = "Ensure at least ${reqRootCm.toInt()}cm rooting depth.",
                mitigatesDimension = SuitabilityDimension.SPACE,
            ),
        )
    }

    private fun evaluateContainerVolume(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        isContainer: Boolean,
        factors: MutableList<EvaluatedFactor>,
        capacitySummary: BedCapacitySummary?,
    ) {
        if (!isContainer) return
        val dims = capacitySummary?.dimensions ?: BedCapacityCalculator.resolveDimensions(context.space)
        val volumeM3 = dims.volumeCubicMetres?.takeIf { it > 0.0 } ?: return
        val containerSizeFact = bundle.numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.CONTAINER_SIZE }
        val reqLitres = containerSizeFact?.let { toLitres(it.minValue ?: it.typicalValue, it.unit) } ?: return
        val spaceLitres = volumeM3 * LITRES_PER_CUBIC_METRE
        if (spaceLitres < reqLitres) {
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.SPACE,
                    result = RecommendationFactorResult.MARGINAL,
                    confidence = Confidence.HIGH,
                    weight = WEIGHT_MEDIUM,
                    reasonType = RecommendationReasonType.SPACE_CONSTRAINT,
                    shortSummary = "Container volume ${spaceLitres.toInt()}L < ${reqLitres.toInt()}L recommended",
                    detailExplanation = "Smaller pot volume restricts root growth and dries out quickly.",
                    ruleId = RecommendationRuleRegistry.RULE_CONTAINER_FIT,
                ),
            )
        }
    }

    private fun evaluateSpacingAndOccupancy(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        resolvedTraits: ResolvedCultivarTraits?,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
        capacitySummary: BedCapacitySummary?,
    ) {
        val spacingCm = resolveSpacingCm(bundle, resolvedTraits)
        val spacingOverridden =
            resolvedTraits?.spacingCm?.isOverridden == true || resolvedTraits?.matureWidthCm?.isOverridden == true
        val dims = capacitySummary?.dimensions ?: BedCapacityCalculator.resolveDimensions(context.space)
        if (spacingCm != null) {
            addSpacingFactor(context, spacingCm, spacingOverridden, dims.minHorizontalCm, factors)
        }
        evaluateBedOccupancy(context, bundle, resolvedTraits, spacingCm, factors, conditions, capacitySummary)
    }

    private fun resolveSpacingCm(
        bundle: PlantKnowledgeBundle,
        resolvedTraits: ResolvedCultivarTraits?,
    ): Double? =
        resolvedTraits?.spacingCm?.value
            ?: resolvedTraits?.matureWidthCm?.value
            ?: bundle.numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.SPACING }?.let {
                toCentimetres(it.typicalValue ?: it.minValue, it.unit)
            }

    private fun addSpacingFactor(
        context: GardenContextInput,
        spacingCm: Double,
        spacingOverridden: Boolean,
        resolvedMinDimCm: Double?,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val spaceMinDimCm = resolvedMinDimCm ?: RecommendationSiteEvaluators.minSpaceDimensionCm(context.space)
        val tight = spaceMinDimCm != null && spaceMinDimCm < spacingCm
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.SPACE,
                result = if (tight) RecommendationFactorResult.MARGINAL else RecommendationFactorResult.GOOD,
                confidence = if (tight) Confidence.MODERATE else Confidence.HIGH,
                weight = if (tight) WEIGHT_MEDIUM else WEIGHT_LOW,
                reasonType = if (tight) RecommendationReasonType.SPACE_CONSTRAINT else RecommendationReasonType.SPACE_AVAILABLE,
                shortSummary =
                    if (tight) {
                        "Tight width (${spaceMinDimCm.toInt()}cm vs ${spacingCm.toInt()}cm spacing)"
                    } else {
                        "Fits space (${spacingCm.toInt()}cm spacing)"
                    },
                detailExplanation =
                    if (tight) {
                        "Narrow space may limit spread unless planted sparsely or pruned."
                    } else {
                        "Plant spacing aligns cleanly with ${context.space.name}."
                    },
                ruleId = RecommendationRuleRegistry.RULE_SPACE_OCCUPANCY,
                cultivarSpecific = spacingOverridden,
            ),
        )
    }

    @Suppress("LongParameterList")
    private fun evaluateBedOccupancy(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        resolvedTraits: ResolvedCultivarTraits?,
        candidateSpacingCm: Double?,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
        capacitySummary: BedCapacitySummary?,
    ) {
        val dims = capacitySummary?.dimensions ?: BedCapacityCalculator.resolveDimensions(context.space)
        val totalArea = dims.areaSquareMetres?.takeIf { it > 0.0 } ?: return
        val relevantInSpace =
            context.plantInstances.filter {
                it.growingSpaceId == context.space.id && it.status == RecordStatus.ACTIVE && it.lifecycle !in PAST_LIFECYCLES
            }
        if (relevantInSpace.isEmpty()) return

        val usedArea =
            capacitySummary?.totalCommittedSqM
                ?: relevantInSpace.sumOf { inst ->
                    footprintSqM(context.spacingCmByPlantId[inst.plantId]) * (inst.quantity ?: 1).coerceAtLeast(1)
                }
        val candArea = resolveCandidateAreaSqM(bundle, resolvedTraits, candidateSpacingCm)
        recordBedOccupancyOutcome(
            spaceName = context.space.name,
            activeCount = relevantInSpace.size,
            projectedRatio = (usedArea + candArea) / totalArea,
            usedPct = ((usedArea / totalArea) * CM_PER_METRE).toInt(),
            factors = factors,
            conditions = conditions,
        )
    }

    private fun resolveCandidateAreaSqM(
        bundle: PlantKnowledgeBundle,
        resolvedTraits: ResolvedCultivarTraits?,
        candidateSpacingCm: Double?,
    ): Double {
        val rowFact = bundle.numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.ROW_SPACING }
        val rowCm = rowFact?.let { toCentimetres(it.typicalValue ?: it.minValue, it.unit) }
        val candSpec =
            BedCapacityCalculator.resolveSpacingSpec(
                plant = bundle.plant,
                numericFacts = bundle.numericFacts,
                cultivar = resolvedTraits?.cultivar,
                cultivarOverride = resolvedTraits?.cultivar?.id?.let { bundle.cultivarOverrides[it] },
            )
        return if (candidateSpacingCm != null && candidateSpacingCm > 0.0 && rowCm == null) {
            footprintSqM(candidateSpacingCm)
        } else {
            candSpec.footprintSqM
        }
    }

    @Suppress("LongParameterList")
    private fun recordBedOccupancyOutcome(
        spaceName: String,
        activeCount: Int,
        projectedRatio: Double,
        usedPct: Int,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        if (projectedRatio > OVER_CAPACITY_RATIO) {
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.SPACE,
                    result = RecommendationFactorResult.MARGINAL,
                    confidence = Confidence.MODERATE,
                    weight = WEIGHT_MEDIUM,
                    reasonType = RecommendationReasonType.SPACE_CONSTRAINT,
                    shortSummary = "Bed is ~$usedPct% occupied; tight for additional planting",
                    detailExplanation = "$activeCount active or planned planting(s) occupy most of $spaceName.",
                    ruleId = RecommendationRuleRegistry.RULE_SPACE_OCCUPANCY,
                ),
            )
            conditions.add(
                ConditionRequirement(
                    title = "Check bed space",
                    detail = "Harvest or thin existing crops to free room before planting.",
                    mitigatesDimension = SuitabilityDimension.SPACE,
                ),
            )
        } else if (projectedRatio > NEAR_FULL_CAPACITY_RATIO) {
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.SPACE,
                    result = RecommendationFactorResult.GOOD,
                    confidence = Confidence.MODERATE,
                    weight = WEIGHT_LOW,
                    reasonType = RecommendationReasonType.SPACE_AVAILABLE,
                    shortSummary = "Room available (~$usedPct% currently occupied)",
                    detailExplanation = "$spaceName has room if spaced carefully around active plants.",
                    ruleId = RecommendationRuleRegistry.RULE_SPACE_OCCUPANCY,
                ),
            )
        }
    }

    private fun footprintSqM(spacingCm: Double?): Double =
        if (spacingCm != null && spacingCm > 0.0) {
            val sideM = spacingCm / CM_PER_METRE
            sideM * sideM
        } else {
            DEFAULT_PLANT_FOOTPRINT_SQ_M
        }

    private fun evaluateSupportStructure(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val needsSupport =
            bundle.plant.supportRequirement == SupportRequirement.REQUIRED ||
                bundle.plant.supportRequirement == SupportRequirement.RECOMMENDED
        if (!needsSupport) return
        val trellis =
            context.spatialObjects.firstOrNull { obj ->
                obj.status == RecordStatus.ACTIVE &&
                    obj.objectType in setOf(InfrastructureType.TRELLIS, InfrastructureType.SUPPORT_STRUCTURE) &&
                    (obj.areaId == null || obj.areaId == context.space.areaId)
            }
        if (trellis != null) {
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.INFRASTRUCTURE,
                    result = RecommendationFactorResult.GOOD,
                    confidence = Confidence.MODERATE,
                    weight = WEIGHT_LOW,
                    reasonType = RecommendationReasonType.INFRASTRUCTURE_AVAILABLE,
                    shortSummary = "Garden trellis/support recorded",
                    detailExplanation = "Plant benefits from staking/trellising and support exists in garden.",
                    evidenceRefs =
                        listOf(
                            EvidenceRef(
                                RecommendationEvidenceSourceType.GROWING_SPACE,
                                trellis.id,
                                RecommendationEvidenceRole.SUPPORTS,
                                trellis.name ?: "Trellis or support structure",
                            ),
                        ),
                    ruleId = RecommendationRuleRegistry.RULE_SUPPORT_INFRASTRUCTURE,
                ),
            )
        } else {
            conditions.add(
                ConditionRequirement(
                    title = "Provide support",
                    detail = "Install a stake, cage, or trellis as ${bundle.plant.canonicalName} grows.",
                    mitigatesDimension = SuitabilityDimension.INFRASTRUCTURE,
                ),
            )
        }
    }

    private fun evaluatePollinationAndPerennial(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        evaluatePollinationRequirement(context, bundle, factors, conditions)
        evaluatePerennialMaturity(context, bundle, factors)
    }

    private fun evaluatePollinationRequirement(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        if (bundle.plant.pollinationRequirement != PollinationRequirement.CROSS_POLLINATION_REQUIRED) return
        val partnerIds =
            bundle.relationships
                .filter { it.relationshipType == PlantRelationshipType.POLLINATION_PARTNER }
                .map { it.relatedPlantId }
                .toSet()
        val partnerInstance =
            context.plantInstances.firstOrNull { inst ->
                inst.status == RecordStatus.ACTIVE &&
                    inst.lifecycle !in PAST_LIFECYCLES &&
                    (inst.plantId == bundle.plant.id || inst.plantId in partnerIds)
            }
        if (partnerInstance != null) {
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.RELATIONSHIPS,
                    result = RecommendationFactorResult.GOOD,
                    confidence = Confidence.MODERATE,
                    weight = WEIGHT_LOW,
                    reasonType = RecommendationReasonType.RELATIONSHIP_SUPPORT,
                    shortSummary = "Cross-pollination partner present in garden",
                    detailExplanation = "Another compatible pollinator/cultivar is active in the garden.",
                    evidenceRefs =
                        listOf(
                            EvidenceRef(
                                RecommendationEvidenceSourceType.PLANT_INSTANCE,
                                partnerInstance.id,
                                RecommendationEvidenceRole.SUPPORTS,
                                "Compatible pollination partner active",
                            ),
                        ),
                    ruleId = RecommendationRuleRegistry.RULE_POLLINATION_PARTNER,
                ),
            )
        } else {
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.RELATIONSHIPS,
                    result = RecommendationFactorResult.MARGINAL,
                    confidence = Confidence.MODERATE,
                    weight = WEIGHT_MEDIUM,
                    reasonType = RecommendationReasonType.ENVIRONMENTAL_CONSTRAINT,
                    shortSummary = "Requires cross-pollination partner",
                    detailExplanation = "${bundle.plant.canonicalName} needs a compatible partner cultivar nearby for fruit set.",
                    ruleId = RecommendationRuleRegistry.RULE_POLLINATION_PARTNER,
                ),
            )
            conditions.add(
                ConditionRequirement(
                    title = "Pair pollination partner",
                    detail = "Plant a compatible second variety alongside ${bundle.plant.canonicalName}.",
                    mitigatesDimension = SuitabilityDimension.RELATIONSHIPS,
                ),
            )
        }
    }

    private fun evaluatePerennialMaturity(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val isContainer = RecommendationSiteEvaluators.isContainerSpace(context.space.spaceType)
        if (bundle.plant.lifecycle == PlantLifecycle.PERENNIAL &&
            (isContainer || context.plantHistoryInSpace.size >= PERENNIAL_ROTATION_HISTORY_LIMIT)
        ) {
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.TIMING,
                    result = RecommendationFactorResult.MARGINAL,
                    confidence = Confidence.MODERATE,
                    weight = WEIGHT_LOW,
                    reasonType = RecommendationReasonType.PERENNIAL_MATURITY_CONSTRAINT,
                    shortSummary = "Perennial needs multi-year space commitment",
                    detailExplanation = "Multi-season establishment limits annual bed rotation or small container longevity.",
                    ruleId = RecommendationRuleRegistry.RULE_PERENNIAL_MATURITY,
                ),
            )
        }
    }

    private fun toCentimetres(
        value: Double?,
        unit: QuantityUnit?,
    ): Double? {
        if (value == null) return null
        return when (unit) {
            QuantityUnit.METRE -> value * CM_PER_METRE
            QuantityUnit.MILLIMETRES -> value / MM_PER_CM
            QuantityUnit.INCHES -> value * CM_PER_INCH
            else -> value
        }
    }

    private fun toLitres(
        value: Double?,
        unit: QuantityUnit?,
    ): Double? {
        if (value == null) return null
        return when (unit) {
            QuantityUnit.MILLILITRE -> value / LITRES_PER_CUBIC_METRE
            else -> value
        }
    }
}
