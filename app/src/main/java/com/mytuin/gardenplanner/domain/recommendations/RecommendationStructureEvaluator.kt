package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.effectiveHemisphere
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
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
import java.util.Locale

/**
 * Evaluates spatial interactions between a growing space and nearby mapped
 * infrastructure (shade structures, buildings/walls/fences, compost areas,
 * and drains).
 */
internal object RecommendationStructureEvaluator {
    private const val MAX_SHADE_DISTANCE_M = 3.0
    private const val SHADE_STRUCTURE_OVERLAP_MARGIN_M = 0.5
    private const val DEFAULT_STRUCTURE_HEIGHT_CM = 200.0
    private const val DEFAULT_SHADE_STRUCTURE_HEIGHT_CM = 220.0
    private const val MAX_COMPOST_DISTANCE_M = 4.0
    private const val MAX_DRAIN_DISTANCE_M = 3.0
    private const val MAX_SHELTER_DISTANCE_M = 3.0
    private const val WEIGHT_LOW = 0.5

    private val SHADING_STRUCTURES =
        setOf(
            InfrastructureType.BUILDING,
            InfrastructureType.SHED,
            InfrastructureType.WALL,
            InfrastructureType.FENCE,
        )
    private val WINDBREAK_STRUCTURES =
        setOf(
            InfrastructureType.BUILDING,
            InfrastructureType.SHED,
            InfrastructureType.WALL,
            InfrastructureType.FENCE,
        )
    private val HIGH_SHADE_LEVELS = setOf(ShadeTolerance.HIGH, ShadeTolerance.VERY_HIGH)
    private val FROST_SENSITIVE_LEVELS = setOf(FrostSensitivity.VERY_SENSITIVE, FrostSensitivity.SENSITIVE)
    private val LOW_FERTILITY_LEVELS = setOf(FertilityRequirement.LOW, FertilityRequirement.VERY_LOW)
    private val ABOVE_GROUND_SPACE_TYPES =
        setOf(
            GrowingSpaceType.CONTAINER,
            GrowingSpaceType.POT,
            GrowingSpaceType.PLANTER,
            GrowingSpaceType.RAISED_BED,
        )

    fun evaluateNearbyStructures(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val targetGeom = context.space.geometry ?: return
        val activeObjects = context.spatialObjects.filter { it.status == RecordStatus.ACTIVE }
        if (activeObjects.isEmpty()) return

        val shadedByObjectId = evaluateStructureShade(context, bundle, condition, targetGeom, activeObjects, factors, conditions)
        evaluateCompostProximity(bundle, targetGeom, activeObjects, factors)
        evaluateDrainProximity(condition, targetGeom, activeObjects, factors)
        evaluateWindbreakShelter(bundle, condition, targetGeom, activeObjects, shadedByObjectId, factors)
    }

    @Suppress("LongParameterList")
    private fun evaluateStructureShade(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        targetGeom: com.mytuin.gardenplanner.domain.model.garden.Geometry,
        objects: List<SpatialObject>,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ): String? {
        if (condition.lightCondition.value == LightRequirement.FULL_SHADE) return null
        val sunLoving =
            bundle.plant.lightRequirement == LightRequirement.FULL_SUN &&
                bundle.plant.shadeTolerance !in HIGH_SHADE_LEVELS
        if (!sunLoving) return null

        val shadingObj = findShadingObject(context, condition, targetGeom, objects) ?: return null
        val (obj, dist) = shadingObj
        val objLabel = obj.name?.takeIf { it.isNotBlank() } ?: humanLabel(obj.objectType)
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.LIGHT,
                result = RecommendationFactorResult.MARGINAL,
                confidence = Confidence.LOW,
                weight = WEIGHT_LOW,
                reasonType = RecommendationReasonType.ENVIRONMENTAL_CONSTRAINT,
                shortSummary = "Potential shade from $objLabel",
                detailExplanation =
                    "$objLabel (~${formatDistance(dist)} away) may cast shade on ${context.space.name} " +
                        "(${condition.currentSeason.id} geometric estimate).",
                evidenceRefs =
                    listOf(
                        EvidenceRef(
                            RecommendationEvidenceSourceType.SPATIAL_OBJECT,
                            obj.id,
                            RecommendationEvidenceRole.WEAKLY_CONTRADICTS,
                            "Nearby shading structure",
                        ),
                    ),
                ruleId = RecommendationRuleRegistry.RULE_STRUCTURE_EFFECT,
            ),
        )
        conditions.add(
            ConditionRequirement(
                title = "Check structure shade",
                detail = "Verify peak-sun exposure near $objLabel before planting full-sun crops.",
                mitigatesDimension = SuitabilityDimension.LIGHT,
                mitigatesRuleId = RecommendationRuleRegistry.RULE_STRUCTURE_EFFECT,
            ),
        )
        return obj.id
    }

    private fun findShadingObject(
        context: GardenContextInput,
        condition: SpaceConditionSummary,
        targetGeom: com.mytuin.gardenplanner.domain.model.garden.Geometry,
        objects: List<SpatialObject>,
    ): Pair<SpatialObject, Double>? {
        val hemisphere = context.garden.effectiveHemisphere()
        val structureReach =
            maxOf(
                MAX_SHADE_DISTANCE_M,
                SpatialAdjacencyCalculator.shadeReachMetres(DEFAULT_STRUCTURE_HEIGHT_CM, condition.currentSeason, context.garden.latitude),
            )
        val shadeStructReach =
            maxOf(
                SHADE_STRUCTURE_OVERLAP_MARGIN_M,
                SpatialAdjacencyCalculator.shadeReachMetres(
                    DEFAULT_SHADE_STRUCTURE_HEIGHT_CM,
                    condition.currentSeason,
                    context.garden.latitude,
                ),
            )
        return objects
            .mapNotNull { obj ->
                val dist = SpatialAdjacencyCalculator.minDistanceMetres(targetGeom, obj.geometry)
                val sunSide =
                    SpatialAdjacencyCalculator.isOnSunSide(targetGeom, obj.geometry, hemisphere)
                val castsShade =
                    when {
                        obj.objectType == InfrastructureType.SHADE_STRUCTURE ->
                            dist <= SHADE_STRUCTURE_OVERLAP_MARGIN_M || (dist <= shadeStructReach && sunSide)
                        obj.objectType in SHADING_STRUCTURES ->
                            dist <= structureReach && sunSide
                        else -> false
                    }
                if (castsShade) obj to dist else null
            }.minByOrNull { it.second }
    }

    private fun evaluateCompostProximity(
        bundle: PlantKnowledgeBundle,
        targetGeom: com.mytuin.gardenplanner.domain.model.garden.Geometry,
        objects: List<SpatialObject>,
        factors: MutableList<EvaluatedFactor>,
    ) {
        if (bundle.plant.fertilityRequirement in LOW_FERTILITY_LEVELS) return
        val compost =
            objects
                .filter { it.objectType == InfrastructureType.COMPOST_AREA }
                .map { it to SpatialAdjacencyCalculator.minDistanceMetres(targetGeom, it.geometry) }
                .filter { it.second <= MAX_COMPOST_DISTANCE_M }
                .minByOrNull { it.second }
                ?: return
        val (obj, dist) = compost
        val objLabel = obj.name?.takeIf { it.isNotBlank() } ?: "Compost area"
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.FERTILITY,
                result = RecommendationFactorResult.GOOD,
                confidence = Confidence.LOW,
                weight = WEIGHT_LOW,
                reasonType = RecommendationReasonType.INFRASTRUCTURE_AVAILABLE,
                shortSummary = "Compost area nearby",
                detailExplanation = "$objLabel sits ~${formatDistance(dist)} away for easy top-dressing and soil building.",
                evidenceRefs =
                    listOf(
                        EvidenceRef(
                            RecommendationEvidenceSourceType.SPATIAL_OBJECT,
                            obj.id,
                            RecommendationEvidenceRole.SUPPORTS,
                            objLabel,
                        ),
                    ),
                ruleId = RecommendationRuleRegistry.RULE_SUPPORT_INFRASTRUCTURE,
            ),
        )
    }

    private fun evaluateDrainProximity(
        condition: SpaceConditionSummary,
        targetGeom: com.mytuin.gardenplanner.domain.model.garden.Geometry,
        objects: List<SpatialObject>,
        factors: MutableList<EvaluatedFactor>,
    ) {
        if (condition.space.spaceType in ABOVE_GROUND_SPACE_TYPES) return
        val isWetOrSlow =
            condition.drainage.value == SoilDrainage.SLOW ||
                condition.drainage.value == SoilDrainage.VERY_SLOW
        if (!isWetOrSlow) return
        val drain =
            objects
                .filter { it.objectType == InfrastructureType.DRAIN }
                .map { it to SpatialAdjacencyCalculator.minDistanceMetres(targetGeom, it.geometry) }
                .filter { it.second <= MAX_DRAIN_DISTANCE_M }
                .minByOrNull { it.second }
                ?: return
        val (obj, dist) = drain
        val objLabel = obj.name?.takeIf { it.isNotBlank() } ?: "Drain"
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.WATER,
                result = RecommendationFactorResult.GOOD,
                confidence = Confidence.LOW,
                weight = WEIGHT_LOW,
                reasonType = RecommendationReasonType.INFRASTRUCTURE_AVAILABLE,
                shortSummary = "Drainage infrastructure nearby",
                detailExplanation = "$objLabel (~${formatDistance(dist)} away) may help mitigate slow drainage.",
                evidenceRefs =
                    listOf(
                        EvidenceRef(
                            RecommendationEvidenceSourceType.SPATIAL_OBJECT,
                            obj.id,
                            RecommendationEvidenceRole.SUPPORTS,
                            objLabel,
                        ),
                    ),
                ruleId = RecommendationRuleRegistry.RULE_SUPPORT_INFRASTRUCTURE,
            ),
        )
    }

    @Suppress("LongParameterList")
    private fun evaluateWindbreakShelter(
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        targetGeom: com.mytuin.gardenplanner.domain.model.garden.Geometry,
        objects: List<SpatialObject>,
        shadedByObjectId: String?,
        factors: MutableList<EvaluatedFactor>,
    ) {
        if (bundle.plant.frostSensitivity !in FROST_SENSITIVE_LEVELS || !condition.frostRiskActive) return
        val shelter =
            objects
                .filter { it.objectType in WINDBREAK_STRUCTURES && it.id != shadedByObjectId }
                .map { it to SpatialAdjacencyCalculator.minDistanceMetres(targetGeom, it.geometry) }
                .filter { it.second <= MAX_SHELTER_DISTANCE_M }
                .minByOrNull { it.second }
                ?: return
        val (obj, dist) = shelter
        val objLabel = obj.name?.takeIf { it.isNotBlank() } ?: humanLabel(obj.objectType)
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.FROST,
                result = RecommendationFactorResult.GOOD,
                confidence = Confidence.LOW,
                weight = WEIGHT_LOW,
                reasonType = RecommendationReasonType.INFRASTRUCTURE_AVAILABLE,
                shortSummary = "Sheltered by $objLabel",
                detailExplanation = "$objLabel (~${formatDistance(dist)} away) offers mild windbreak and frost microclimate shelter.",
                evidenceRefs =
                    listOf(
                        EvidenceRef(
                            RecommendationEvidenceSourceType.SPATIAL_OBJECT,
                            obj.id,
                            RecommendationEvidenceRole.SUPPORTS,
                            objLabel,
                        ),
                    ),
                ruleId = RecommendationRuleRegistry.RULE_SUPPORT_INFRASTRUCTURE,
            ),
        )
    }

    private fun humanLabel(type: InfrastructureType): String =
        type.id
            .replace('_', ' ')
            .replaceFirstChar { it.titlecase(Locale.ROOT) }

    private fun formatDistance(metres: Double): String = String.format(Locale.US, "%.1fm", metres)
}
