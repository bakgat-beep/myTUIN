package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.plant.ResolvedCultivarTraits
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.ShadeTolerance
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement
import com.mytuin.gardenplanner.domain.vocabulary.WaterloggingTolerance

@Suppress("TooManyFunctions")
internal object RecommendationSiteEvaluators {
    private const val WEIGHT_LOW = 0.5
    private const val WEIGHT_MEDIUM = 1.0
    private const val WEIGHT_HIGH = 1.5
    private const val DRY_MOISTURE_PERCENT = 25.0
    private const val WET_MOISTURE_PERCENT = 80.0
    private const val CM_PER_METRE = 100.0
    private const val RECENT_WATERING_DAYS = 7L
    private val MODERATE_PLUS_SHADE = setOf(ShadeTolerance.MODERATE, ShadeTolerance.HIGH, ShadeTolerance.VERY_HIGH)
    private val HIGH_PLUS_SHADE = setOf(ShadeTolerance.HIGH, ShadeTolerance.VERY_HIGH)
    private val WATER_INFRASTRUCTURE = setOf(InfrastructureType.IRRIGATION, InfrastructureType.WATER_SOURCE)

    fun evaluateLightFactor(
        plant: Plant,
        condition: SpaceConditionSummary,
        resolvedTraits: ResolvedCultivarTraits? = null,
    ): EvaluatedFactor {
        val overridden = resolvedTraits?.lightRequirement?.isOverridden == true
        val required =
            resolvedTraits?.lightRequirement?.value ?: plant.lightRequirement ?: return unknownFactor(
                dimension = SuitabilityDimension.LIGHT,
                summary = "Plant light requirement unknown",
                detail = "Plant light data missing.",
                ruleId = RecommendationRuleRegistry.RULE_LIGHT_MATCH,
            )
        val observed = condition.lightCondition.value ?: return missingLightFactor(required, condition, overridden)
        val (result, confidence) = computeLightResult(required, observed, plant.shadeTolerance, condition.lightCondition.confidence)
        val reason =
            if (result == RecommendationFactorResult.EXCELLENT || result == RecommendationFactorResult.GOOD) {
                RecommendationReasonType.LIGHT_MATCH
            } else {
                RecommendationReasonType.ENVIRONMENTAL_CONSTRAINT
            }
        return EvaluatedFactor(
            dimension = SuitabilityDimension.LIGHT,
            result = result,
            confidence = confidence,
            weight = WEIGHT_HIGH,
            reasonType = reason,
            shortSummary = "${label(observed.id)} vs ${label(required.id)} need",
            detailExplanation = "Site light is ${condition.lightCondition.summary}; prefers ${label(required.id)}.",
            evidenceRefs = condition.lightCondition.sourceEvidence,
            ruleId = RecommendationRuleRegistry.RULE_LIGHT_MATCH,
            ruleStatus = RecommendationRuleRegistry.statusOf(RecommendationRuleRegistry.RULE_LIGHT_MATCH),
            cultivarSpecific = overridden,
        )
    }

    private fun missingLightFactor(
        required: LightRequirement,
        condition: SpaceConditionSummary,
        cultivarSpecific: Boolean,
    ): EvaluatedFactor =
        EvaluatedFactor(
            dimension = SuitabilityDimension.LIGHT,
            result = RecommendationFactorResult.UNKNOWN,
            confidence = Confidence.LOW,
            weight = WEIGHT_HIGH,
            reasonType = RecommendationReasonType.MISSING_INFORMATION,
            shortSummary = "Sunlight exposure not yet recorded",
            detailExplanation = "Requires ${label(required.id)}. Record sunlight hours or light observation for this bed.",
            missingInfoHint = "Record sunlight exposure for ${condition.space.name}",
            ruleId = RecommendationRuleRegistry.RULE_LIGHT_MATCH,
            ruleStatus = RecommendationRuleRegistry.statusOf(RecommendationRuleRegistry.RULE_LIGHT_MATCH),
            cultivarSpecific = cultivarSpecific,
        )

    private fun computeLightResult(
        required: LightRequirement,
        observed: LightRequirement,
        shadeTolerance: ShadeTolerance?,
        baseConfidence: Confidence,
    ): Pair<RecommendationFactorResult, Confidence> =
        when (required) {
            observed, LightRequirement.VARIABLE -> RecommendationFactorResult.EXCELLENT to baseConfidence
            LightRequirement.FULL_SUN -> computeFullSunResult(observed, shadeTolerance, baseConfidence)
            LightRequirement.PARTIAL_SHADE -> computePartialShadeResult(observed, shadeTolerance, baseConfidence)
            else -> RecommendationFactorResult.GOOD to baseConfidence
        }

    private fun computeFullSunResult(
        observed: LightRequirement,
        shadeTolerance: ShadeTolerance?,
        baseConfidence: Confidence,
    ): Pair<RecommendationFactorResult, Confidence> =
        when (observed) {
            LightRequirement.PARTIAL_SHADE ->
                when {
                    shadeTolerance in MODERATE_PLUS_SHADE -> RecommendationFactorResult.MARGINAL to baseConfidence
                    shadeTolerance == null -> RecommendationFactorResult.MARGINAL to Confidence.LOW
                    else -> RecommendationFactorResult.POOR to baseConfidence
                }
            LightRequirement.FULL_SHADE -> RecommendationFactorResult.POOR to baseConfidence
            else -> RecommendationFactorResult.GOOD to baseConfidence
        }

    private fun computePartialShadeResult(
        observed: LightRequirement,
        shadeTolerance: ShadeTolerance?,
        baseConfidence: Confidence,
    ): Pair<RecommendationFactorResult, Confidence> =
        when (observed) {
            LightRequirement.FULL_SHADE ->
                when {
                    shadeTolerance in HIGH_PLUS_SHADE -> RecommendationFactorResult.MARGINAL to baseConfidence
                    shadeTolerance == null -> RecommendationFactorResult.MARGINAL to Confidence.LOW
                    else -> RecommendationFactorResult.POOR to baseConfidence
                }
            else -> RecommendationFactorResult.GOOD to baseConfidence
        }

    fun evaluateWaterAndDrainage(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        evaluateDrainageConstraint(bundle, condition, factors, conditions)
        evaluateWaterNeed(context, bundle, condition, factors, conditions)
    }

    private fun evaluateDrainageConstraint(
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val drainage = condition.drainage.value ?: return
        val tolerance = bundle.plant.waterloggingTolerance
        val slowDrain = drainage == SoilDrainage.VERY_SLOW || drainage == SoilDrainage.SLOW
        val lowTolerance = tolerance == WaterloggingTolerance.VERY_LOW || tolerance == WaterloggingTolerance.LOW
        if (slowDrain && lowTolerance) {
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.WATER,
                    result = RecommendationFactorResult.POOR,
                    confidence = condition.drainage.confidence,
                    weight = WEIGHT_HIGH,
                    reasonType = RecommendationReasonType.WATER_CONSTRAINT,
                    shortSummary = "Slow drainage risks root rot",
                    detailExplanation =
                        "Space shows ${condition.drainage.summary}, " +
                            "while ${bundle.plant.canonicalName} has ${tolerance.id} waterlogging tolerance.",
                    evidenceRefs = condition.drainage.sourceEvidence,
                    ruleId = RecommendationRuleRegistry.RULE_DRAINAGE_FIT,
                ),
            )
            conditions.add(
                ConditionRequirement(
                    title = "Improve drainage",
                    detail = "Use raised mounding or organic grit before planting.",
                    mitigatesDimension = SuitabilityDimension.WATER,
                ),
            )
            return
        }
        val preferredDrainages =
            bundle.multiValues
                .filterIsInstance<PlantMultiValue.SoilDrainagePreference>()
                .map { it.drainage }
                .filter { it != SoilDrainage.UNKNOWN }
        if (preferredDrainages.isEmpty()) return
        val matched = drainage in preferredDrainages
        val result = if (matched) RecommendationFactorResult.EXCELLENT else RecommendationFactorResult.MARGINAL
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.WATER,
                result = result,
                confidence = condition.drainage.confidence,
                weight = if (matched) WEIGHT_LOW else WEIGHT_MEDIUM,
                reasonType = if (matched) RecommendationReasonType.WATER_MATCH else RecommendationReasonType.WATER_CONSTRAINT,
                shortSummary =
                    if (matched) {
                        "Soil drainage matches ${label(drainage.id)}"
                    } else {
                        "${label(drainage.id)} drainage vs ${preferredDrainages.joinToString("/") { label(it.id) }}"
                    },
                detailExplanation =
                    "Site drainage is ${condition.drainage.summary ?: label(drainage.id)}; " +
                        "plant prefers ${preferredDrainages.joinToString(", ") { label(it.id) }}.",
                evidenceRefs = condition.drainage.sourceEvidence,
                ruleId = RecommendationRuleRegistry.RULE_DRAINAGE_FIT,
            ),
        )
    }

    private fun evaluateWaterNeed(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val waterReq =
            bundle.multiValues
                .filterIsInstance<PlantMultiValue.WaterRequirementLevel>()
                .firstOrNull()
                ?.requirement ?: return
        val moisture = condition.moisturePercent.value
        val irrigation = findWaterInfrastructure(context)
        val recentWatering = findRecentWatering(context)
        val hasWaterSupport = irrigation != null || recentWatering != null

        val result = computeWaterResult(waterReq, moisture, hasWaterSupport)
        if (needsDrySoilWarning(waterReq, moisture, hasWaterSupport)) {
            conditions.add(
                ConditionRequirement(
                    title = "Plan regular watering",
                    detail = "Bed is dry for a high-water crop; water regularly or mulch.",
                    mitigatesDimension = SuitabilityDimension.WATER,
                ),
            )
        }
        val supportNote = if (hasWaterSupport) " (irrigation/recent watering available)" else ""
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.WATER,
                result = result,
                confidence = if (moisture != null) condition.moisturePercent.confidence else Confidence.LOW,
                weight = WEIGHT_MEDIUM,
                reasonType = waterReasonType(result),
                shortSummary = waterSummaryText(waterReq, moisture, supportNote),
                detailExplanation = "Plant water demand is ${label(waterReq.id)}$supportNote.",
                evidenceRefs = buildWaterEvidence(condition, irrigation, recentWatering),
                missingInfoHint = if (moisture == null) "Measure soil moisture in ${condition.space.name}" else null,
                ruleId = RecommendationRuleRegistry.RULE_WATER_DEMAND,
            ),
        )
    }

    private fun needsDrySoilWarning(
        waterReq: WaterRequirement,
        moisture: Double?,
        hasWaterSupport: Boolean,
    ): Boolean {
        val isDry = moisture != null && moisture < DRY_MOISTURE_PERCENT
        return waterReq == WaterRequirement.HIGH && isDry && !hasWaterSupport
    }

    private fun waterReasonType(result: RecommendationFactorResult): RecommendationReasonType =
        when (result) {
            RecommendationFactorResult.UNKNOWN -> RecommendationReasonType.MISSING_INFORMATION
            RecommendationFactorResult.GOOD, RecommendationFactorResult.EXCELLENT -> RecommendationReasonType.WATER_MATCH
            else -> RecommendationReasonType.WATER_CONSTRAINT
        }

    private fun waterSummaryText(
        waterReq: WaterRequirement,
        moisture: Double?,
        supportNote: String,
    ): String =
        if (moisture == null) {
            "Needs ${label(waterReq.id)} watering$supportNote"
        } else {
            "Moisture ${moisture.toInt()}% for ${label(waterReq.id)} water need$supportNote"
        }

    private fun buildWaterEvidence(
        condition: SpaceConditionSummary,
        irrigation: SpatialObject?,
        recentWatering: Activity?,
    ): List<EvidenceRef> =
        buildList {
            addAll(condition.moisturePercent.sourceEvidence)
            irrigation?.let { obj ->
                add(
                    EvidenceRef(
                        RecommendationEvidenceSourceType.GROWING_SPACE,
                        obj.id,
                        RecommendationEvidenceRole.SUPPORTS,
                        obj.name ?: "${label(obj.objectType.id)} available",
                    ),
                )
            }
            recentWatering?.let { act ->
                add(
                    EvidenceRef(
                        RecommendationEvidenceSourceType.ACTIVITY,
                        act.id,
                        RecommendationEvidenceRole.SUPPORTS,
                        "Recent watering logged",
                    ),
                )
            }
        }

    private fun computeWaterResult(
        waterReq: WaterRequirement,
        moisture: Double?,
        hasWaterSupport: Boolean,
    ): RecommendationFactorResult =
        when {
            moisture == null -> RecommendationFactorResult.UNKNOWN
            waterReq == WaterRequirement.HIGH && moisture < DRY_MOISTURE_PERCENT ->
                if (hasWaterSupport) RecommendationFactorResult.GOOD else RecommendationFactorResult.MARGINAL
            waterReq == WaterRequirement.LOW && moisture > WET_MOISTURE_PERCENT -> RecommendationFactorResult.POOR
            else -> RecommendationFactorResult.GOOD
        }

    private fun findWaterInfrastructure(context: GardenContextInput): SpatialObject? =
        context.spatialObjects.firstOrNull { obj ->
            obj.status == RecordStatus.ACTIVE &&
                obj.objectType in WATER_INFRASTRUCTURE &&
                (obj.areaId == null || obj.areaId == context.space.areaId)
        }

    private fun findRecentWatering(context: GardenContextInput): Activity? =
        context.activities
            .filter { act ->
                act.status == RecordStatus.ACTIVE &&
                    act.activityType == ActivityType.WATERING &&
                    (act.growingSpaceId == context.space.id || (act.growingSpaceId == null && act.areaId == context.space.areaId)) &&
                    SoilProfileInference.daysSinceEpochMillis(act.occurredAt, context.nowMillis) <= RECENT_WATERING_DAYS
            }.maxByOrNull { it.occurredAt }

    fun minSpaceDimensionCm(space: GrowingSpace): Double? {
        val candidates = listOfNotNull(space.lengthMetres, space.widthMetres, space.diameterMetres).filter { it > 0.0 }
        return candidates.minOrNull()?.let { it * CM_PER_METRE }
    }

    fun isContainerSpace(type: GrowingSpaceType): Boolean =
        type in setOf(GrowingSpaceType.CONTAINER, GrowingSpaceType.POT, GrowingSpaceType.PLANTER)

    fun unknownFactor(
        dimension: SuitabilityDimension,
        summary: String,
        detail: String,
        ruleId: String? = null,
    ): EvaluatedFactor =
        EvaluatedFactor(
            dimension = dimension,
            result = RecommendationFactorResult.UNKNOWN,
            confidence = Confidence.NOT_ASSESSED,
            weight = WEIGHT_LOW,
            reasonType = RecommendationReasonType.MISSING_INFORMATION,
            shortSummary = summary,
            detailExplanation = detail,
            ruleId = ruleId,
            ruleStatus = RecommendationRuleRegistry.statusOf(ruleId),
        )

    fun label(id: String): String = id.replace('_', ' ')
}
